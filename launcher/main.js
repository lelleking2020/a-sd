'use strict';
const { app, BrowserWindow, ipcMain, shell, safeStorage } = require('electron');
const path = require('path');
const fs = require('fs');
const crypto = require('crypto');
const { execFile } = require('child_process');
const { Client } = require('minecraft-launcher-core');

const DATA = path.join(app.getPath('appData'), 'FrostveilLauncher');
const ROOT = path.join(DATA, 'minecraft');
const INSTANCES = path.join(DATA, 'instances');
const RUNTIME = path.join(DATA, 'runtime');
const CFG_FILE = path.join(DATA, 'config.json');
const FROSTVEIL_MC = '1.21.11';

let win;
let launching = false;

// ------------------------------------------------------------------ config
const defaults = { clientId: '', ram: 4096, javaPath: '', showSnapshots: false, closeOnLaunch: false, lastVersion: FROSTVEIL_MC, lastLoader: 'fabric', selected: null, accounts: [] };
let cfg = { ...defaults };

function loadCfg() {
  try { cfg = { ...defaults, ...JSON.parse(fs.readFileSync(CFG_FILE, 'utf8')) }; } catch { cfg = { ...defaults }; }
}
function saveCfg() {
  fs.mkdirSync(DATA, { recursive: true });
  fs.writeFileSync(CFG_FILE, JSON.stringify(cfg, null, 2));
}
function enc(s) {
  try { if (safeStorage.isEncryptionAvailable()) return 'e:' + safeStorage.encryptString(s).toString('base64'); } catch { /* fall through */ }
  return 'p:' + Buffer.from(s).toString('base64');
}
function dec(s) {
  if (!s) return '';
  try {
    if (s.startsWith('e:')) return safeStorage.decryptString(Buffer.from(s.slice(2), 'base64'));
    return Buffer.from(s.slice(2), 'base64').toString();
  } catch { return ''; }
}
const send = (ch, data) => { if (win && !win.isDestroyed()) win.webContents.send(ch, data); };
const log = (m) => send('log', String(m));
const status = (m) => { send('status', String(m)); log(m); };

// ------------------------------------------------------------------ http helpers
async function getJson(url, opts) {
  const r = await fetch(url, { headers: { 'User-Agent': 'FrostveilLauncher/1.0' }, ...opts });
  if (!r.ok) throw new Error(`${r.status} ${r.statusText} (${url})`);
  return r.json();
}
async function postForm(url, params) {
  const r = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams(params).toString()
  });
  return r.json();
}
async function postJson(url, body) {
  const r = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify(body)
  });
  let data = null;
  try { data = await r.json(); } catch { /* ignore */ }
  return { ok: r.ok, status: r.status, data };
}
async function download(url, dest, onProg) {
  const r = await fetch(url, { redirect: 'follow', headers: { 'User-Agent': 'FrostveilLauncher/1.0' } });
  if (!r.ok) throw new Error(`Download failed ${r.status}: ${url}`);
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  const total = Number(r.headers.get('content-length')) || 0;
  const ws = fs.createWriteStream(dest);
  const reader = r.body.getReader();
  let got = 0;
  for (;;) {
    const { done, value } = await reader.read();
    if (done) break;
    if (!ws.write(value)) await new Promise((res) => ws.once('drain', res));
    got += value.length;
    if (onProg) onProg(got, total);
  }
  await new Promise((res) => ws.end(res));
}
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

// ------------------------------------------------------------------ Microsoft / Xbox / Minecraft auth
async function exchangeMicrosoft(msTokens) {
  status('Signing in to Xbox Live...');
  const xbl = await postJson('https://user.auth.xboxlive.com/user/authenticate', {
    Properties: { AuthMethod: 'RPS', SiteName: 'user.auth.xboxlive.com', RpsTicket: 'd=' + msTokens.access_token },
    RelyingParty: 'http://auth.xboxlive.com',
    TokenType: 'JWT'
  });
  if (!xbl.ok) throw new Error('Xbox Live login failed (' + xbl.status + ')');
  const xblToken = xbl.data.Token;
  const uhs = xbl.data.DisplayClaims.xui[0].uhs;

  status('Getting Xbox security token...');
  const xsts = await postJson('https://xsts.auth.xboxlive.com/xsts/authorize', {
    Properties: { SandboxId: 'RETAIL', UserTokens: [xblToken] },
    RelyingParty: 'rp://api.minecraftservices.com/',
    TokenType: 'JWT'
  });
  if (!xsts.ok) {
    const code = xsts.data && xsts.data.XErr;
    if (code === 2148916233) throw new Error('This Microsoft account has no Xbox profile. Sign in at minecraft.net once to create it.');
    if (code === 2148916238) throw new Error('This is a child account. Add it to a Microsoft Family and allow online play.');
    throw new Error('Xbox security token failed (' + xsts.status + (code ? ', XErr ' + code : '') + ')');
  }

  status('Signing in to Minecraft...');
  const mc = await postJson('https://api.minecraftservices.com/authentication/login_with_xbox', {
    identityToken: `XBL3.0 x=${uhs};${xsts.data.Token}`
  });
  if (!mc.ok) {
    if (mc.status === 403) throw new Error('Minecraft rejected this app registration (403). New Azure apps must be approved by Mojang first - see the Settings page. Use an Offline account to test meanwhile.');
    throw new Error('Minecraft login failed (' + mc.status + ')');
  }
  const mcToken = mc.data.access_token;
  const expiresAt = Date.now() + (mc.data.expires_in || 86400) * 1000 - 60000;

  const prof = await fetch('https://api.minecraftservices.com/minecraft/profile', { headers: { Authorization: 'Bearer ' + mcToken } });
  if (prof.status === 404) throw new Error('This account does not own Minecraft: Java Edition.');
  if (!prof.ok) throw new Error('Could not load Minecraft profile (' + prof.status + ')');
  const p = await prof.json();
  return {
    type: 'msa', name: p.name, uuid: p.id, mcToken, expiresAt,
    refresh: enc(msTokens.refresh_token || '')
  };
}

async function loginMicrosoft() {
  if (!cfg.clientId) throw new Error('Enter your Azure Client ID in Settings first.');
  const dc = await postForm('https://login.microsoftonline.com/consumers/oauth2/v2.0/devicecode', {
    client_id: cfg.clientId, scope: 'XboxLive.signin offline_access'
  });
  if (!dc.device_code) throw new Error(dc.error_description || 'Could not start Microsoft login.');
  send('login-code', { code: dc.user_code, url: dc.verification_uri });
  shell.openExternal(dc.verification_uri);
  let interval = (dc.interval || 5) * 1000;
  const until = Date.now() + (dc.expires_in || 900) * 1000;
  while (Date.now() < until) {
    await sleep(interval);
    const t = await postForm('https://login.microsoftonline.com/consumers/oauth2/v2.0/token', {
      grant_type: 'urn:ietf:params:oauth:grant-type:device_code', client_id: cfg.clientId, device_code: dc.device_code
    });
    if (t.error === 'authorization_pending') continue;
    if (t.error === 'slow_down') { interval += 5000; continue; }
    if (t.error) throw new Error(t.error_description || t.error);
    return exchangeMicrosoft(t);
  }
  throw new Error('Login code expired. Try again.');
}

async function refreshAccount(acc) {
  if (acc.type !== 'msa') return acc;
  if (Date.now() < acc.expiresAt) return acc;
  status('Refreshing your Microsoft session...');
  const t = await postForm('https://login.microsoftonline.com/consumers/oauth2/v2.0/token', {
    grant_type: 'refresh_token', client_id: cfg.clientId, refresh_token: dec(acc.refresh), scope: 'XboxLive.signin offline_access'
  });
  if (t.error) throw new Error('Session expired, please sign in again (' + (t.error_description || t.error).split('\n')[0] + ')');
  const fresh = await exchangeMicrosoft(t);
  const i = cfg.accounts.findIndex((a) => a.uuid === acc.uuid);
  if (i >= 0) cfg.accounts[i] = fresh;
  saveCfg();
  return fresh;
}

const publicAcc = (a) => ({ type: a.type, name: a.name, uuid: a.uuid, selected: a.uuid === cfg.selected });
const accList = () => cfg.accounts.map(publicAcc);

// ------------------------------------------------------------------ versions
let versionCache = null;
async function listVersions() {
  if (!versionCache || Date.now() - versionCache.at > 10 * 60 * 1000) {
    const [manifest, fabric] = await Promise.all([
      getJson('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'),
      getJson('https://meta.fabricmc.net/v2/versions/game').catch(() => [])
    ]);
    const fabricSet = new Set(fabric.map((v) => v.version));
    versionCache = {
      at: Date.now(),
      list: manifest.versions
        .filter((v) => v.type === 'release' || v.type === 'snapshot')
        .map((v) => ({ id: v.id, type: v.type, time: v.releaseTime, url: v.url, fabric: fabricSet.has(v.id), frostveil: v.id === FROSTVEIL_MC }))
    };
  }
  return versionCache.list.map(({ url, ...rest }) => rest);
}

// ------------------------------------------------------------------ Java runtime
function findJavaw(dir) {
  const stack = [dir];
  while (stack.length) {
    const d = stack.pop();
    let ents = [];
    try { ents = fs.readdirSync(d, { withFileTypes: true }); } catch { continue; }
    for (const e of ents) {
      const p = path.join(d, e.name);
      if (e.isDirectory()) stack.push(p);
      else if (e.name.toLowerCase() === 'javaw.exe') return p;
    }
  }
  return null;
}

async function ensureJava(major) {
  if (cfg.javaPath) return cfg.javaPath;
  if (process.platform !== 'win32') return 'java';
  const dir = path.join(RUNTIME, 'jre-' + major);
  let exe = fs.existsSync(dir) ? findJavaw(dir) : null;
  if (exe) return exe;
  status(`Downloading Java ${major} (one time)...`);
  const zip = path.join(RUNTIME, `jre-${major}.zip`);
  await download(`https://api.adoptium.net/v3/binary/latest/${major}/ga/windows/x64/jre/hotspot/normal/eclipse`, zip,
    (g, t) => send('progress', { label: `Java ${major}`, value: g, total: t }));
  status('Unpacking Java...');
  fs.mkdirSync(dir, { recursive: true });
  await new Promise((resolve, reject) => {
    execFile('powershell', ['-NoProfile', '-NonInteractive', '-Command',
      `Expand-Archive -LiteralPath '${zip}' -DestinationPath '${dir}' -Force`], (err) => (err ? reject(err) : resolve()));
  });
  try { fs.unlinkSync(zip); } catch { /* ignore */ }
  exe = findJavaw(dir);
  if (!exe) throw new Error('Java unpack failed');
  return exe;
}

// ------------------------------------------------------------------ Fabric + mods
async function installFabric(mc) {
  status('Preparing Fabric...');
  const loaders = await getJson(`https://meta.fabricmc.net/v2/versions/loader/${mc}`);
  if (!loaders.length) throw new Error(`Fabric does not support Minecraft ${mc}. Choose Vanilla or another version.`);
  const pick = loaders.find((l) => l.loader.stable) || loaders[0];
  const lv = pick.loader.version;
  const profile = await getJson(`https://meta.fabricmc.net/v2/versions/loader/${mc}/${lv}/profile/json`);
  const dir = path.join(ROOT, 'versions', profile.id);
  fs.mkdirSync(dir, { recursive: true });
  fs.writeFileSync(path.join(dir, profile.id + '.json'), JSON.stringify(profile));
  return profile.id;
}

async function installMods(mc, inst) {
  const mods = path.join(inst, 'mods');
  fs.mkdirSync(mods, { recursive: true });
  // Fabric API
  const have = fs.readdirSync(mods).some((f) => f.toLowerCase().startsWith('fabric-api'));
  if (!have) {
    status('Downloading Fabric API...');
    try {
      const q = `https://api.modrinth.com/v2/project/fabric-api/version?game_versions=${encodeURIComponent(JSON.stringify([mc]))}&loaders=${encodeURIComponent(JSON.stringify(['fabric']))}`;
      const vs = await getJson(q);
      if (vs.length) {
        const f = vs[0].files.find((x) => x.primary) || vs[0].files[0];
        await download(f.url, path.join(mods, f.filename));
      } else log('No Fabric API build found for ' + mc);
    } catch (e) { log('Fabric API download failed: ' + e.message); }
  }
  // Frostveil client mod (built for 1.21.11)
  const jar = app.isPackaged ? path.join(process.resourcesPath, 'frostveil.jar') : path.join(__dirname, 'resources', 'frostveil.jar');
  const target = path.join(mods, 'frostveil.jar');
  if (mc === FROSTVEIL_MC) {
    if (fs.existsSync(jar)) { fs.copyFileSync(jar, target); log('Frostveil client installed (press Right Shift in game).'); }
    else log('frostveil.jar not bundled - skipping client mod.');
  } else if (fs.existsSync(target)) {
    fs.unlinkSync(target); // wrong version would crash
    log('Removed Frostveil mod: it only supports ' + FROSTVEIL_MC);
  }
}

// ------------------------------------------------------------------ launching
async function launchGame({ version, loader }) {
  if (launching) throw new Error('Already launching.');
  launching = true;
  try {
    let acc = cfg.accounts.find((a) => a.uuid === cfg.selected);
    if (!acc) throw new Error('Add an account first (Account page).');
    acc = await refreshAccount(acc);

    const versions = await listVersions();
    const v = versions.find((x) => x.id === version);
    if (!v) throw new Error('Unknown version ' + version);
    const meta = versionCache.list.find((x) => x.id === version);
    status('Reading version info...');
    const vjson = await getJson(meta.url);
    const major = (vjson.javaVersion && vjson.javaVersion.majorVersion) || 8;
    const javaPath = await ensureJava(major);

    let custom;
    if (loader === 'fabric') custom = await installFabric(version);
    const inst = path.join(INSTANCES, `${version}-${loader}`);
    fs.mkdirSync(inst, { recursive: true });
    if (loader === 'fabric') await installMods(version, inst);

    const authorization = acc.type === 'msa'
      ? { access_token: acc.mcToken, client_token: crypto.randomUUID(), uuid: acc.uuid, name: acc.name, user_properties: '{}', meta: { type: 'msa', demo: false } }
      : { access_token: acc.uuid, client_token: crypto.randomUUID(), uuid: acc.uuid, name: acc.name, user_properties: '{}', meta: { type: 'mojang', demo: false } };

    const opts = {
      authorization, root: ROOT, javaPath,
      version: custom ? { number: version, type: v.type, custom } : { number: version, type: v.type },
      memory: { max: cfg.ram + 'M', min: '512M' },
      overrides: { gameDirectory: inst }
    };

    const launcher = new Client();
    launcher.on('debug', (m) => log(m));
    launcher.on('data', (m) => log(m));
    launcher.on('progress', (e) => send('progress', { label: e.type, value: e.task, total: e.total }));
    launcher.on('close', (code) => { launching = false; send('closed', code); });

    status('Downloading game files...');
    const proc = await launcher.launch(opts);
    if (!proc) throw new Error('The game failed to start. Open the Console page for details.');
    status('Game started!');
    if (cfg.closeOnLaunch) setTimeout(() => app.quit(), 3000);
    else if (win) win.minimize();
    return true;
  } catch (e) {
    launching = false;
    throw e;
  }
}

// ------------------------------------------------------------------ skins
async function currentSkin() {
  let acc = cfg.accounts.find((a) => a.uuid === cfg.selected);
  if (!acc) throw new Error('Add an account first.');
  if (acc.type !== 'msa') return { offline: true, name: acc.name };
  acc = await refreshAccount(acc);
  const r = await fetch('https://api.minecraftservices.com/minecraft/profile', { headers: { Authorization: 'Bearer ' + acc.mcToken } });
  if (!r.ok) throw new Error('Could not load your profile (' + r.status + ')');
  const prof = await r.json();
  const skin = (prof.skins || []).find((s) => s.state === 'ACTIVE') || (prof.skins || [])[0];
  if (!skin) return { name: prof.name, none: true };
  const img = await fetch(skin.url);
  if (!img.ok) throw new Error('Could not download your skin (' + img.status + ')');
  const buf = Buffer.from(await img.arrayBuffer());
  return { name: prof.name, variant: String(skin.variant || 'CLASSIC').toLowerCase(), dataUrl: 'data:image/png;base64,' + buf.toString('base64') };
}

async function uploadSkin({ base64, variant }) {
  let acc = cfg.accounts.find((a) => a.uuid === cfg.selected);
  if (!acc || acc.type !== 'msa') throw new Error('Sign in with a Microsoft account to change your skin.');
  acc = await refreshAccount(acc);
  const buf = Buffer.from(String(base64), 'base64');
  const sig = buf.slice(0, 8).toString('hex');
  if (sig !== '89504e470d0a1a0a') throw new Error('That file is not a PNG image.');
  const w = buf.readUInt32BE(16), h = buf.readUInt32BE(20);
  if (w !== 64 || (h !== 64 && h !== 32)) throw new Error(`Skin must be 64x64 (or 64x32). Yours is ${w}x${h}.`);
  const form = new FormData();
  form.append('variant', variant === 'slim' ? 'slim' : 'classic');
  form.append('file', new Blob([buf], { type: 'image/png' }), 'skin.png');
  const r = await fetch('https://api.minecraftservices.com/minecraft/profile/skins', {
    method: 'POST', headers: { Authorization: 'Bearer ' + acc.mcToken }, body: form
  });
  if (!r.ok) {
    let msg = '';
    try { const j = await r.json(); msg = j.errorMessage || j.error || ''; } catch { /* ignore */ }
    throw new Error('Skin upload failed (' + r.status + ')' + (msg ? ': ' + msg : ''));
  }
  return true;
}

// ------------------------------------------------------------------ IPC
function wire() {
  ipcMain.handle('cfg:get', () => { const { accounts, ...rest } = cfg; return rest; });
  ipcMain.handle('cfg:set', (_e, patch) => {
    for (const k of Object.keys(patch)) if (k in defaults && k !== 'accounts' && k !== 'selected') cfg[k] = patch[k];
    saveCfg();
    return true;
  });
  ipcMain.handle('versions:list', () => listVersions());
  ipcMain.handle('acc:list', () => accList());
  ipcMain.handle('acc:login', async () => {
    const acc = await loginMicrosoft();
    cfg.accounts = cfg.accounts.filter((a) => a.uuid !== acc.uuid);
    cfg.accounts.push(acc);
    cfg.selected = acc.uuid;
    saveCfg();
    status('Signed in as ' + acc.name);
    return accList();
  });
  ipcMain.handle('acc:offline', (_e, name) => {
    name = String(name || '').replace(/[^A-Za-z0-9_]/g, '').slice(0, 16);
    if (name.length < 3) throw new Error('Name must be 3-16 letters, numbers or _');
    const h = crypto.createHash('md5').update('OfflinePlayer:' + name).digest('hex');
    const acc = { type: 'offline', name, uuid: h };
    cfg.accounts = cfg.accounts.filter((a) => a.uuid !== acc.uuid);
    cfg.accounts.push(acc);
    cfg.selected = acc.uuid;
    saveCfg();
    return accList();
  });
  ipcMain.handle('acc:select', (_e, uuid) => { cfg.selected = uuid; saveCfg(); return accList(); });
  ipcMain.handle('acc:remove', (_e, uuid) => {
    cfg.accounts = cfg.accounts.filter((a) => a.uuid !== uuid);
    if (cfg.selected === uuid) cfg.selected = cfg.accounts.length ? cfg.accounts[0].uuid : null;
    saveCfg();
    return accList();
  });
  ipcMain.handle('skin:get', () => currentSkin());
  ipcMain.handle('skin:upload', (_e, args) => uploadSkin(args));
  ipcMain.handle('launch:start', (_e, args) => launchGame(args));
  ipcMain.handle('mods:list', (_e, { version, loader }) => {
    const dir = path.join(INSTANCES, `${version}-${loader}`, 'mods');
    try { return fs.readdirSync(dir).filter((f) => f.endsWith('.jar')); } catch { return []; }
  });
  ipcMain.handle('mods:open', (_e, { version, loader }) => {
    const dir = path.join(INSTANCES, `${version}-${loader}`, 'mods');
    fs.mkdirSync(dir, { recursive: true });
    return shell.openPath(dir);
  });
  ipcMain.handle('folder:open', () => { fs.mkdirSync(DATA, { recursive: true }); return shell.openPath(DATA); });
  ipcMain.handle('open:url', (_e, url) => { if (/^https:\/\//.test(url)) shell.openExternal(url); });
  ipcMain.handle('win:min', () => win && win.minimize());
  ipcMain.handle('win:close', () => app.quit());
}

function createWindow() {
  win = new BrowserWindow({
    width: 1100, height: 700, minWidth: 900, minHeight: 600,
    frame: false, backgroundColor: '#0b0b12', show: false,
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false, sandbox: false }
  });
  win.removeMenu();
  win.loadFile(path.join(__dirname, 'renderer', 'index.html'));
  win.once('ready-to-show', () => win.show());
  win.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
}

app.whenReady().then(() => {
  loadCfg();
  fs.mkdirSync(DATA, { recursive: true });
  wire();
  createWindow();
});
app.on('window-all-closed', () => app.quit());

'use strict';
(() => {
const api = window.api;
const $ = (s, r = document) => r.querySelector(s);
const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

window.addEventListener('error', (e) => { const t = document.createElement('div'); t.className = 'toast'; t.textContent = 'UI error: ' + e.message; document.body.appendChild(t); });
const state = { page: 'play', cfg: {}, accounts: [], versions: [], version: '1.21.11', loader: 'fabric', launching: false, logs: [], loginCode: null };

function toast(msg, ok) {
  const t = document.createElement('div');
  t.className = 'toast' + (ok ? ' ok' : '');
  t.textContent = msg;
  document.body.appendChild(t);
  setTimeout(() => t.remove(), 6000);
}
async function guard(fn) {
  try { return await fn(); } catch (e) { toast((e && e.message ? e.message : String(e)).replace(/^Error invoking remote method '[^']+': (Error: )?/, '')); }
}

// ------------------------------------------------------------------ chrome
function selectedAcc() { return state.accounts.find((a) => a.selected); }

function refreshChrome() {
  $('#chipVer').textContent = state.version;
  $('#verBtnText').textContent = state.version;
  $('#chipLoader').textContent = state.loader === 'fabric' ? 'Fabric' : 'Vanilla';
  const fv = state.version === '1.21.11' && state.loader === 'fabric';
  $('#chipFv').style.display = fv ? '' : 'none';
  const a = selectedAcc();
  $('#uname').textContent = a ? a.name : 'Not signed in';
  $('#utype').textContent = a ? (a.type === 'msa' ? 'Microsoft account' : 'Offline account') : 'Add an account';
  $('#avatar').textContent = a ? a.name[0].toUpperCase() : '?';
  document.querySelectorAll('#loaderSeg button').forEach((b) => b.classList.toggle('on', b.dataset.l === state.loader));
}

function shownVersions() {
  const q = ($('#verSearch') ? $('#verSearch').value : '').trim().toLowerCase();
  return state.versions.filter((v) => (v.type === 'release' || state.cfg.showSnapshots) && (!q || v.id.toLowerCase().includes(q)));
}
function renderVerList() {
  const list = shownVersions();
  $('#verList').innerHTML = list.length ? list.map((v) => `<button class="vitem ${v.id === state.version ? 'sel' : ''}" data-v="${esc(v.id)}"><span>${esc(v.id)}</span><small>${v.frostveil ? 'FROSTVEIL' : v.type === 'snapshot' ? 'SNAPSHOT' : ''}</small></button>`).join('') : '<div class="vitem"><span>No versions found</span></div>';
  document.querySelectorAll('#verList .vitem[data-v]').forEach((b) => (b.onclick = () => { chooseVersion(b.dataset.v); closeVerPop(); }));
}
function fillVersionSelect() {
  const list = state.versions.filter((v) => v.type === 'release' || state.cfg.showSnapshots);
  if (!list.some((v) => v.id === state.version) && list.length) state.version = list[0].id;
  $('#verBtnText').textContent = state.version;
  renderVerList();
}
function chooseVersion(id) {
  state.version = id; state.cfg.lastVersion = id;
  api.invoke('cfg:set', { lastVersion: id });
  render();
}
function openVerPop() {
  $('#verPop').classList.remove('hidden');
  $('#verSearch').value = '';
  renderVerList();
  const sel = $('#verList .sel'); if (sel) sel.scrollIntoView({ block: 'center' });
  $('#verSearch').focus();
}
function closeVerPop() { $('#verPop').classList.add('hidden'); }

function setProgress(p) { $('#pfill').style.width = Math.round(Math.max(0, Math.min(1, p)) * 100) + '%'; }

// ------------------------------------------------------------------ pages
const FEATURES = [
  ['Keystrokes & CPS', 'Clean input overlays with click counters.'],
  ['Totem Animation', 'Custom or lowered totem pop animation.'],
  ['HUD Designer', 'Drag, snap and resize every widget.'],
  ['Theme Studio', 'Gradients, RGB, HEX and animated themes.'],
  ['FPS Tuner', 'Render presets, leaves, clouds and particles.'],
  ['Target HUD', 'Health, armor and combat info at a glance.']
];

function pagePlay() {
  const a = selectedAcc();
  return `
  <div class="hero">
    <div>
      <h1>Play smarter.<br><span>Fight sharper.</span></h1>
      <p class="sub">Frostveil Launcher installs Fabric, Fabric API and the Frostveil PvP client for you. Pick a version, press launch, and open the client menu in-game with <b>Right Shift</b>.</p>
      <div class="btnrow">
        <button class="btn pri" id="goLaunch">Launch Now</button>
        <button class="btn" data-go="versions">Choose Version</button>
        ${a ? '' : '<button class="btn" data-go="account">Add Account</button>'}
      </div>
    </div>
    <div class="card tour"><div class="ic">&#9733;</div><b>PvP Client Included</b><p>Modules, HUD designer and a full theme studio ship with every 1.21.11 launch.</p></div>
  </div>
  <div class="stats">
    <div class="card stat"><label>Version</label><div>${esc(state.version)}</div></div>
    <div class="card stat"><label>Loader</label><div>${state.loader === 'fabric' ? 'Fabric' : 'Vanilla'}</div></div>
    <div class="card stat"><label>Memory</label><div>${(state.cfg.ram / 1024).toFixed(1)} GB</div></div>
    <div class="card stat"><label>Account</label><div>${a ? esc(a.name) : '-'}</div></div>
  </div>
  <h2>Included Features</h2>
  <div class="grid3">${FEATURES.map((f) => `<div class="card mod"><div class="mi">&#9670;</div><b>${f[0]}</b><span>${f[1]}</span></div>`).join('')}</div>`;
}

function pageVersions() {
  const list = state.versions.filter((v) => v.type === 'release' || state.cfg.showSnapshots);
  return `<h1 style="font-size:26px">Versions</h1>
  <p class="sub" style="margin-bottom:14px">Select the version to launch. The Frostveil client currently supports <b>1.21.11</b>; other versions run with Fabric + Fabric API only, or Vanilla.</p>
  <div class="list">${list.map((v) => `
    <div class="row ${v.id === state.version ? 'sel' : ''}" data-ver="${esc(v.id)}">
      <div class="g"><b>${esc(v.id)}</b> <small>${esc(v.time.slice(0, 10))}</small></div>
      ${v.frostveil ? '<span class="tag fv">Frostveil client</span>' : ''}
      ${v.fabric ? '<span class="tag">Fabric</span>' : '<span class="tag">Vanilla only</span>'}
      ${v.type === 'snapshot' ? '<span class="tag">Snapshot</span>' : ''}
    </div>`).join('')}</div>`;
}

function pageMods() {
  return `<h1 style="font-size:26px">Mods &amp; Features</h1>
  <p class="sub">Mods installed for <b>${esc(state.version)}</b> (${state.loader === 'fabric' ? 'Fabric' : 'Vanilla'}). Drop extra Fabric mods into the folder; they load on next launch.</p>
  <div class="btnrow"><button class="btn pri" id="openMods">Open mods folder</button><button class="btn" id="openData">Open launcher folder</button></div>
  <div class="list" id="modList" style="margin-top:16px"><div class="row"><small>Loading...</small></div></div>`;
}

function pageSkins() {
  const a = selectedAcc();
  return `<h1 style="font-size:26px;margin-bottom:6px">Skins</h1>
  <p class="sub" style="margin:0 0 18px">${a && a.type === 'msa' ? 'Your current skin is shown in 3D. Pick a PNG to preview it, then apply it to your account.' : 'Sign in with Microsoft to see and change your real skin. You can still preview any skin PNG here.'}</p>
  <div class="skinwrap">
    <div class="card skincard"><canvas id="skinCanvas" width="600" height="760" style="width:300px;height:380px"></canvas><div class="hint">Drag to rotate</div></div>
    <div class="card" style="flex:1;min-width:300px;max-width:460px">
      <b id="skinTitle">${a ? esc(a.name) : 'No account'}</b>
      <p class="sub" id="skinInfo" style="margin-top:6px">Loading skin...</p>
      <label class="drop" id="drop" style="margin-top:14px">Click or drop a skin PNG here<br><small>64x64 (or 64x32)</small><input type="file" id="skinFile" accept="image/png" hidden></label>
      <div class="field" style="margin-top:14px"><label>MODEL</label>
        <div class="seg" id="skinVar" style="width:max-content"><button data-v="classic" class="on">Classic (Steve)</button><button data-v="slim">Slim (Alex)</button></div></div>
      <div class="btnrow">
        <button class="btn pri" id="skinApply" disabled>Apply to my account</button>
        <button class="btn" id="skinReset">Reset preview</button>
      </div>
    </div>
  </div>`;
}

function pageConsole() { return `<h1 style="font-size:26px;margin-bottom:14px">Console</h1><pre class="log" id="logBox">${esc(state.logs.join('\n'))}</pre>`; }

function pageSettings() {
  const c = state.cfg;
  return `<h1 style="font-size:26px;margin-bottom:18px">Settings</h1>
  <div class="form">
    <div><label>Memory (MB): <b id="ramVal">${c.ram}</b></label><input type="range" id="ram" min="1024" max="16384" step="512" value="${c.ram}" style="width:100%;accent-color:#a855f7"></div>
    <div><label>Java path (leave empty to download the right Java automatically)</label><input type="text" id="java" value="${esc(c.javaPath)}" placeholder="Automatic"></div>
    <div class="check"><input type="checkbox" id="snap" ${c.showSnapshots ? 'checked' : ''}><span>Show snapshot versions</span></div>
    <div class="check"><input type="checkbox" id="closeL" ${c.closeOnLaunch ? 'checked' : ''}><span>Close the launcher when the game starts</span></div>
    <div><label>Azure application (client) ID - needed for Microsoft sign-in</label><input type="text" id="cid" value="${esc(c.clientId)}" placeholder="00000000-0000-0000-0000-000000000000"></div>
    <div class="help"><b>Microsoft sign-in setup (one time, free):</b><br>
      1. Open <a data-url="https://portal.azure.com/#view/Microsoft_AAD_RegisteredApps/ApplicationsListBlade">Azure App registrations</a> and create a <i>New registration</i>.<br>
      2. Supported account types: <i>Personal Microsoft accounts only</i> (or any directory + personal).<br>
      3. Redirect URI: platform <i>Mobile and desktop</i>, value <code>https://login.microsoftonline.com/common/oauth2/nativeclient</code>.<br>
      4. Under Authentication, set <i>Allow public client flows</i> to <b>Yes</b>.<br>
      5. Copy the Application (client) ID here.<br>
      6. Mojang must approve new apps for Minecraft login: submit the <a data-url="https://aka.ms/AppRegInfo">review form</a>. Until approved, Microsoft sign-in ends with a 403 error; use an Offline account to test meanwhile.</div>
    <div><button class="btn pri" id="saveSet">Save settings</button></div>
  </div>`;
}

function pageAccount() {
  const code = state.loginCode;
  return `<h1 style="font-size:26px;margin-bottom:14px">Account</h1>
  <div class="list" style="margin-bottom:18px">${state.accounts.length ? state.accounts.map((a) => `
    <div class="row ${a.selected ? 'sel' : ''}">
      <div class="g"><b>${esc(a.name)}</b> <small>${a.type === 'msa' ? 'Microsoft' : 'Offline'}</small></div>
      ${a.selected ? '<span class="tag ok">Selected</span>' : `<button class="btn" data-sel="${esc(a.uuid)}">Use</button>`}
      <button class="btn bad" data-rm="${esc(a.uuid)}">Remove</button>
    </div>`).join('') : '<div class="row"><small>No accounts yet.</small></div>'}</div>
  <div class="card" style="max-width:620px">
    <b>Sign in with Microsoft</b>
    <p class="sub" style="margin-top:6px">A browser opens where you enter a short code. Your password is never typed into this app.</p>
    ${code ? `<div class="code">${esc(code.code)}</div><p class="sub">Enter this code at <a style="color:#c9a0ff;cursor:pointer" data-url="${esc(code.url)}">${esc(code.url)}</a>. Waiting for you to finish...</p>` : ''}
    <div class="btnrow"><button class="btn pri" id="msLogin" ${code ? 'disabled' : ''}>Sign in with Microsoft</button></div>
  </div>
  <div class="card" style="max-width:620px;margin-top:14px">
    <b>Offline account</b>
    <p class="sub" style="margin-top:6px">Single-player and LAN testing only. Online servers require a Microsoft account that owns Minecraft.</p>
    <div class="btnrow"><input type="text" id="offName" placeholder="Username" maxlength="16"><button class="btn" id="offAdd">Add</button></div>
  </div>`;
}

function render() {
  if (state.skinViewer) { state.skinViewer.destroy(); state.skinViewer = null; }
  const page = $('#page');
  const fn = { play: pagePlay, versions: pageVersions, mods: pageMods, skins: pageSkins, console: pageConsole, settings: pageSettings, account: pageAccount }[state.page];
  page.innerHTML = fn();
  document.querySelectorAll('#nav button').forEach((b) => b.classList.toggle('active', b.dataset.page === state.page));
  bindPage();
  refreshChrome();
}

function go(p) { state.page = p; render(); }

function bindPage() {
  document.querySelectorAll('[data-go]').forEach((b) => (b.onclick = () => go(b.dataset.go)));
  document.querySelectorAll('[data-url]').forEach((b) => (b.onclick = () => api.invoke('open:url', b.dataset.url)));
  const gl = $('#goLaunch'); if (gl) gl.onclick = launch;

  document.querySelectorAll('[data-ver]').forEach((r) => (r.onclick = () => {
    state.version = r.dataset.ver; state.cfg.lastVersion = state.version;
    api.invoke('cfg:set', { lastVersion: state.version });
    render();
  }));

  if (state.page === 'mods') {
    api.invoke('mods:list', { version: state.version, loader: state.loader }).then((files) => {
      $('#modList').innerHTML = files.length
        ? files.map((f) => `<div class="row"><div class="g">${esc(f)}</div>${f === 'frostveil.jar' ? '<span class="tag fv">Frostveil client</span>' : ''}</div>`).join('')
        : '<div class="row"><small>Nothing installed yet. Launch the game once to install Fabric API and Frostveil.</small></div>';
    });
    $('#openMods').onclick = () => guard(() => api.invoke('mods:open', { version: state.version, loader: state.loader }));
    $('#openData').onclick = () => api.invoke('folder:open');
  }
  if (state.page === 'skins') bindSkins();
  if (state.page === 'console') { const b = $('#logBox'); b.scrollTop = b.scrollHeight; }
  if (state.page === 'settings') {
    $('#ram').oninput = (e) => ($('#ramVal').textContent = e.target.value);
    $('#saveSet').onclick = () => guard(async () => {
      const patch = {
        ram: Number($('#ram').value), javaPath: $('#java').value.trim(), showSnapshots: $('#snap').checked,
        closeOnLaunch: $('#closeL').checked, clientId: $('#cid').value.trim()
      };
      await api.invoke('cfg:set', patch);
      Object.assign(state.cfg, patch);
      fillVersionSelect(); refreshChrome();
      toast('Settings saved', true);
    });
  }
  if (state.page === 'account') {
    const ms = $('#msLogin');
    if (ms) ms.onclick = () => guard(async () => {
      state.loginCode = null;
      try { state.accounts = await api.invoke('acc:login'); toast('Signed in', true); }
      finally { state.loginCode = null; }
      render();
    });
    $('#offAdd').onclick = () => guard(async () => { state.accounts = await api.invoke('acc:offline', $('#offName').value); render(); });
    document.querySelectorAll('[data-sel]').forEach((b) => (b.onclick = async () => { state.accounts = await api.invoke('acc:select', b.dataset.sel); render(); }));
    document.querySelectorAll('[data-rm]').forEach((b) => (b.onclick = async () => { state.accounts = await api.invoke('acc:remove', b.dataset.rm); render(); }));
  }
}

// ------------------------------------------------------------------ skins
function loadImage(src) {
  return new Promise((res, rej) => { const i = new Image(); i.onload = () => res(i); i.onerror = () => rej(new Error('Could not read that image.')); i.src = src; });
}
function bindSkins() {
  const viewer = SkinViewer.create($('#skinCanvas'));
  state.skinViewer = viewer;
  let model = 'classic', pending = null;
  const info = $('#skinInfo'), applyBtn = $('#skinApply');
  const setModel = (m) => {
    model = m; viewer.setSlim(m === 'slim');
    document.querySelectorAll('#skinVar button').forEach((b) => b.classList.toggle('on', b.dataset.v === m));
  };
  async function loadCurrent() {
    pending = null; applyBtn.disabled = true;
    try {
      const sk = await api.invoke('skin:get');
      if (state.skinViewer !== viewer) return;
      if (sk.offline) { viewer.clear(); info.textContent = 'Offline accounts have no skin. Preview a PNG below, or sign in with Microsoft.'; return; }
      if (sk.none) { viewer.clear(); info.textContent = 'This account has no custom skin yet.'; return; }
      const img = await loadImage(sk.dataUrl);
      if (state.skinViewer !== viewer) return;
      viewer.setSkin(img, sk.variant === 'slim'); setModel(sk.variant);
      info.textContent = 'Showing your current skin (' + (sk.variant === 'slim' ? 'slim' : 'classic') + ' model).';
    } catch (e) { info.textContent = (e.message || String(e)).replace(/^Error invoking remote method '[^']+': (Error: )?/, ''); }
  }
  async function pick(file) {
    if (!file) return;
    if (file.type !== 'image/png') { toast('Please choose a PNG file.'); return; }
    const dataUrl = await new Promise((res, rej) => { const r = new FileReader(); r.onload = () => res(r.result); r.onerror = rej; r.readAsDataURL(file); });
    const img = await loadImage(dataUrl);
    if (img.width !== 64 || (img.height !== 64 && img.height !== 32)) { toast(`Skin must be 64x64 (or 64x32). That image is ${img.width}x${img.height}.`); return; }
    viewer.setSkin(img, model === 'slim');
    pending = dataUrl.split(',')[1];
    const a = selectedAcc();
    applyBtn.disabled = !(a && a.type === 'msa');
    info.textContent = a && a.type === 'msa' ? 'Previewing "' + file.name + '". Press Apply to use it.' : 'Previewing "' + file.name + '". Sign in with Microsoft to apply it.';
  }
  const input = $('#skinFile'), drop = $('#drop');
  input.onchange = () => guard(() => pick(input.files[0]));
  drop.ondragover = (e) => { e.preventDefault(); drop.classList.add('over'); };
  drop.ondragleave = () => drop.classList.remove('over');
  drop.ondrop = (e) => { e.preventDefault(); drop.classList.remove('over'); guard(() => pick(e.dataTransfer.files[0])); };
  document.querySelectorAll('#skinVar button').forEach((b) => (b.onclick = () => setModel(b.dataset.v)));
  $('#skinReset').onclick = loadCurrent;
  applyBtn.onclick = () => guard(async () => {
    if (!pending) return;
    applyBtn.disabled = true; info.textContent = 'Uploading skin...';
    await api.invoke('skin:upload', { base64: pending, variant: model });
    toast('Skin updated!', true);
    await loadCurrent();
  }).then(() => { if (pending) applyBtn.disabled = false; });
  loadCurrent();
}

// ------------------------------------------------------------------ launching
async function launch() {
  if (state.launching) return;
  if (!selectedAcc()) { toast('Add an account first.'); go('account'); return; }
  state.launching = true;
  $('#launchBtn').disabled = true; $('#launchLabel').textContent = 'Launching...'; $('#launchTag').textContent = 'WORKING';
  setProgress(0.05);
  try {
    await api.invoke('cfg:set', { lastVersion: state.version, lastLoader: state.loader });
    await api.invoke('launch:start', { version: state.version, loader: state.loader });
    $('#launchLabel').textContent = 'Running'; $('#launchTag').textContent = 'PLAYING';
    setProgress(1);
  } catch (e) {
    toast((e.message || String(e)).replace(/^Error invoking remote method '[^']+': (Error: )?/, ''));
    $('#statusText').textContent = 'Failed - see Console';
    resetLaunch();
  }
}
function resetLaunch() {
  state.launching = false;
  $('#launchBtn').disabled = false; $('#launchLabel').textContent = 'Launch Game'; $('#launchTag').textContent = 'READY';
  setProgress(0);
}

// ------------------------------------------------------------------ events
api.on('status', (m) => { $('#statusText').textContent = m; });
api.on('log', (m) => {
  state.logs.push(m); if (state.logs.length > 1500) state.logs.shift();
  const b = $('#logBox'); if (b) { b.textContent += '\n' + m; b.scrollTop = b.scrollHeight; }
});
api.on('progress', (p) => {
  if (p && p.total) setProgress(p.value / p.total);
  if (p && p.label && typeof p.value === 'number') $('#statusText').textContent = `${p.label} ${Math.round((p.value / Math.max(1, p.total)) * 100)}%`;
});
api.on('closed', (code) => { $('#statusText').textContent = code === 0 ? 'Game closed' : 'Game exited (code ' + code + ')'; resetLaunch(); });
api.on('login-code', (c) => { state.loginCode = c; if (state.page === 'account') render(); });

// ------------------------------------------------------------------ boot
document.querySelectorAll('#nav button').forEach((b) => (b.onclick = () => go(b.dataset.page)));
$('#wMin').onclick = () => api.invoke('win:min');
$('#wClose').onclick = () => api.invoke('win:close');
$('#launchBtn').onclick = launch;
$('#verBtn').onclick = (e) => { e.stopPropagation(); if ($('#verPop').classList.contains('hidden')) openVerPop(); else closeVerPop(); };
$('#verPop').onclick = (e) => e.stopPropagation();
$('#verSearch').oninput = renderVerList;
document.addEventListener('click', closeVerPop);
document.addEventListener('keydown', (e) => { if (e.key === 'Escape') closeVerPop(); });
document.querySelectorAll('#loaderSeg button').forEach((b) => (b.onclick = () => { state.loader = b.dataset.l; api.invoke('cfg:set', { lastLoader: state.loader }); render(); }));

(async function init() {
  state.cfg = await api.invoke('cfg:get');
  state.accounts = await api.invoke('acc:list');
  state.version = state.cfg.lastVersion || '1.21.11';
  state.loader = state.cfg.lastLoader || 'fabric';
  render();
  try {
    state.versions = await api.invoke('versions:list');
    fillVersionSelect(); render();
  } catch (e) {
    $('#statusText').textContent = 'Offline - could not load versions';
  }
})();
})();

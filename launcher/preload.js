const { contextBridge, ipcRenderer } = require('electron');

const INVOKE = new Set([
  'cfg:get', 'cfg:set', 'versions:list', 'acc:list', 'acc:login', 'acc:offline', 'acc:select', 'acc:remove',
  'launch:start', 'mods:list', 'mods:open', 'win:min', 'win:close', 'open:url', 'folder:open', 'skin:get', 'skin:upload'
]);
const EVENTS = new Set(['login-code', 'status', 'progress', 'log', 'closed']);

contextBridge.exposeInMainWorld('api', {
  invoke: (ch, ...args) => (INVOKE.has(ch) ? ipcRenderer.invoke(ch, ...args) : Promise.reject(new Error('blocked channel'))),
  on: (ch, cb) => { if (EVENTS.has(ch)) ipcRenderer.on(ch, (_e, data) => cb(data)); }
});

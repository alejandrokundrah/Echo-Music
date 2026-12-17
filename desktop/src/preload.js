'use strict';
const { contextBridge, ipcRenderer } = require('electron');
const inv = (c, ...a) => ipcRenderer.invoke(c, ...a);
contextBridge.exposeInMainWorld('echo', {
  home: () => inv('yt:home'),
  search: (q) => inv('yt:search', q),
  suggest: (q) => inv('yt:suggest', q),
  album: (id) => inv('yt:album', id),
  playlist: (id) => inv('yt:playlist', id),
  artist: (id) => inv('yt:artist', id),
  related: (id) => inv('yt:related', id),
  lyrics: (id) => inv('yt:lyrics', id),
  stream: (id) => inv('yt:stream', id),
  getStore: () => inv('store:get'),
  setStore: (k, v) => inv('store:set', k, v),
});

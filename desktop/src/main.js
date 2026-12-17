'use strict';
// Echo Music for Windows - main process (CommonJS; youtubei.js is ESM so it is imported dynamically).
const { app, BrowserWindow, ipcMain, session, shell, Menu } = require('electron');
const path = require('path');
const fs = require('fs');

let yt = null;
let ytPromise = null;
let win = null;

// ---------- tiny JSON store (likes, history, playlists, profile) ----------
const storeFile = () => path.join(app.getPath('userData'), 'echo-store.json');
const defaults = { likes: [], history: [], playlists: [], profile: { name: 'Alejandro' }, volume: 1 };
let store = null;
function loadStore() {
  if (store) return store;
  try { store = { ...defaults, ...JSON.parse(fs.readFileSync(storeFile(), 'utf8')) }; }
  catch { store = { ...defaults }; }
  return store;
}
let saveTimer = null;
function saveStore() {
  clearTimeout(saveTimer);
  saveTimer = setTimeout(() => {
    try { fs.writeFileSync(storeFile(), JSON.stringify(store)); } catch (e) { console.error('store save', e); }
  }, 200);
}

// ---------- YouTube Music ----------
async function getYT() {
  if (yt) return yt;
  if (!ytPromise) {
    ytPromise = import('youtubei.js').then(async (m) => {
      const Innertube = m.Innertube || m.default.Innertube;
      yt = await Innertube.create({ lang: 'en', location: 'US', retrieve_player: true });
      return yt;
    }).catch((e) => { ytPromise = null; throw e; });
  }
  return ytPromise;
}

const txt = (t) => (t == null ? '' : typeof t === 'string' ? t : (t.text ?? String(t)));
const bestThumb = (arr) => {
  const list = Array.isArray(arr) ? arr : (arr?.contents || arr?.thumbnails || []);
  if (!list.length) return '';
  const t = list[list.length - 1];
  let u = t.url || '';
  if (u.startsWith('//')) u = 'https:' + u;
  // upscale googleusercontent covers
  return u.replace(/=w\d+-h\d+[^&]*$/, '=w544-h544-l90-rj').replace(/=s\d+[^&]*$/, '=s544');
};

function songFrom(i) {
  const id = i.id || i.video_id || i.endpoint?.payload?.videoId;
  if (!id) return null;
  const artists = (i.artists || (i.author ? [i.author] : [])).map((a) => a?.name).filter(Boolean);
  let artist = artists.join(', ');
  if (!artist && i.subtitle) artist = txt(i.subtitle).replace(/^(Song|Video|Single|EP|Album)\s*[•·]\s*/i, '');
  return {
    id,
    title: txt(i.title),
    artist,
    album: i.album?.name || '',
    duration: i.duration?.seconds || 0,
    cover: bestThumb(i.thumbnails || i.thumbnail),
  };
}

function cardFrom(i) {
  const type = i.item_type || i.type || '';
  const s = songFrom(i);
  const isSong = type === 'song' || type === 'video' || type === 'MusicResponsiveListItem' && s;
  const endpointId = i.endpoint?.payload?.browseId || i.endpoint?.payload?.playlistId || '';
  if ((type === 'song' || type === 'video') && s) return { kind: 'song', ...s };
  if (type === 'album' || type === 'playlist' || type === 'endpoint' || type === 'artist') {
    return {
      kind: type === 'artist' ? 'artist' : type === 'album' ? 'album' : 'playlist',
      id: i.id || endpointId,
      title: txt(i.title) || txt(i.name),
      artist: txt(i.subtitle) || (i.author?.name ?? ''),
      cover: bestThumb(i.thumbnails || i.thumbnail),
    };
  }
  if (s && isSong) return { kind: 'song', ...s };
  return null;
}

ipcMain.handle('yt:home', async () => {
  const y = await getYT();
  const feed = await y.music.getHomeFeed();
  const sections = [];
  for (const sec of feed.sections || []) {
    const title = txt(sec.header?.title);
    const items = (sec.contents || []).map(cardFrom).filter(Boolean);
    if (title && items.length) sections.push({ title, items });
  }
  return sections;
});

ipcMain.handle('yt:search', async (_e, query) => {
  const y = await getYT();
  const r = await y.music.search(query);
  const out = { songs: [], videos: [], albums: [], artists: [], playlists: [] };
  const take = (shelf, kind) => (shelf?.contents || []).map((i) => {
    const c = cardFrom(i); return c ? c : null;
  }).filter(Boolean);
  out.songs = take(r.songs, 'song');
  out.videos = take(r.videos, 'video');
  out.albums = take(r.albums, 'album');
  out.artists = take(r.artists, 'artist');
  out.playlists = take(r.playlists, 'playlist');
  return out;
});

ipcMain.handle('yt:suggest', async (_e, q) => {
  try { const y = await getYT(); const s = await y.music.getSearchSuggestions(q); return (s || []).flatMap((x) => x.suggestions || []).map((x) => txt(x.suggestion)).slice(0, 8); }
  catch { return []; }
});

ipcMain.handle('yt:album', async (_e, id) => {
  const y = await getYT();
  const a = await y.music.getAlbum(id);
  const h = a.header;
  return {
    title: txt(h?.title), subtitle: txt(h?.subtitle), cover: bestThumb(h?.thumbnails || h?.thumbnail),
    tracks: (a.contents || []).map(songFrom).filter(Boolean).map((s) => ({ ...s, cover: s.cover || bestThumb(h?.thumbnails || h?.thumbnail) })),
  };
});

ipcMain.handle('yt:playlist', async (_e, id) => {
  const y = await getYT();
  const p = await y.music.getPlaylist(id);
  const h = p.header;
  return {
    title: txt(h?.title), subtitle: txt(h?.subtitle), cover: bestThumb(h?.thumbnails || h?.thumbnail),
    tracks: (p.contents || []).map(songFrom).filter(Boolean),
  };
});

ipcMain.handle('yt:artist', async (_e, id) => {
  const y = await getYT();
  const a = await y.music.getArtist(id);
  const tracks = [];
  const albums = [];
  for (const sec of a.sections || []) {
    for (const i of sec.contents || []) {
      const c = cardFrom(i);
      if (!c) continue;
      if (c.kind === 'song') tracks.push(c); else if (c.kind === 'album') albums.push(c);
    }
  }
  return { title: txt(a.header?.title), cover: bestThumb(a.header?.thumbnail || a.header?.thumbnails), tracks, albums };
});

ipcMain.handle('yt:related', async (_e, videoId) => {
  const y = await getYT();
  const q = await y.music.getUpNext(videoId);
  return (q?.contents || []).map((i) => {
    const it = i.contents ? i.contents[0] : i;
    const id = it.video_id;
    if (!id) return null;
    return { id, title: txt(it.title), artist: (it.artists || []).map((a) => a.name).join(', '), duration: it.duration?.seconds || 0, cover: bestThumb(it.thumbnail) };
  }).filter(Boolean);
});

ipcMain.handle('yt:lyrics', async (_e, videoId) => {
  try { const y = await getYT(); const l = await y.music.getLyrics(videoId); return l?.description ? txt(l.description) : ''; }
  catch { return ''; }
});

// Resolve a playable audio URL; try several clients until one gives a URL.
const urlCache = new Map();
ipcMain.handle('yt:stream', async (_e, videoId) => {
  const c = urlCache.get(videoId);
  if (c && c.exp > Date.now()) return c.url;
  const y = await getYT();
  const clients = ['IOS', 'ANDROID', 'YTMUSIC_ANDROID', 'TV', 'ANDROID_VR', 'WEB'];
  let lastErr = null;
  for (const client of clients) {
    try {
      const f = await y.getStreamingData(videoId, { type: 'audio', quality: 'best', client });
      if (f && f.url) {
        urlCache.set(videoId, { url: f.url, exp: Date.now() + 90 * 60 * 1000 });
        return f.url;
      }
    } catch (e) { lastErr = e; }
  }
  throw new Error('No playable stream (' + (lastErr?.message || 'unknown') + ')');
});

// ---------- local data ----------
ipcMain.handle('store:get', () => loadStore());
ipcMain.handle('store:set', (_e, key, value) => { loadStore()[key] = value; saveStore(); return true; });

// ---------- window ----------
function createWindow() {
  win = new BrowserWindow({
    width: 1280, height: 820, minWidth: 900, minHeight: 620,
    backgroundColor: '#0b0b0e',
    title: 'Echo Music',
    icon: path.join(__dirname, 'logo.png'),
    autoHideMenuBar: true,
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false, sandbox: true },
  });
  Menu.setApplicationMenu(null);
  win.loadFile(path.join(__dirname, 'renderer', 'index.html'));
  win.webContents.setWindowOpenHandler(({ url }) => { shell.openExternal(url); return { action: 'deny' }; });
}

app.whenReady().then(() => {
  // googlevideo checks Origin/Referer/User-Agent; give it what the YouTube Music web player sends.
  session.defaultSession.webRequest.onBeforeSendHeaders(
    { urls: ['*://*.googlevideo.com/*', '*://*.youtube.com/*', '*://*.ytimg.com/*'] },
    (details, cb) => {
      const h = details.requestHeaders;
      if (/googlevideo\.com/.test(details.url)) {
        h.Origin = 'https://music.youtube.com';
        h.Referer = 'https://music.youtube.com/';
        h['User-Agent'] = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36';
      }
      cb({ requestHeaders: h });
    });
  createWindow();
  getYT().catch((e) => console.error('yt init', e.message));
  app.on('activate', () => { if (!BrowserWindow.getAllWindows().length) createWindow(); });
});
app.on('window-all-closed', () => { if (process.platform !== 'darwin') app.quit(); });

'use strict';
const $ = (s, r = document) => r.querySelector(s);
const view = $('#view');
const audio = new Audio();
audio.preload = 'auto';

const ICON = {
  play: '<svg viewBox="0 0 24 24"><path d="M8 5v14l11-7z"/></svg>',
  pause: '<svg viewBox="0 0 24 24"><path d="M6 5h4v14H6zm8 0h4v14h-4z"/></svg>',
  heart: '<svg viewBox="0 0 24 24"><path d="M12 21s-8-5.2-8-11a4.5 4.5 0 0 1 8-2.8A4.5 4.5 0 0 1 20 10c0 5.8-8 11-8 11z"/></svg>',
};
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const fmt = (s) => { s = Math.max(0, Math.floor(s || 0)); return Math.floor(s / 60) + ':' + String(s % 60).padStart(2, '0'); };
let toastT;
function toast(m) { const t = $('#toast'); t.textContent = m; t.classList.add('show'); clearTimeout(toastT); toastT = setTimeout(() => t.classList.remove('show'), 2600); }

// ---------------- store ----------------
let store = { likes: [], history: [], playlists: [], profile: { name: 'Alejandro' }, volume: 1 };
const save = (k) => window.echo.setStore(k, store[k]);
const isLiked = (id) => store.likes.some((s) => s.id === id);
function toggleLike(s) {
  if (isLiked(s.id)) store.likes = store.likes.filter((x) => x.id !== s.id);
  else store.likes.unshift({ id: s.id, title: s.title, artist: s.artist, cover: s.cover, duration: s.duration });
  save('likes'); paintLike(); if (route.name === 'library') render();
}
function pushHistory(s) {
  store.history = [{ id: s.id, title: s.title, artist: s.artist, cover: s.cover, duration: s.duration, at: Date.now() }, ...store.history.filter((x) => x.id !== s.id)].slice(0, 200);
  save('history');
}

// ---------------- player ----------------
const P = { queue: [], i: -1, shuffle: false, repeat: 0, loading: false, token: 0 };
const cur = () => P.queue[P.i];

async function playQueue(list, index = 0) {
  P.queue = list.slice(); P.i = index; await loadCurrent();
}
async function loadCurrent() {
  const s = cur(); if (!s) return;
  const token = ++P.token; P.loading = true;
  paintTrack(); paintPlay();
  try {
    const url = await window.echo.stream(s.id);
    if (token !== P.token) return;
    audio.src = url; await audio.play();
    pushHistory(s);
    if (P.i >= P.queue.length - 2) fillRelated(s.id);
  } catch (e) {
    if (token !== P.token) return;
    toast('Could not play this track — skipping');
    console.error(e);
    P.loading = false; paintPlay();
    if (P.i < P.queue.length - 1) { P.i++; loadCurrent(); }
  }
  if (token === P.token) { P.loading = false; paintPlay(); }
}
let relFor = null;
async function fillRelated(id) {
  if (relFor === id) return; relFor = id;
  try {
    const r = await window.echo.related(id);
    const have = new Set(P.queue.map((x) => x.id));
    P.queue.push(...r.filter((x) => !have.has(x.id)));
  } catch { /* ignore */ }
}
function next(auto) {
  if (!P.queue.length) return;
  if (auto && P.repeat === 2) { audio.currentTime = 0; audio.play(); return; }
  if (P.shuffle && P.queue.length > 1) { let n; do { n = Math.floor(Math.random() * P.queue.length); } while (n === P.i); P.i = n; }
  else if (P.i < P.queue.length - 1) P.i++;
  else if (P.repeat === 1) P.i = 0;
  else { audio.pause(); paintPlay(); return; }
  loadCurrent();
}
function prev() {
  if (audio.currentTime > 4 || P.i === 0) { audio.currentTime = 0; return; }
  P.i--; loadCurrent();
}
const toggle = () => { if (!cur()) return; audio.paused ? audio.play() : audio.pause(); };

audio.addEventListener('ended', () => next(true));
audio.addEventListener('play', paintPlay);
audio.addEventListener('pause', paintPlay);
audio.addEventListener('timeupdate', () => {
  const d = audio.duration || cur()?.duration || 0, t = audio.currentTime;
  const pct = d ? (t / d) * 100 : 0;
  $('#barFill').style.width = pct + '%'; $('#pFill').style.width = pct + '%';
  $('#barTime').textContent = fmt(t); $('#pCur').textContent = fmt(t); $('#pDur').textContent = fmt(d);
});
function seekFromEvent(el, ev) {
  const r = el.getBoundingClientRect(); const d = audio.duration || cur()?.duration || 0;
  if (d) audio.currentTime = Math.min(1, Math.max(0, (ev.clientX - r.left) / r.width)) * d;
}
['barLine', 'pLine'].forEach((id) => {
  const el = $('#' + id); let drag = false;
  el.addEventListener('mousedown', (e) => { drag = true; seekFromEvent(el, e); });
  window.addEventListener('mousemove', (e) => { if (drag) seekFromEvent(el, e); });
  window.addEventListener('mouseup', () => { drag = false; });
});

function paintPlay() {
  const playing = !audio.paused && !P.loading;
  const ic = P.loading ? '<svg viewBox="0 0 24 24" style="animation:spin 1s linear infinite"><path d="M12 4a8 8 0 1 0 8 8h-2a6 6 0 1 1-6-6z"/></svg>' : playing ? ICON.pause : ICON.play;
  $('#bPlay').innerHTML = ic; $('#pPlay').innerHTML = ic;
  if ('mediaSession' in navigator) navigator.mediaSession.playbackState = playing ? 'playing' : 'paused';
  document.querySelectorAll('.song').forEach((n) => n.classList.toggle('cur', n.dataset.id === cur()?.id));
}
const spin = document.createElement('style'); spin.textContent = '@keyframes spin{to{transform:rotate(360deg)}}'; document.head.appendChild(spin);

function paintLike() { const s = cur(); $('#pLike').classList.toggle('on', !!s && isLiked(s.id)); document.querySelectorAll('.lk').forEach((n) => n.classList.toggle('on', isLiked(n.dataset.id))); }

// dominant colour -> deep tone (mirrors the app's cover-derived background)
function toneFrom(img) {
  try {
    const c = document.createElement('canvas'); c.width = c.height = 16; const x = c.getContext('2d');
    x.drawImage(img, 0, 0, 16, 16); const d = x.getImageData(0, 0, 16, 16).data;
    let r = 0, g = 0, b = 0, n = 0;
    for (let i = 0; i < d.length; i += 4) { const mx = Math.max(d[i], d[i + 1], d[i + 2]), mn = Math.min(d[i], d[i + 1], d[i + 2]); const w = 1 + (mx - mn) / 40; r += d[i] * w; g += d[i + 1] * w; b += d[i + 2] * w; n += w; }
    r /= n; g /= n; b /= n;
    const mx = Math.max(r, g, b) / 255, mn = Math.min(r, g, b) / 255; const l = (mx + mn) / 2;
    let h = 0; const dd = mx - mn;
    if (dd) { if (mx === r / 255) h = ((g - b) / 255 / dd) % 6; else if (mx === g / 255) h = (b - r) / 255 / dd + 2; else h = (r - g) / 255 / dd + 4; h *= 60; if (h < 0) h += 360; }
    const s = dd ? dd / (1 - Math.abs(2 * l - 1)) : 0;
    return `hsl(${Math.round(h)} ${Math.round(Math.min(.7, s) * 100)}% 22%)`;
  } catch { return '#2a1f3a'; }
}
function applyTone(url) {
  if (!url) return;
  const im = new Image(); im.crossOrigin = 'anonymous';
  im.onload = () => document.documentElement.style.setProperty('--tone', toneFrom(im));
  im.src = url;
}

function paintTrack() {
  const s = cur(); if (!s) return;
  $('#bar').classList.remove('hidden');
  $('#barCover').src = s.cover || ''; $('#barTitle').textContent = s.title; $('#barArtist').textContent = s.artist;
  $('#pCover').src = s.cover || ''; $('#pTitle').textContent = s.title; $('#pArtist').textContent = s.artist;
  $('#pAlbum').textContent = s.album || 'Now Playing';
  $('#pLyrics').classList.add('hidden'); $('#pLyricsBtn').classList.remove('on-state'); lyricsFor = null;
  applyTone(s.cover); paintLike(); paintPlay();
  document.title = s.title + ' — Echo Music';
  if ('mediaSession' in navigator) {
    navigator.mediaSession.metadata = new MediaMetadata({ title: s.title, artist: s.artist, album: s.album || '', artwork: s.cover ? [{ src: s.cover, sizes: '544x544' }] : [] });
  }
}
if ('mediaSession' in navigator) {
  navigator.mediaSession.setActionHandler('play', () => audio.play());
  navigator.mediaSession.setActionHandler('pause', () => audio.pause());
  navigator.mediaSession.setActionHandler('previoustrack', prev);
  navigator.mediaSession.setActionHandler('nexttrack', () => next(false));
  navigator.mediaSession.setActionHandler('seekbackward', () => { audio.currentTime -= 10; });
  navigator.mediaSession.setActionHandler('seekforward', () => { audio.currentTime += 10; });
}

$('#bPlay').onclick = toggle; $('#pPlay').onclick = toggle;
$('#bNext').onclick = () => next(false); $('#pNext').onclick = () => next(false);
$('#bPrev').onclick = prev; $('#pPrev').onclick = prev;
$('#pBack10').onclick = () => { audio.currentTime = Math.max(0, audio.currentTime - 10); };
$('#pFwd10').onclick = () => { audio.currentTime = Math.min(audio.duration || 1e9, audio.currentTime + 10); };
$('#pShuffle').onclick = (e) => { P.shuffle = !P.shuffle; e.currentTarget.classList.toggle('on-state', P.shuffle); };
$('#pRepeat').onclick = (e) => { P.repeat = (P.repeat + 1) % 3; e.currentTarget.classList.toggle('on-state', P.repeat > 0); toast(['Repeat off', 'Repeat all', 'Repeat one'][P.repeat]); };
$('#pLike').onclick = () => cur() && toggleLike(cur());
$('#bExpand').onclick = $('#barTrack').onclick = () => $('#player').classList.remove('hidden');
$('#pClose').onclick = () => $('#player').classList.add('hidden');
$('#pVol').oninput = (e) => { audio.volume = +e.target.value; store.volume = audio.volume; save('volume'); };
let lyricsFor = null;
$('#pLyricsBtn').onclick = async (e) => {
  const box = $('#pLyrics'); const s = cur(); if (!s) return;
  const show = box.classList.contains('hidden'); box.classList.toggle('hidden', !show); e.currentTarget.classList.toggle('on-state', show);
  if (show && lyricsFor !== s.id) { box.textContent = 'Loading lyrics…'; lyricsFor = s.id; try { box.textContent = (await window.echo.lyrics(s.id)) || 'No lyrics found for this track.'; } catch { box.textContent = 'No lyrics found for this track.'; } }
};
window.addEventListener('keydown', (e) => {
  if (e.target.tagName === 'INPUT' && e.target.type !== 'range') return;
  if (e.code === 'Space') { e.preventDefault(); toggle(); }
  else if (e.code === 'ArrowRight' && e.ctrlKey) next(false);
  else if (e.code === 'ArrowLeft' && e.ctrlKey) prev();
  else if (e.code === 'Escape') $('#player').classList.add('hidden');
});

// ---------------- views ----------------
const route = { name: 'home', arg: null };
const stack = [];
const go = (name, arg) => { stack.push({ ...route }); route.name = name; route.arg = arg; render(); };
document.querySelectorAll('[data-nav]').forEach((b) => b.onclick = () => { stack.length = 0; route.name = b.dataset.nav; route.arg = null; render(); });

function songRow(s, list, i) {
  return `<div class="song" data-id="${esc(s.id)}" data-list="${list}" data-i="${i}">
    <img src="${esc(s.cover)}" alt="" loading="lazy"><div><b>${esc(s.title)}</b><small>${esc(s.artist)}${s.album ? ' · ' + esc(s.album) : ''}</small></div>
    <span class="d">${s.duration ? fmt(s.duration) : ''}</span>
    <button class="lk ${isLiked(s.id) ? 'on' : ''}" data-id="${esc(s.id)}" title="Like">${ICON.heart}</button></div>`;
}
function cardHtml(c, key) {
  return `<div class="card ${c.kind === 'artist' ? 'artist' : ''}" data-key="${key}"><img src="${esc(c.cover)}" alt="" loading="lazy"><b>${esc(c.title)}</b><small>${esc(c.artist || (c.kind !== 'song' ? c.kind : ''))}</small></div>`;
}
let lists = {};  // list name -> items, used for click handling
function wire(root) {
  root.querySelectorAll('.song').forEach((n) => n.onclick = (e) => {
    const arr = lists[n.dataset.list]; const i = +n.dataset.i;
    if (e.target.closest('.lk')) { toggleLike(arr[i]); return; }
    playQueue(arr, i);
  });
  root.querySelectorAll('.card, .hcard').forEach((n) => n.onclick = () => openCard(lists[n.dataset.key.split(':')[0]][+n.dataset.key.split(':')[1]], n.dataset.key.split(':')[0]));
  root.querySelectorAll('[data-back]').forEach((n) => n.onclick = () => { const p = stack.pop(); if (p) { route.name = p.name; route.arg = p.arg; render(); } });
}
function openCard(c, listName) {
  if (!c) return;
  if (c.kind === 'song') {
    const songs = (lists[listName] || []).filter((x) => x.kind === 'song');
    playQueue(songs.length ? songs : [c], Math.max(0, songs.indexOf(c)));
  } else if (c.kind === 'album') go('album', c.id);
  else if (c.kind === 'artist') go('artist', c.id);
  else go('playlist', c.id);
}
const skeleton = (n = 8) => `<div class="row">${'<div class="skel"></div>'.repeat(n)}</div>`;
const errBox = (e) => `<div class="err">Couldn't load this right now.<br><small>${esc(e?.message || e)}</small></div>`;

async function render() {
  document.querySelectorAll('[data-nav]').forEach((b) => b.classList.toggle('on', b.dataset.nav === route.name || (route.name !== 'home' && ['album', 'playlist', 'artist'].includes(route.name) && false)));
  const my = ++renderToken; $('#main').scrollTop = 0;
  const fn = { home: vHome, search: vSearch, library: vLibrary, profile: vProfile, album: vDetail, playlist: vDetail, artist: vDetail }[route.name];
  await fn(my);
}
let renderToken = 0;

async function vHome(my) {
  view.innerHTML = `<div class="hero"><h1>Music That Truly Moves With You.</h1>
    <div class="chips"><button class="chip on" data-c="0">All</button><button class="chip" data-c="1">New Artists</button><button class="chip" data-c="2">Hot Tracks</button></div>
    <div id="hero">${skeleton(3)}</div></div><div id="secs"></div>`;
  let sections;
  try { sections = await window.echo.home(); } catch (e) { if (my === renderToken) $('#hero').innerHTML = errBox(e); return; }
  if (my !== renderToken) return;
  lists = {};
  const all = sections.flatMap((s) => s.items);
  const songs = all.filter((i) => i.kind === 'song');
  const artists = all.filter((i) => i.kind === 'artist');
  const mixes = all.filter((i) => i.kind !== 'song' && i.kind !== 'artist');
  const tabs = [(songs.length ? songs : mixes).concat(mixes).slice(0, 10), artists.length ? artists.slice(0, 10) : mixes.slice(0, 10), songs.slice(0, 10)];
  const paintHero = (k) => {
    const arr = tabs[k].length ? tabs[k] : tabs[0]; lists.hero = arr;
    $('#hero').innerHTML = `<div class="pager">${arr.map((c, i) => `<div class="hcard" data-key="hero:${i}"><img src="${esc(c.cover)}" alt=""><div class="t"><b>${esc(c.title)}</b><small>${esc(c.artist || c.kind)}</small><br><span class="white">${ICON.play.replace('<svg', '<svg')}${c.kind === 'song' ? 'Play Now' : 'Open'}</span></div></div>`).join('')}</div>`;
    wire($('#hero'));
  };
  paintHero(0);
  document.querySelectorAll('.chip').forEach((b) => b.onclick = () => { document.querySelectorAll('.chip').forEach((x) => x.classList.toggle('on', x === b)); paintHero(+b.dataset.c); });
  $('#secs').innerHTML = sections.map((s, si) => { lists['s' + si] = s.items; return `<h2 class="sec">${esc(s.title)}</h2><div class="row">${s.items.map((c, i) => cardHtml(c, `s${si}:${i}`)).join('')}</div>`; }).join('');
  wire($('#secs'));
}

let lastQuery = '';
async function vSearch(my) {
  view.innerHTML = `<div class="sbox glass"><svg viewBox="0 0 24 24"><path d="M10.5 3a7.5 7.5 0 0 1 5.9 12.1l4.3 4.3-1.4 1.4-4.3-4.3A7.5 7.5 0 1 1 10.5 3zm0 2a5.5 5.5 0 1 0 0 11 5.5 5.5 0 0 0 0-11z"/></svg><input id="q" placeholder="Songs, artists, albums…" value="${esc(lastQuery)}" autofocus></div><div class="sugg" id="sg"></div><div id="res"></div>`;
  const q = $('#q'); let t;
  const run = async (text) => {
    lastQuery = text; if (!text.trim()) { $('#res').innerHTML = ''; return; }
    $('#res').innerHTML = skeleton(6);
    try {
      const r = await window.echo.search(text); if (my !== renderToken) return;
      lists = { songs: r.songs, videos: r.videos, albums: r.albums, artists: r.artists, playlists: r.playlists };
      let h = '';
      if (r.songs.length) h += `<h2 class="sec">Songs</h2><div class="list">${r.songs.map((s, i) => songRow(s, 'songs', i)).join('')}</div>`;
      if (r.artists.length) h += `<h2 class="sec">Artists</h2><div class="row">${r.artists.map((c, i) => cardHtml(c, `artists:${i}`)).join('')}</div>`;
      if (r.albums.length) h += `<h2 class="sec">Albums</h2><div class="row">${r.albums.map((c, i) => cardHtml(c, `albums:${i}`)).join('')}</div>`;
      if (r.playlists.length) h += `<h2 class="sec">Playlists</h2><div class="row">${r.playlists.map((c, i) => cardHtml(c, `playlists:${i}`)).join('')}</div>`;
      if (r.videos.length) h += `<h2 class="sec">Videos</h2><div class="list">${r.videos.slice(0, 6).map((s, i) => songRow(s, 'videos', i)).join('')}</div>`;
      $('#res').innerHTML = h || '<p class="empty">No results.</p>'; wire($('#res')); paintPlay();
    } catch (e) { $('#res').innerHTML = errBox(e); }
  };
  q.addEventListener('keydown', (e) => { if (e.key === 'Enter') { clearTimeout(t); run(q.value); } });
  q.addEventListener('input', () => {
    clearTimeout(t); t = setTimeout(async () => {
      if (q.value.trim().length < 2) { $('#sg').innerHTML = ''; return; }
      const s = await window.echo.suggest(q.value); if (my !== renderToken) return;
      $('#sg').innerHTML = s.map((x) => `<button class="chip">${esc(x)}</button>`).join('');
      $('#sg').querySelectorAll('.chip').forEach((b) => b.onclick = () => { q.value = b.textContent; $('#sg').innerHTML = ''; run(q.value); });
    }, 250);
  });
  if (lastQuery) run(lastQuery); else q.focus();
}

let libTab = 'liked';
async function vLibrary() {
  const tabs = [['liked', 'Liked'], ['history', 'History'], ['playlists', 'Playlists']];
  let body = '';
  lists = {};
  if (libTab === 'liked') { lists.liked = store.likes; body = store.likes.length ? `<div class="list">${store.likes.map((s, i) => songRow(s, 'liked', i)).join('')}</div>` : '<p class="empty">Songs you like show up here. Tap the heart on any song.</p>'; }
  if (libTab === 'history') { lists.history = store.history; body = store.history.length ? `<div class="list">${store.history.map((s, i) => songRow(s, 'history', i)).join('')}</div>` : '<p class="empty">Nothing played yet.</p>'; }
  if (libTab === 'playlists') {
    body = `<div class="sbox glass" style="max-width:420px;margin-bottom:18px"><input id="np" placeholder="New playlist name"><button class="white" id="npb" style="margin:0">Create</button></div>` +
      (store.playlists.length ? store.playlists.map((p, pi) => { lists['pl' + pi] = p.songs; return `<h2 class="sec">${esc(p.name)} <small style="color:var(--mut);font-weight:400">· ${p.songs.length}</small> <button class="chip" data-del="${pi}">Delete</button></h2><div class="list">${p.songs.map((s, i) => songRow(s, 'pl' + pi, i)).join('') || '<p class="empty">Empty. Use “+ Add to playlist” in the player.</p>'}</div>`; }).join('') : '<p class="empty">No playlists yet.</p>');
  }
  view.innerHTML = `<div class="hero"><h1 style="font-size:38px">Your Library</h1></div><div class="tabs" style="margin-top:20px">${tabs.map(([k, n]) => `<button class="chip ${k === libTab ? 'on' : ''}" data-t="${k}">${n}</button>`).join('')}</div>${body}`;
  view.querySelectorAll('[data-t]').forEach((b) => b.onclick = () => { libTab = b.dataset.t; vLibrary(); });
  const npb = $('#npb'); if (npb) npb.onclick = () => { const n = $('#np').value.trim(); if (!n) return; store.playlists.push({ name: n, songs: [] }); save('playlists'); vLibrary(); };
  view.querySelectorAll('[data-del]').forEach((b) => b.onclick = () => { store.playlists.splice(+b.dataset.del, 1); save('playlists'); vLibrary(); });
  wire(view); paintPlay();
}

async function vProfile() {
  const name = store.profile.name || 'You';
  lists = { recent: store.history.slice(0, 8) };
  const mins = Math.round(store.history.reduce((a, s) => a + (s.duration || 0), 0) / 60);
  view.innerHTML = `<div class="pro"><div class="ava">${esc(name[0].toUpperCase())}</div><div><h1 id="pn">${esc(name)}</h1><button class="white" id="ed" style="margin-top:12px">Edit name</button></div></div>
    <div class="stats"><div class="stat glass"><b>${store.likes.length}</b><span>Liked songs</span></div><div class="stat glass"><b>${store.history.length}</b><span>Tracks played</span></div><div class="stat glass"><b>${mins}</b><span>Minutes listened</span></div></div>
    <h2 class="sec" style="margin-top:0">Recently played</h2>${lists.recent.length ? `<div class="list">${lists.recent.map((s, i) => songRow(s, 'recent', i)).join('')}</div>` : '<p class="empty">Play something to see it here.</p>'}`;
  $('#ed').onclick = () => {
    const h = $('#pn'); const inp = document.createElement('input'); inp.value = name; inp.style.cssText = 'font:inherit;font-size:34px;font-weight:700;background:var(--glass);border:1px solid var(--edge);border-radius:16px;color:#fff;padding:2px 12px;outline:0;user-select:text';
    h.replaceWith(inp); inp.focus(); inp.select();
    const done = () => { store.profile.name = inp.value.trim() || name; save('profile'); vProfile(); };
    inp.onblur = done; inp.onkeydown = (e) => { if (e.key === 'Enter') inp.blur(); };
  };
  wire(view); paintPlay();
}

async function vDetail(my) {
  const kind = route.name; view.innerHTML = `<button class="chip back" data-back>← Back</button>${skeleton(4)}`; wire(view);
  try {
    const d = await window.echo[kind](route.arg); if (my !== renderToken) return;
    lists = { tracks: d.tracks || [], albums: d.albums || [] };
    view.innerHTML = `<button class="chip back" data-back>← Back</button>
      <div class="dhead ${kind === 'artist' ? 'artist' : ''}"><img src="${esc(d.cover)}" alt=""><div><h1>${esc(d.title)}</h1><p>${esc(d.subtitle || '')}</p>
      ${lists.tracks.length ? '<button class="white" id="pa">' + ICON.play + 'Play all</button>' : ''}</div></div>
      ${lists.tracks.length ? `<h2 class="sec">${kind === 'artist' ? 'Popular' : 'Tracks'}</h2><div class="list">${lists.tracks.map((s, i) => songRow(s, 'tracks', i)).join('')}</div>` : ''}
      ${lists.albums.length ? `<h2 class="sec">Albums</h2><div class="row">${lists.albums.map((c, i) => cardHtml(c, `albums:${i}`)).join('')}</div>` : ''}`;
    const pa = $('#pa'); if (pa) pa.onclick = () => playQueue(lists.tracks, 0);
    wire(view); paintPlay();
  } catch (e) { view.innerHTML = `<button class="chip back" data-back>← Back</button>${errBox(e)}`; wire(view); }
}

// ---------------- boot ----------------
(async function boot() {
  try { store = { ...store, ...(await window.echo.getStore()) }; } catch { /* first run */ }
  audio.volume = store.volume ?? 1; $('#pVol').value = audio.volume;
  paintPlay(); render();
})();

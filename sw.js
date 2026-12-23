// Starcrest offline cache.
// IMPORTANT: change VERSION every time any app file changes. That is what tells
// installed apps an update exists and shows them the update screen.
const VERSION = 'starcrest-18';
const FILES = ['./', 'index.html', 'manifest.webmanifest', 'fonts/fonts.css',
  'fonts/Audiowide-latin-1.woff2', 'fonts/Audiowide-latin-ext-0.woff2',
  'fonts/Nunito-latin-3.woff2', 'fonts/Nunito-latin-ext-2.woff2',
  'fonts/RussoOne-latin-5.woff2', 'fonts/RussoOne-latin-ext-4.woff2',
  'icons/icon-192.png', 'icons/icon-512.png', 'icons/maskable-512.png', 'icons/apple-touch-icon.png'];

async function tell(msg) {
  const cs = await self.clients.matchAll({includeUncontrolled: true, type: 'window'});
  cs.forEach(c => c.postMessage(Object.assign({version: VERSION}, msg)));
}

// Download every file into a fresh cache, reporting progress as we go.
self.addEventListener('install', e => {
  e.waitUntil((async () => {
    const cache = await caches.open(VERSION);
    let done = 0;
    await tell({type: 'sc-progress', done, total: FILES.length});
    for (const f of FILES) {
      const r = await fetch(f, {cache: 'reload'});
      if (!r.ok) throw new Error('Could not download ' + f);
      await cache.put(f, r);
      done++;
      await tell({type: 'sc-progress', done, total: FILES.length});
    }
    await self.skipWaiting();
  })());
});

self.addEventListener('activate', e => {
  e.waitUntil((async () => {
    const ks = await caches.keys();
    await Promise.all(ks.filter(k => k !== VERSION).map(k => caches.delete(k)));
    await self.clients.claim();
    await tell({type: 'sc-ready'});
  })());
});

// Serve the installed version from the cache, so a launch never mixes old and new files.
self.addEventListener('fetch', e => {
  if (e.request.method !== 'GET' || new URL(e.request.url).origin !== location.origin) return;
  e.respondWith(caches.open(VERSION).then(async c => {
    const hit = await c.match(e.request, {ignoreSearch: true}) || (e.request.mode === 'navigate' && await c.match('./'));
    if (hit) return hit;
    try { return await fetch(e.request); }
    catch (err) { return (await c.match('index.html')) || Response.error(); }
  }));
});

// Offline cache for Starcrest. Bump VERSION whenever any file changes.
const VERSION = 'starcrest-v1';
const FILES = ['./', 'index.html', 'manifest.webmanifest', 'fonts/fonts.css',
  'fonts/Audiowide-latin-1.woff2', 'fonts/Audiowide-latin-ext-0.woff2',
  'fonts/Nunito-latin-3.woff2', 'fonts/Nunito-latin-ext-2.woff2',
  'fonts/RussoOne-latin-5.woff2', 'fonts/RussoOne-latin-ext-4.woff2',
  'icons/icon-192.png', 'icons/icon-512.png', 'icons/maskable-512.png', 'icons/apple-touch-icon.png'];
self.addEventListener('install', e => {
  e.waitUntil(caches.open(VERSION).then(c => c.addAll(FILES)).then(() => self.skipWaiting()));
});
self.addEventListener('activate', e => {
  e.waitUntil(caches.keys().then(ks => Promise.all(ks.filter(k => k !== VERSION).map(k => caches.delete(k)))).then(() => self.clients.claim()));
});
// Network first so updates arrive when online; fall back to the cache offline.
self.addEventListener('fetch', e => {
  if (e.request.method !== 'GET' || new URL(e.request.url).origin !== location.origin) return;
  e.respondWith(fetch(e.request).then(r => {
    if (r.ok) { const copy = r.clone(); caches.open(VERSION).then(c => c.put(e.request, copy)); }
    return r;
  }).catch(() => caches.match(e.request, {ignoreSearch: true}).then(m => m || caches.match('index.html'))));
});

// Hra jde hrát i bez internetu. S internetem se vždy bere nejnovější verze, jinak uložená kopie.
const C = 'az-na-dno2', F = ['./', 'data.js', 'core.js', 'icons.js', 'kit.js', 'net.js', 'draw.js', 'ui.js', 'icon.png', 'cp500.woff2', 'cp500-ext.woff2', 'cp600.woff2', 'cp600-ext.woff2', 'manifest.webmanifest'];
self.addEventListener('install', e => { self.skipWaiting(); e.waitUntil(caches.open(C).then(c => c.addAll(F))) });
self.addEventListener('activate', e => e.waitUntil(caches.delete('az-na-dno').then(() => self.clients.claim())));
self.addEventListener('fetch', e => {
  if (e.request.method !== 'GET' || !e.request.url.startsWith(self.registration.scope)) return;
  e.respondWith((async () => {
    const c = await caches.open(C), old = () => c.match(e.request, { ignoreSearch: true });
    try {
      const r = await fetch(e.request, { cache: 'no-cache', signal: AbortSignal.timeout(5000) });
      if (r.ok) c.put(e.request, r.clone()); return r;
    } catch (_) { return (await old()) || Response.error() }
  })());
});

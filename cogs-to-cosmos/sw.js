// Hra jde hrát i bez internetu. S internetem se vždy bere nejnovější verze, jinak uložená kopie.
const C = 'ctc-idle', F = ['./', 'atlas.js', 'atlas.png', 'data.js', 'core.js', 'planet.js', 'kit.js', 'scene.js', 'draw.js', 'net.js', 'cloud.js', 'ship.js', 'ui.js', 'mini.js', 'pui.js', 'icon.png', 'jersey.woff2', 'jersey-ext.woff2', 'manifest.webmanifest'];
self.addEventListener('install', e => { self.skipWaiting(); e.waitUntil(caches.open(C).then(c => c.addAll(F))) });
self.addEventListener('activate', e => e.waitUntil(self.clients.claim()));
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

const VERSION = '5.4';
const CACHE_NAME = `canvaspro-${VERSION}-jpeg`;

const ASSETS = [
  './',
  './index.html',
  './site.webmanifest',
  './manifest.json',
  './sw.js',
  './header/header.png',
  './header/header-1.png',
  './header/header.jpg',
  './header/header.jpeg',
  './header/header.JPG',
  './header/header.JPEG',
  './header/header-1.jpg',
  './header/header-1.jpeg',
  './header/header-1.JPG',
  './header/header-1.JPEG',
  './icons/favicon-16x16.png',
  './icons/favicon-32x32.png',
  './icons/apple-touch-icon.png',
  './icons/android-chrome-192x192.png',
  './icons/android-chrome-512x512.png',
  './icons/icon-72.png',
  './icons/icon-96.png',
  './icons/icon-128.png',
  './icons/icon-152.png',
  './icons/icon-384.png',
  './icons/icon-512.png'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME)
      .then((cache) => {
        console.log('[SW] Caching assets');
        return Promise.all(
          ASSETS.map((asset) => cache.add(asset).catch((error) => {
            console.warn('[SW] Asset tidak tersedia:', asset, error);
          }))
        );
      })
      .then(() => {
        console.log('[SW] Install complete, skip waiting');
        return self.skipWaiting();
      })
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) => {
      return Promise.all(
        keys.filter(key => key !== CACHE_NAME)
            .map(key => caches.delete(key))
      );
    }).then(() => {
      console.log('[SW] Activate complete, claim clients');
      return self.clients.claim();
    })
  );
});

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET') return;

  const url = new URL(event.request.url);
  if (url.origin !== self.location.origin) return;
  
  // Navigation network-first: selalu bisa dibuka dari cache saat offline.
  if (event.request.mode === 'navigate') {
    event.respondWith(
      fetch(event.request)
        .then((response) => {
          const clone = response.clone();
          caches.open(CACHE_NAME).then(cache => {
            cache.put(event.request, clone);
          });
          return response;
        })
        .catch(() => {
          return caches.match('./index.html')
            .then((cached) => cached || caches.match(event.request));
        })
    );
    return;
  }

  // Network-first untuk manifest agar PWA selalu mengenali versi terbaru.
  if (url.pathname.endsWith('/site.webmanifest') || url.pathname.endsWith('/manifest.json')) {
    event.respondWith(
      fetch(event.request)
        .then((response) => {
          const clone = response.clone();
          caches.open(CACHE_NAME).then(cache => cache.put(event.request, clone));
          return response;
        })
        .catch(() => caches.match(event.request))
    );
    return;
  }

  // Static assets: cache-first agar tersedia sepenuhnya saat offline.
  event.respondWith(
    caches.match(event.request)
      .then((cached) => {
        if (cached) return cached;
        return fetch(event.request).then((response) => {
          const clone = response.clone();
          caches.open(CACHE_NAME).then(cache => {
            cache.put(event.request, clone);
          });
          return response;
        });
      })
      .catch(() => {
        // Fallback
      })
  );
});

self.addEventListener('message', (event) => {
  if (event.data && event.data.type === 'SKIP_WAITING') {
    self.skipWaiting();
  }
});

console.log(`[SW] CanvasPRO ${VERSION} loaded`);
console.log('[SW] Developer: Koramil Sukasada');
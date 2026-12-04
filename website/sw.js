"use strict";
const CACHE_NAME = "korax-web-v2";
const API_ORIGIN = "https://hwrsjmdcivdluztnhpxo.supabase.co";
const API_PREFIX = "/functions/v1/korax-api/api/";
const APP_SHELL = ["/", "/index.html", "/site.webmanifest", "/icon.svg"];
const MAX_STALE_MS = 7 * 24 * 60 * 60 * 1000;

self.addEventListener("install", (event) => {
  event.waitUntil(caches.open(CACHE_NAME).then((cache) => cache.addAll(APP_SHELL)));
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches.keys().then((keys) => Promise.all(
      keys.filter((key) => key.startsWith("korax-web-") && key !== CACHE_NAME)
        .map((key) => caches.delete(key))
    ))
  );
  self.clients.claim();
});

async function storeApiResponse(url, response) {
  const headers = new Headers(response.headers);
  headers.delete("vary");
  headers.set("x-korax-cached-at", String(Date.now()));
  const copy = new Response(response.clone().body, {
    status: response.status,
    statusText: response.statusText,
    headers,
  });
  const cache = await caches.open(CACHE_NAME);
  await cache.put(new Request(url), copy);
}

async function cachedApiResponse(url) {
  const cache = await caches.open(CACHE_NAME);
  const cached = await cache.match(new Request(url));
  if (!cached) return null;
  const cachedAt = Number(cached.headers.get("x-korax-cached-at") || 0);
  if (!cachedAt || Date.now() - cachedAt > MAX_STALE_MS) return null;
  return cached;
}

self.addEventListener("fetch", (event) => {
  const request = event.request;
  if (request.method !== "GET") return;
  const url = new URL(request.url);
  const sameOrigin = url.origin === self.location.origin;
  const koraxApi = url.origin === API_ORIGIN && url.pathname.startsWith(API_PREFIX);

  if (!sameOrigin && !koraxApi) return;

  if (koraxApi) {
    event.respondWith((async () => {
      try {
        const response = await fetch(request);
        if (response.ok) {
          storeApiResponse(url.href, response).catch(() => {});
        }
        return response;
      } catch {
        const cached = await cachedApiResponse(url.href);
        return cached || new Response(JSON.stringify({
          error: "لا يوجد اتصال بالإنترنت ولم تتوفر نسخة حديثة محفوظة من هذه البيانات",
          offline: true
        }), { status: 503, headers: { "content-type": "application/json; charset=utf-8" } });
      }
    })());
    return;
  }

  if (url.pathname.startsWith("/api/")) {
    event.respondWith((async () => {
      try {
        const response = await fetch(request);
        if (response.ok) {
          const cache = await caches.open(CACHE_NAME);
          cache.put(request, response.clone()).catch(() => {});
        }
        return response;
      } catch {
        const cached = await caches.match(request);
        return cached || new Response(JSON.stringify({
          error: "لا يوجد اتصال بالإنترنت ولم تتوفر نسخة محفوظة من هذه البيانات",
          offline: true
        }), { status: 503, headers: { "content-type": "application/json; charset=utf-8" } });
      }
    })());
    return;
  }

  if (request.mode === "navigate") {
    event.respondWith(fetch(request).then((response) => {
      if (response.ok) caches.open(CACHE_NAME).then((cache) => cache.put("/", response.clone()));
      return response;
    }).catch(async () => (await caches.match("/")) || (await caches.match("/index.html"))));
    return;
  }

  event.respondWith(
    caches.match(request).then((cached) => cached || fetch(request).then((response) => {
      if (response.ok) caches.open(CACHE_NAME).then((cache) => cache.put(request, response.clone()));
      return response;
    }))
  );
});

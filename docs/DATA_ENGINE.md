# KORAX DATA ENGINE

## Purpose

KORAX DATA ENGINE is the shared data reliability layer for the Android app and the Cloudflare Worker. It centralizes screen requests, protects the app from temporary upstream outages, and keeps a small private memory of what the user searches for and opens.

## Android layer

- One shared request adapter is used by the discovery activity and the visual app shell.
- GET requests use HTTPS, bounded connection/read timeouts and up to three attempts for transient network failures, HTTP 408/425/429 and 5xx responses.
- Responses are cached locally with route-aware freshness windows.
- If a refresh fails, the last successful response may be served within a route-specific maximum age. Response metadata identifies network, fresh device cache or stale cache.
- The on-device memory stores recent search terms and recently opened entities. It is private to this installation and is not uploaded or synchronized between devices.

## Cloudflare Worker layer

- SportScore requests use a 12-second timeout and up to three attempts with bounded backoff.
- Fresh edge cache is checked before the upstream provider is called.
- A separate last-known-good cache preserves successful payloads for up to seven days.
- An edge circuit breaker temporarily suppresses repeated upstream requests after consecutive failures; when possible, stale cache is returned.
- News aggregation runs multiple Arabic and English publisher RSS feeds independently. One feed failing does not cancel successful feeds. Empty/failed refreshes do not overwrite a previous non-empty news snapshot.
- Global football search merges provider results with the local competition index, so known indexed competitions remain discoverable during provider outages.
- `GET /api/engine/status` reports engine capabilities, observed provider circuit state and available cached RSS health without claiming unverified provider health.

## Source boundary

This release still uses SportScore as the configured football-data provider. The engine adds retry, cache, circuit-breaker, normalization and fallback behavior; it does not magically create another licensed live-score provider. Additional football data providers require verified endpoints, terms, update frequency and image rights before activation. News remains multi-publisher RSS.

## Data correctness and rights

- Stale data is labelled and is not guaranteed to be current.
- Missing values remain missing; the engine must not invent scores, players, images, standings or transfers.
- Publisher RSS images are used only when supplied by the feed; this is not proof of commercial redistribution rights.
- Provider rate limits, attribution rules and licensing constraints still apply.
- The mobile memory is local-only. Cross-device sync requires an authenticated backend and explicit privacy/security rules.

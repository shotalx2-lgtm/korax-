# KORAX backend API contract

The Android client talks only to the KORAX HTTPS backend. The Worker keeps upstream requests and provider integration away from the APK.

## Verification status

This document describes the intended response contract of the Worker, not a statement that every route is currently deployed or live-verified. Unit tests use mocked provider payloads. The routes using SportScore `/api/v1/search/` and `/api/v1/fixtures/` require special live verification and provider confirmation because they are not listed in the official developer page's main endpoint table. See [Provider integration](PROVIDER_INTEGRATION.md).

## News

- `GET /api/news?per_page=40`
- Optional filters: `language=ar|en`, `category=transfers|premier-league|la-liga|serie-a|bundesliga|ligue-1|saudi|egypt|football`

Returns a mixed Arabic/English football-news feed with `id`, `title`, `summary`, `url`, `source`, `publishedAt`, `language`, `category`, and optional `imageUrl`. It aggregates publisher RSS feeds and caches at the edge for five minutes. Feed markup/entities are sanitized into plain text, image URLs are read from supported RSS media tags, and category classification avoids broad ambiguous keywords. Images may legitimately be absent when a publisher feed provides none. The original Youm7 sports RSS endpoint is retained; if it fails or returns no parseable items because of redirect loops, KORAX retries through the publisher-indexed alikhbariya.net Youm7 source feed and labels it as an aggregator mirror. Images are only included when supplied by the publisher feed; image availability and reuse rights are not guaranteed.

## Football data

SportScore public REST endpoints are used without an API key on the attribution tier. See https://sportscore.com/developers/api/ for current endpoint schemas and terms.

- `GET /api/matches?date=YYYY-MM-DD`
- `GET /api/matches?live=1` (SportScore current match-summary widget; only active statuses are returned)
- `GET /api/matches/{slug}`
- `GET /api/competitions`
- `GET /api/competitions/{slug}` (standings)
- `GET /api/competitions/{slug}/topscorers?stat=goals|assists`
- `GET /api/search?q=name` (unified player, club, national-team and competition search)
- `GET /api/teams?search=name`, `GET /api/teams/{slug}`
- `GET /api/players?search=name`, `GET /api/players/{slug}`

The Android matches screen displays the required clickable “Powered by SportScore” attribution. The documented anonymous tier is approximately 10,000 requests per 24 hours per IP, subject to provider fair-use terms; KORAX caches upstream responses to reduce usage.

## Fantasy limitations

- `GET /api/fantasy/players` collects the players returned by the league top-scorer and assist leaderboards for the English, Spanish, French, Italian, German and Saudi leagues.
- SportScore does not document a full squad catalogue endpoint. This is therefore not a complete player market; some players or leagues may be missing.
- The current returned points are a limited season aggregate derived from leaderboard statistics, not matchweek points.
- No confirmed transfers endpoint is documented by SportScore. `GET /api/transfers` returns an empty data list with `meta.available=false`, rather than fabricated transfers.

A complete 15-player market, locked gameweeks, live match-event scoring, automatic substitutions and official rankings require a provider/source with full squad and event-stat coverage plus a backend round engine. Do not advertise these as live features until implemented and verified.

## Response integrity

The app does not fabricate match scores, player positions, images, or transfer details. Missing fields remain empty or unavailable. All article items retain the publisher name and original link. Do not republish full protected articles or assume that a feed image is licensed for redistribution.

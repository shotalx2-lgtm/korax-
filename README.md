# KORAX — Arabic-first Football App

KORAX is a native Android application built with Kotlin and Jetpack Compose. This repository is an active integration and release-candidate project. It must not be described as production-ready until every release gate in [docs/RELEASE_READINESS.md](docs/RELEASE_READINESS.md) has been completed and verified.

## Current architecture

- **Android:** Kotlin, Jetpack Compose, Android SDK 35, minimum Android 8.0 (API 26).
- **Football data:** a Cloudflare Worker adapter that requests the public SportScore football endpoints and normalizes responses for the app. The current adapter does not put provider credentials in the APK.
- **News:** the Worker aggregates publisher RSS feeds in Arabic and English, extracts only feed-supplied summaries/images, preserves source attribution and article links, removes duplicate article URLs, and caches the aggregate at the edge.
- **App/backend connection:** the Android build reads `KOORA_API_BASE_URL` at build time. The release build must receive the deployed Worker HTTPS origin; an empty value is not a valid production configuration.

## Current app behavior

The app contains news, match lists, an explicitly unavailable-transfers state, Firebase email/Google authentication, a local-first fantasy experience with optional per-user Firestore squad persistence after sign-in, local comments, and a separate football discovery activity for player/team/national-team/competition search and entity details. The separate discovery activity is currently opened from the More area; the news toolbar search filters news rather than acting as the global entity search.

Not all app state is cloud-backed. Comments remain local to the device; fantasy cloud persistence is limited to the signed-in user's squad document and must be verified against the deployed Firestore rules. User profiles, favorites, shared leagues, rankings, chat and other multi-user features are not established as production cloud services merely because Firebase Auth and Firestore SDKs are included.

## Backend routes

- `GET /health`
- `GET /api/news?per_page=40` with optional `language=ar|en` and category filters
- `GET /api/matches?date=YYYY-MM-DD`
- `GET /api/matches?live=1`
- `GET /api/matches/{slug}`
- `GET /api/competitions`
- `GET /api/competitions/{slug}` for standings
- `GET /api/competitions/{slug}/topscorers?stat=goals|assists`
- `GET /api/search?q=name`
- `GET /api/teams?search=name` and `GET /api/teams/{slug}`
- `GET /api/players?search=name` and `GET /api/players/{slug}`
- `GET /api/fantasy/players` — leaderboard-derived catalogue only
- `GET /api/transfers` — explicitly unavailable with the current provider

See [docs/API_CONTRACT.md](docs/API_CONTRACT.md) for response shapes and important provider limits.

## Known limitations — not production features yet

1. The Cloudflare Worker deployment and live production smoke tests still need to pass. Worker unit tests use controlled fixture payloads; they do not prove that SportScore's current live schemas, league slugs, quotas, or images match every assumption.
2. The competition index includes configured slugs that still need live verification. Do not treat standings, scorer, assist, player, team, and match-detail coverage as verified until the production smoke tests and manual checks pass.
3. SportScore does not document a complete squad-catalogue endpoint or confirmed transfer feed. The fantasy market is assembled from available top-scorer/assist leaderboards and is incomplete; its displayed season points are not official gameweek points. Transfers are not supplied.
4. Fantasy squads, comments and other current local state are not a multi-user cloud platform. A server-side fantasy engine, authentication rules, Firestore persistence, leagues, friend features, rankings, round deadlines, event scoring, automatic substitutions and moderation are still release work.
5. The notifications area is not a completed push-notification service. Firebase Cloud Messaging, device-token registration, notification preferences and a tested sending backend are still required.
6. Firebase configuration, Google OAuth and production security rules must be verified for the real Android package.
7. Provider image availability and RSS publisher feed availability vary. An image appearing in an RSS feed is not proof of a commercial redistribution licence. Review SportScore attribution/licensing and each publisher's terms before public launch.
8. This repository has not passed physical-device QA, accessibility, privacy/security review, penetration testing, backup/restore drills or production load testing.

## Release gates

A production release requires all of the following:
- deploy the Worker and successfully verify live news, fixtures, live matches, unified search, entity details, standings, top scorers and assists;
- configure the Worker URL, Firebase project, Google sign-in and the production Android upload key as GitHub Actions secrets;
- complete server-side persistence and security for every feature advertised as account/cloud functionality;
- complete notification delivery, fantasy scoring and transfer-feed decisions, or clearly remove unavailable features from the release;
- validate content rights, privacy policy, terms, deletion/contact processes and Play Data Safety declarations;
- pass automated tests, real-device regression tests, security checks and load tests with agreed SLOs and capacity targets.

A passing CI build is only a build result. It is not proof of zero defects, commercial rights, live provider coverage, production signing, or capacity for millions of users.

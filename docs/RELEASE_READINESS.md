# KORAX production readiness

**Status: NOT READY FOR PUBLIC RELEASE. Do not distribute a new APK yet.**

This checklist distinguishes implemented code from live verification. A checked item must be supported by a passing test or an inspected production result, not merely by source code existing in the repository.

## Backend and live provider verification

- [x] Implement a Cloudflare Worker adapter for SportScore endpoints without embedding provider credentials in the APK.
- [x] Implement publisher RSS aggregation for Arabic and English feeds, with feed-supplied image extraction, deduplication and source/article links.
- [x] Add unit tests for response normalization, RSS parsing, unified search, standings and scorer payload handling.
- [ ] Add the GitHub Actions secret `CLOUDFLARE_API_TOKEN` with only Account → Workers Scripts → Edit permission, scoped to the account hosting KORAX.
- [ ] Add the GitHub Actions secret `CLOUDFLARE_ACCOUNT_ID` for that exact account; the deploy workflow requires it so the token does not need permission to enumerate all Cloudflare accounts.
- [ ] Deploy the Worker to `https://korax-sports-proxy.shotalx2.workers.dev` and pass the production smoke-test workflow.
- [ ] Verify live `/health`, `/api/news`, `/api/matches?date=`, `/api/matches?live=1`, `/api/search`, player/team details, competition standings, goals and assists.
- [ ] Verify the actual response schemas, competition slugs, image URLs, feed freshness, partial-feed failure behavior and provider rate limits against real responses.
- [ ] Verify the provider's current attribution, commercial-use and caching terms before public launch.

**Important:** automated Worker tests currently use mocked provider responses. They are useful regression tests but do not confirm that the external provider is responding or returning the tested shape today.

## Android and account services

- [x] Native Android Kotlin/Compose application and separate discovery/search activity exist.
- [x] Firebase Auth integration code and Google sign-in flow exist in the Android source.
- [ ] Add a valid Firebase configuration for project `kora-x-c5e62` and package `com.koora.app` to GitHub Actions.
- [ ] Verify Google OAuth client IDs, enabled sign-in providers, SHA fingerprints, Firestore rules and account lifecycle on real devices.
- [ ] Set `KOORA_API_BASE_URL` to the verified Worker HTTPS origin in GitHub Actions.
- [ ] Set repository variable `KORAX_RELEASE_APPROVED=true` only after every applicable gate in this document has been completed and reviewed; the Android workflow blocks signed release artifacts unless this explicit approval exists.
- [ ] Integrate entity search into the primary navigation/search experience rather than leaving it only under More.
- [ ] Publish the supplied Firestore rules to the correct Firebase project and test that a signed-in user can access only their own `fantasyTeams/{uid}` document; verify conflict handling and restore behavior on a second device.
- [ ] Implement cloud persistence, access control and synchronization for user profiles, favorites, preferences and comments before describing those features as account-backed. Current news comments are stored locally; Fantasy has local-first state with an optional per-user Firestore squad document after sign-in.
- [ ] Implement Firebase Cloud Messaging delivery, device-token lifecycle, notification preferences, deep links and notification sound/channel behavior.
- [ ] Finish accessibility, Arabic/RTL, screen-size, process-death, offline/error/retry and lower-end-device QA.

## Fantasy, transfers and content integrity

- [x] Expose an explicitly limited player catalogue derived from available goals/assists leaderboards.
- [x] Return an explicit unavailable state for transfers instead of inventing transfer records.
- [ ] Obtain a complete and licensed player/position/team data source for the 15-player market.
- [ ] Implement the authoritative server-side game engine: gameweek deadlines/locking, transfers and limits, event-based scoring, captain multipliers, auto-substitutions, chips, league standings and audit history.
- [ ] Implement authenticated public/private leagues, invitations, friend relationships, head-to-head, ranking and chat features if they remain in product scope.
- [ ] Connect confirmed transfers from a provider that explicitly supports them, or remove the transfers feature from the public release.
- [ ] Review rights and attribution for every provider logo, player image, publisher feed and article thumbnail. Feed availability is not a redistribution licence.

## Security, operations and scale

- [ ] Configure production Android upload signing and Play App Signing. Keep all signing materials outside the repository.
- [ ] Add privacy policy, terms, data deletion/contact routes, consent handling and accurate Play Data Safety disclosures.
- [ ] Add structured server logging, error tracking, request IDs, alerting, uptime monitoring, rate limiting/abuse controls and operational dashboards.
- [ ] Define database/cache architecture, retention, backups, restoration tests, migrations and incident recovery for user-generated and fantasy data.
- [ ] Run dependency/security scans, secret scans, authorization tests and an independent security review.
- [ ] Plan for million-user scale with measured peak QPS, expected cache hit ratios, regional distribution, database throughput, provider quotas and fallback behavior. The current SportScore anonymous tier is approximately 10,000 requests per 24 hours per IP; obtain written higher-volume limits/SLA before a large public launch.
- [ ] Select an appropriate Cloudflare Workers plan and spending limit. The current Free plan is limited to 100,000 Worker requests/day; do not assume the free tier supports a million-user service.
- [ ] Run load tests for expected peak concurrent traffic and provider quotas. Establish numeric capacity targets and SLOs before making any scale claim.
- [ ] Run physical-device regression tests on supported Android versions and screen sizes, including slow networks and intermittent connectivity.
- [ ] Complete a staged closed beta, resolve all critical/high defects, and verify crash-free sessions and server error rates before public rollout.

## Release rule

Do not label KORAX “100% complete”, “zero errors” or “ready for millions of users” until every applicable gate above has been completed and the evidence is reviewed. A successful GitHub Actions build or a debug APK alone does not establish production readiness.

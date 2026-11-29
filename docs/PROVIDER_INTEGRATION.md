# Provider integration

KORAX uses two independent data-source families behind a Cloudflare Worker. External provider requests are made by the Worker, not by the Android application.

## SportScore football data

- Official developer page: https://sportscore.com/developers/
- Public REST base: https://sportscore.com
- Officially documented widget endpoints include live/recent matches, match detail, team schedule, standings, top scorers/assists, player metadata, tournament brackets and live tracker.
- The anonymous attribution tier is described by SportScore as approximately 10,000 requests per 24 hours per IP. Responses are cached at the provider edge for 60 seconds; confirm current fair-use and any commercial/SLA terms with SportScore before a large launch.
- The free attribution tier requires a visible dofollow link mentioning SportScore to https://sportscore.com/. KORAX displays a clickable “Powered by SportScore” attribution on its football-data screen.

### Endpoints requiring explicit live contract verification

The current KORAX Worker also calls `/api/v1/search/` for unified player/team/competition discovery and `/api/v1/fixtures/` for date-specific fixtures. These paths are not listed in the main endpoint table on the official developer page at the time of this review. They appear in an external OpenAPI reference, but that is not a substitute for confirmation from the provider or passing real live response tests.

Do not mark unified search or date-specific fixtures as production-verified until:
1. the endpoints return successful live responses from the deployed Worker;
2. the expected entity/fixture fields and stable slugs are verified;
3. a provider-owned reference or written confirmation establishes that the paths are supported for ongoing use.

### Coverage limits

The official endpoint list does not describe a complete league squad catalogue or a confirmed player-transfer feed. KORAX's fantasy catalogue is therefore assembled only from top-scorer and assist leaderboards. It is incomplete and does not provide official matchweek scoring. The transfer route reports unavailable rather than inventing transfer records.

## Publisher RSS news

The Worker reads feeds from بطولات, اليوم السابع, هسبورت, الجزيرة, سكاي نيوز عربية, BBC Sport, Sky Sports and The Guardian. The Worker stores only cleaned feed headlines/summaries, source labels, original article links, timestamps and image URLs supplied by the feed.

RSS uptime, freshness and image availability depend on each publisher. A publicly accessible feed or image is not proof of permission to redistribute it commercially. Review publisher terms and image licensing before public monetization. Do not copy full article bodies.

## Operational requirements

- Keep provider secrets and deploy credentials out of the Android APK and public source.
- Edge caching reduces repeated requests, but does not increase SportScore's upstream allowance or prove capacity at million-user scale.
- Monitor individual feed/endpoint failures and return explicit partial/unavailable states instead of fabricating data.
- Do not claim every competition, profile, crest, lineup or statistic is available until verified against live responses and licensed for the intended use.

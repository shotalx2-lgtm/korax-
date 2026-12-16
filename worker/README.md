# KORAX Football News and Data Worker

Cloudflare Worker adapter for the KORAX Android app. It does not require third-party API keys for the selected public data sources.

## Providers

### Football data: SportScore

- Public REST API: https://sportscore.com/developers/api/
- No API key is required for the public attribution tier.
- Covers live/recent matches, date fixtures, match detail, team schedules, standings, top scorers/assists, and player search/profile data where available.
- Public free allowance is approximately 10,000 requests per 24 hours per source IP, subject to SportScore fair-use terms and change.
- Responses are cached at the edge to avoid one upstream request per app user.
- Required attribution is displayed in the Android matches screen as a clickable **Powered by SportScore** link to https://sportscore.com/.

Important coverage limits: SportScore does not document a full squad/player-catalogue endpoint or a confirmed transfers endpoint. KORAX therefore exposes a fantasy catalogue built from available league top-scorer/assist leaderboards only; this is not a complete player market and does not provide live gameweek scoring. The transfers endpoint returns an explicit unavailable state rather than inventing transfer records. Verify that the required competition slugs are supported by the live provider before enabling a league.

### News: publisher RSS feeds

The `GET /api/news` route aggregates public RSS feeds without a news API key:

- بطولات: feed عام، الدوري المصري، الدوري الإسباني، الدوري الإنجليزي، الأهلي، الزمالك، بيراميدز، ريال مدريد، برشلونة، ليفربول، مانشستر سيتي، مانشستر يونايتد، آرسنال، يوفنتوس وباريس سان جيرمان
- كووورة العربية (football RSS feed)
- هسبورت (mixed sports; football-only filtering is applied)
- اليوم السابع - الرياضة (mixed sports; football-only filtering is applied)
- الإخبارية - كرة القدم (dedicated football feed)
- BBC Sport: football، Premier League، Champions League وEuropean Football
- Sky Sports: football وPremier League

The Guardian feed is intentionally not active until KORAX has permission for use beyond personal/non-commercial RSS reading. Google News RSS is not used as a public-app source because its feed terms are not a blanket redistribution licence.

The response includes a cleaned title and short plain-text summary, original article URL, publisher, publication date, language, a conservative football category, and an HTTPS image URL when the feed supplies one. RSS markup and HTML entities are decoded before tags are removed. Duplicate URLs are removed. News is cached for five minutes. The public Youm7 RSS endpoint is used because the sports-section RSS endpoint may redirect repeatedly. Feed availability and images depend on the publisher; no article body or image is copied from the article page. Respect publisher terms and image rights before commercial redistribution.

## Routes

- `GET /health`
- `GET /api/news?per_page=40` (optional `language=ar|en`, `category=...`)
- `GET /api/matches?date=YYYY-MM-DD`
- `GET /api/matches?live=1` (uses SportScore's current match-summary widget and filters active match states)
- `GET /api/matches/{slug}`
- `GET /api/competitions`
- `GET /api/competitions/{slug}` (standings)
- `GET /api/teams?search=name`, `GET /api/teams/{slug}`
- `GET /api/players?search=name`, `GET /api/players/{slug}`
- `GET /api/fantasy/players` (leaderboard-only catalogue)
- `GET /api/transfers` (explicitly unavailable with current provider)

## Deploy

For a Git-connected Cloudflare Worker whose repository root is the checkout root, use this deploy command so Wrangler runs from the Worker package directory:

```bash
npx wrangler deploy --config worker/wrangler.toml
```

For a local deployment, run `npx wrangler deploy` from the `worker/` directory. The Cloudflare Worker name must match `name` in `worker/wrangler.toml`.
2. Copy the deployed `https://<worker-name>.<account-subdomain>.workers.dev` URL.
3. Set the Android build property `KOORA_API_BASE_URL` to that Worker HTTPS origin. This is the backend URL, not a sports/news API key.
4. No SportScore key or news API key is required for the documented public tiers.
5. Restrict `ALLOWED_ORIGINS` if you later expose the Worker to browser clients; the Android app itself is not restricted by browser CORS.

Never put provider credentials or signing keys in the Android APK. For higher-volume or commercial use, confirm SportScore licensing and fair-use requirements directly with its maintainers.

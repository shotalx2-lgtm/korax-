# Provider integration

KORAX uses two independent no-key source families behind its Cloudflare Worker.

## SportScore football data

- Official docs: https://sportscore.com/developers/api/
- Public REST base: https://sportscore.com
- No API key required for the public attribution tier.
- Available documented routes include fixtures, live/recent matches, match detail, team schedule, standings, top scorers/assists, player profiles and search.
- The provider documents approximately 10,000 requests per 24 hours per IP for anonymous public use; confirm current terms and fair-use limits before launch.
- Required visible “Powered by SportScore” backlink attribution is added to the Android matches screen.

The current provider documentation does not expose a complete league squad catalogue or a confirmed transfer feed. KORAX's fantasy endpoint therefore returns only players appearing in top-scorer/assist leaderboards; it must not be described as a full player market or live gameweek scoring. The transfer endpoint is explicitly marked unavailable.

## Publisher RSS news

The active KORAX news collector reads no-key publisher RSS feeds from بطولات (including selected league and club feeds), كووورة, هسبورت, اليوم السابع (mixed sports; football-only filtering is applied), الإخبارية - كرة القدم, BBC Sport football feeds, and Sky Sports football feeds. The Guardian feed was removed from the active list pending explicit permission for use beyond personal/non-commercial RSS reading. Google News RSS is not used because its feed terms are not a suitable blanket licence for a public app.

The collector stores short feed-provided headlines/summaries, original publisher links, source labels, timestamps, language, and a feed-provided image URL only when present. It never copies full article bodies. RSS availability is not itself a redistribution licence: before public distribution or monetization, verify each publisher's terms and image permissions. If a source's terms do not permit in-app syndication, disable it or obtain written permission.

## Operational notes

- The Android app contains no provider secret.
- Edge caching reduces repeated upstream requests.
- Keep a source-health check for each feed and each SportScore endpoint.
- Do not claim all competitions, player profiles, images, lineups or statistics are available until verified against live responses.

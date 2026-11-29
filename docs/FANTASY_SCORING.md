# KORAX Fantasy data and scoring — current implementation

## Current player catalogue

The Worker builds the Fantasy catalogue from two SportScore leaderboards for each of six configured competitions: goal scorers and assist leaders in the English Premier League, Spanish La Liga, French Ligue 1, Italian Serie A, German Bundesliga and Saudi Pro League.

**This is not a complete player market.** Players who do not appear in those leaderboards are generally absent, and a league can be unavailable if its provider slug or current response is not valid. The app must show the returned coverage state rather than claim every registered player is available.

Player position, club, image and available statistics depend on fields supplied by SportScore. Unknown positions are excluded instead of guessed.

## Current KORAX season-total formula

The Worker returns a custom season aggregate, versioned as `KORAX-SEASON-1`. It is calculated from aggregate provider statistics, not match-by-match events.

| Season statistic | KORAX points |
|---|---:|
| Appearance | +2 |
| Goal by goalkeeper or defender | +6 |
| Goal by midfielder | +5 |
| Goal by forward | +4 |
| Assist | +3 |
| Clean sheet by goalkeeper or defender | +4 |
| Clean sheet by midfielder | +1 |
| Every 3 goalkeeper saves | +1 |
| Penalty save | +5 |
| Penalty miss | -2 |
| Yellow card | -1 |
| Red card | -3 |
| Own goal | -2 |
| Every 2 goals conceded by goalkeeper or defender | -1 |

These are KORAX's current custom season-total points, not official Premier League/FPL points and not current-round scores. They must not be presented as real-time fantasy scores.

## Current team rules and price defaults

The Android rules currently define a 15-player squad, a 100.0m initial budget, a maximum of three players per club, and position quotas of 2 goalkeepers, 5 defenders, 5 midfielders and 3 forwards. Supported formations include 4-3-3, 4-4-2, 3-4-3, 3-5-2, 4-5-1, 5-3-2 and 5-4-1. The local rules include captain/vice-captain validation and a four-point penalty for each transfer beyond one free transfer.

Starting prices are KORAX defaults by position: goalkeeper 4.5m, defender 5.0m, midfielder 6.0m, forward 6.5m. These are not official provider market prices. The UI must not imply automated market valuation or automatic price changes.

## Persistence

Fantasy state is saved locally on the device. When Firebase is configured and the user signs in, the app additionally reads/writes that user's `fantasyTeams/{uid}` Firestore document. The catalogue itself is kept on-device; the cloud document stores the selected squad and related team state. A signed-out user should not be told their local squad is synchronized.

The repository's Firestore rules restrict each user to their own fantasy document. Those rules still need to be published to the correct Firebase project and verified with positive and negative authorization tests.

## Not implemented as a verified live service

- Full all-player market for every supported competition.
- Matchweek deadlines and server-side round locking.
- Match-event-based, authoritative gameweek points and corrections.
- Bench scoring, automatic substitutions and live captain/vice-captain fallback.
- Wildcard, Free Hit, Bench Boost, Triple Captain and Limitless chips.
- Secure server-side transfer validation, price history and audit ledger.
- Shared public/private leagues, friends, head-to-head, rankings and league chat.
- Confirmed transfer news data feed.

The app should not claim any of these as available until the source data, backend logic, security rules, UI, and real-user tests are complete.

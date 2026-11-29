# KORAX Smart Notifications

## Included in this integration
- Native Android notifications for goals, assists when supplied by the provider, VAR, cancelled goals, cards, penalties, kick-off, half-time, full-time, substitutions, injuries, and Arabic news.
- Separate notification channels and WAV sounds for supported event types.
- Per-event switches, sound toggle, permission request, test notifications, and a local notification history.
- Event fingerprints and match-state snapshots stored locally to reduce duplicate alerts.
- Foreground polling every 30 seconds and a WorkManager task with a 15-minute interval when network is available.
- Extended SportScore event normalization for assist names and HTTPS player/team image fields when those values exist in provider responses.

## Important limits
This is local polling, not Firebase Cloud Messaging or instant push delivery. Android may delay background work due to battery optimization and OS restrictions. Event detail depends on fields returned by SportScore. When detailed events are unavailable, KORAX can detect score/status changes but must not invent player names, assists, cards, or incidents.

The feature requires `KOORA_API_BASE_URL` to point to a deployed HTTPS Worker. Notification permission is required on Android 13+. Users can also change notification-channel sound settings in Android system settings.

## Deliberately not copied
- The WebView/PWA interface and Android wrapper from `KoraX-Android`.
- ESPN as the primary football-data provider or OpenLigaDB as a broad fallback.
- The old bootstrap workflow that restores an embedded archive and pushes files to `main`.
- Any removal of the existing KORAX Fantasy screen or other current app navigation.

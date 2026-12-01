package com.koora.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.Manifest
import org.json.JSONArray
import org.json.JSONObject

internal data class MatchScoreSnapshot(
    val id: String,
    val homeTeam: String,
    val awayTeam: String,
    val homeScore: Int,
    val awayScore: Int,
    val status: String
)

internal data class MatchScoreAlert(
    val matchId: String,
    val homeTeam: String,
    val awayTeam: String,
    val homeScore: Int,
    val awayScore: Int,
    val scoringTeams: List<String>,
    val createdAt: Long = System.currentTimeMillis()
) {
    val title: String
        get() = if (scoringTeams.size == 1) "هدف جديد • " + scoringTeams.first() else "أهداف جديدة"

    val message: String
        get() = scoringTeams.joinToString(" و ") + " • " + homeTeam + " " + homeScore +
            " - " + awayScore + " " + awayTeam
}

internal object MatchAlertDetector {
    fun detect(
        previous: Map<String, MatchScoreSnapshot>,
        current: List<MatchScoreSnapshot>
    ): List<MatchScoreAlert> = current.mapNotNull { latest ->
        if (latest.id.isBlank()) return@mapNotNull null
        val old = previous[latest.id] ?: return@mapNotNull null
        if (!old.status.isLiveMatchStatus() || !latest.status.isLiveMatchStatus()) return@mapNotNull null

        val scoringTeams = buildList {
            if (latest.homeScore > old.homeScore) add(latest.homeTeam)
            if (latest.awayScore > old.awayScore) add(latest.awayTeam)
        }.filter { it.isNotBlank() }.distinct()

        if (scoringTeams.isEmpty()) null else MatchScoreAlert(
            matchId = latest.id,
            homeTeam = latest.homeTeam,
            awayTeam = latest.awayTeam,
            homeScore = latest.homeScore,
            awayScore = latest.awayScore,
            scoringTeams = scoringTeams
        )
    }

    private fun String.isLiveMatchStatus(): Boolean {
        val value = lowercase().replace('_', ' ').replace('-', ' ')
        return value == "ht" || value == "1h" || value == "2h" ||
            listOf(
                "live", "inplay", "in play", "in progress", "1st half", "2nd half",
                "half", "extra time", "penalt", "مباشر", "استراحة", "الشوط",
                "وقت إضافي", "ترجيح"
            ).any(value::contains)
    }
}

internal class MatchAlertManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("korax_match_alerts_v1", Context.MODE_PRIVATE)

    fun goalAlertsEnabled(): Boolean = prefs.getBoolean("goal_alerts_enabled", true)
    fun soundEnabled(): Boolean = prefs.getBoolean("sound_enabled", true)
    fun vibrationEnabled(): Boolean = prefs.getBoolean("vibration_enabled", true)

    fun setGoalAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("goal_alerts_enabled", enabled).apply()
    }

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("sound_enabled", enabled).apply()
    }

    fun setVibrationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("vibration_enabled", enabled).apply()
    }

    fun requiresRuntimePermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    fun canPostNotifications(context: Context): Boolean {
        if (requiresRuntimePermission(context)) return false
        val service = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        return service?.areNotificationsEnabled() == true
    }

    /** First valid poll seeds state; later polls alert only on positive score deltas. */
    fun process(current: List<MatchScoreSnapshot>): List<MatchScoreAlert> {
        // Empty responses can be temporary; never erase the last known score baseline.
        if (current.isEmpty()) return emptyList()

        val previous = readSnapshots()
        val seeded = prefs.getBoolean("snapshot_seeded", false)
        val alerts = if (seeded && goalAlertsEnabled()) MatchAlertDetector.detect(previous, current) else emptyList()

        // Keep fixtures that disappear briefly from a live response.
        val merged = previous.toMutableMap()
        current.distinctBy { it.id }.forEach { snapshot ->
            if (snapshot.id.isNotBlank()) merged[snapshot.id] = snapshot
        }
        writeSnapshots(merged.values.toList())
        prefs.edit().putBoolean("snapshot_seeded", true).apply()
        return alerts
    }

    fun post(context: Context, alert: MatchScoreAlert): Boolean {
        if (!goalAlertsEnabled() || !canPostNotifications(context)) return false
        val sound = soundEnabled()
        val vibration = vibrationEnabled()
        val channelId = "korax_match_" + (if (sound) "sound" else "silent") +
            "_" + (if (vibration) "vibrate" else "still")
        val service = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false

        val channel = NotificationChannel(
            channelId,
            "تنبيهات أهداف المباريات",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "تنبيهات تغيّر نتيجة المباريات المباشرة"
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            setSound(
                if (sound) RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) else null,
                if (sound) attributes else null
            )
            enableVibration(vibration)
            if (vibration) vibrationPattern = longArrayOf(0, 160, 90, 160)
        }
        service.createNotificationChannel(channel)

        val notification = Notification.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(alert.title)
            .setContentText(alert.message)
            .setStyle(Notification.BigTextStyle().bigText(alert.message))
            .setCategory(Notification.CATEGORY_EVENT)
            .setWhen(alert.createdAt)
            .setShowWhen(true)
            .setAutoCancel(true)
            .build()
        service.notify((System.nanoTime() and 0x7fffffff).toInt(), notification)
        saveAlert(alert)
        return true
    }

    fun recentAlerts(limit: Int = 20): List<MatchScoreAlert> {
        val rows = JSONArray(prefs.getString("history", "[]") ?: "[]")
        return (0 until rows.length()).mapNotNull { index ->
            rows.optJSONObject(index)?.toAlert()
        }.take(limit.coerceIn(1, 30))
    }

    fun clearHistory() {
        prefs.edit().remove("history").apply()
    }

    private fun readSnapshots(): Map<String, MatchScoreSnapshot> {
        val rows = JSONArray(prefs.getString("snapshots", "[]") ?: "[]")
        return (0 until rows.length()).mapNotNull { index ->
            val row = rows.optJSONObject(index) ?: return@mapNotNull null
            val id = row.optString("id")
            val homeScore = row.optString("homeScore").toIntOrNull()
            val awayScore = row.optString("awayScore").toIntOrNull()
            if (id.isBlank() || homeScore == null || awayScore == null) return@mapNotNull null
            id to MatchScoreSnapshot(
                id = id,
                homeTeam = row.optString("homeTeam"),
                awayTeam = row.optString("awayTeam"),
                homeScore = homeScore,
                awayScore = awayScore,
                status = row.optString("status")
            )
        }.toMap()
    }

    private fun writeSnapshots(snapshots: List<MatchScoreSnapshot>) {
        val rows = JSONArray()
        snapshots.take(150).forEach { snapshot ->
            rows.put(
                JSONObject()
                    .put("id", snapshot.id)
                    .put("homeTeam", snapshot.homeTeam)
                    .put("awayTeam", snapshot.awayTeam)
                    .put("homeScore", snapshot.homeScore)
                    .put("awayScore", snapshot.awayScore)
                    .put("status", snapshot.status)
            )
        }
        prefs.edit().putString("snapshots", rows.toString()).apply()
    }

    private fun saveAlert(alert: MatchScoreAlert) {
        val rows = JSONArray()
        rows.put(alert.toJson())
        recentAlerts(29).forEach { rows.put(it.toJson()) }
        prefs.edit().putString("history", rows.toString()).apply()
    }

    private fun MatchScoreAlert.toJson(): JSONObject = JSONObject()
        .put("matchId", matchId)
        .put("homeTeam", homeTeam)
        .put("awayTeam", awayTeam)
        .put("homeScore", homeScore)
        .put("awayScore", awayScore)
        .put("scoringTeams", JSONArray(scoringTeams))
        .put("createdAt", createdAt)

    private fun JSONObject.toAlert(): MatchScoreAlert? {
        val matchId = optString("matchId")
        if (matchId.isBlank()) return null
        val teams = optJSONArray("scoringTeams") ?: JSONArray()
        val scorers = (0 until teams.length()).map { teams.optString(it) }.filter { it.isNotBlank() }
        if (scorers.isEmpty()) return null
        return MatchScoreAlert(
            matchId = matchId,
            homeTeam = optString("homeTeam"),
            awayTeam = optString("awayTeam"),
            homeScore = optInt("homeScore"),
            awayScore = optInt("awayScore"),
            scoringTeams = scorers,
            createdAt = optLong("createdAt")
        )
    }
}

package com.koora.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/**
 * Shared KORAX intelligence layer for every Android screen.
 * Local-first retry, cache, stale recovery and private on-device memory.
 */
internal object KoraxDataEngine {
    @Volatile private var appContext: Context? = null
    @Volatile var lastResponseMode: String = "not-started"
        private set
    @Volatile var lastSuccessfulFetchAt: Long = 0L
        private set

    private const val CACHE_FILE = "korax_engine_cache_v1"
    private const val MEMORY_FILE = "korax_engine_memory_v1"
    private const val MAX_ATTEMPTS = 3
    private val lock = Any()

    private data class CacheEntry(val body: String, val savedAt: Long, val ttlMs: Long)
    private class HttpStatusFailure(val status: Int, message: String) : IOException(message)

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    /** Call only from Dispatchers.IO or another background thread. */
    fun request(url: String): Any? {
        require(url.startsWith("https://", ignoreCase = true)) { "KORAX API must use HTTPS." }
        val context = appContext ?: throw IllegalStateException("KORAX Data Engine has not been initialized.")
        val now = System.currentTimeMillis()
        val prefs = context.getSharedPreferences(CACHE_FILE, Context.MODE_PRIVATE)
        val key = "response_" + sha256(url)
        val cached = readCache(prefs.getString(key, null))

        if (cached != null && now - cached.savedAt <= cached.ttlMs) {
            lastResponseMode = "device-cache"
            return decorate(parseBody(cached.body), "device-cache", cached.savedAt, null)
        }

        var lastError: Exception? = null
        for (attempt in 0 until MAX_ATTEMPTS) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 7_000
                    readTimeout = 11_000
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "KORAX-Android/1.0")
                }
                val status = connection.responseCode
                if (status !in 200..299) {
                    val failure = HttpStatusFailure(status, "KORAX API returned HTTP $status")
                    lastError = failure
                    if (isRetryable(failure) && attempt < MAX_ATTEMPTS - 1) {
                        pause(attempt)
                        continue
                    }
                    throw failure
                }

                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                require(body.isNotBlank()) { "KORAX API returned an empty response." }
                val parsed = parseBody(body)
                val savedAt = System.currentTimeMillis()
                val ttlMs = freshTtl(url)
                prefs.edit().putString(
                    key,
                    JSONObject().put("body", body).put("savedAt", savedAt).put("ttlMs", ttlMs).toString()
                ).apply()
                pruneCache(prefs)
                lastResponseMode = "network"
                lastSuccessfulFetchAt = savedAt
                return decorate(parsed, "network", savedAt, null)
            } catch (error: Exception) {
                lastError = error
                if (!isRetryable(error) || attempt >= MAX_ATTEMPTS - 1) break
                pause(attempt)
            } finally {
                connection?.disconnect()
            }
        }

        val age = if (cached != null) now - cached.savedAt else Long.MAX_VALUE
        if (cached != null && age <= maxStale(url)) {
            lastResponseMode = "stale-cache"
            return decorate(parseBody(cached.body), "stale-cache", cached.savedAt,
                lastError?.message ?: "Network unavailable")
        }
        throw IllegalStateException(lastError?.message ?: "تعذّر الوصول إلى خدمة بيانات KORAX.", lastError)
    }

    private fun parseBody(body: String): Any =
        if (body.trimStart().startsWith("[")) JSONArray(body) else JSONObject(body)

    private fun decorate(value: Any?, mode: String, savedAt: Long, error: String?): Any? {
        if (value !is JSONObject) return value
        val copy = JSONObject(value.toString())
        val metadata = JSONObject()
            .put("mode", mode)
            .put("stale", mode == "stale-cache")
            .put("cachedAt", savedAt)
            .put("ageMs", (System.currentTimeMillis() - savedAt).coerceAtLeast(0))
        if (!error.isNullOrBlank()) metadata.put("lastError", error.take(220))
        copy.put("_korax_engine", metadata)
        return copy
    }

    private fun isRetryable(error: Exception): Boolean {
        if (error is HttpStatusFailure) {
            return error.status == 408 || error.status == 425 || error.status == 429 || error.status >= 500
        }
        return error is IOException
    }

    private fun pause(attempt: Int) {
        try { Thread.sleep(250L * (attempt + 1)) }
        catch (_: InterruptedException) { Thread.currentThread().interrupt() }
    }

    private fun freshTtl(url: String): Long {
        val value = url.lowercase(Locale.ROOT)
        return when {
            value.contains("/api/matches") && value.contains("live=1") -> 15_000L
            value.contains("/api/matches") -> 90_000L
            value.contains("/api/news") -> 5 * 60_000L
            value.contains("/api/competitions") && value.contains("topscorers") -> 10 * 60_000L
            value.contains("/api/competitions/") -> 15 * 60_000L
            value.contains("/api/competitions") -> 12 * 60 * 60_000L
            value.contains("/api/fantasy/players") -> 30 * 60_000L
            value.contains("/api/search") || value.contains("?search=") -> 2 * 60_000L
            else -> 3 * 60_000L
        }
    }

    private fun maxStale(url: String): Long {
        val value = url.lowercase(Locale.ROOT)
        return when {
            value.contains("/api/matches") && value.contains("live=1") -> 2 * 60_000L
            value.contains("/api/matches") -> 3 * 24 * 60 * 60_000L
            value.contains("/api/news") -> 3 * 24 * 60 * 60_000L
            value.contains("/api/fantasy/players") -> 24 * 60 * 60_000L
            else -> 7 * 24 * 60 * 60_000L
        }
    }

    private fun readCache(raw: String?): CacheEntry? = runCatching {
        if (raw.isNullOrBlank()) return null
        val value = JSONObject(raw)
        val body = value.optString("body")
        val savedAt = value.optLong("savedAt", 0L)
        if (body.isBlank() || savedAt <= 0L) null
        else CacheEntry(body, savedAt, value.optLong("ttlMs", 0L))
    }.getOrNull()

    private fun pruneCache(prefs: android.content.SharedPreferences) {
        val entries = prefs.all.entries
            .filter { it.key.startsWith("response_") }
            .mapNotNull { entry ->
                readCache(entry.value as? String)?.let { Triple(entry.key, it.savedAt, it.body.length) }
            }
            .sortedByDescending { it.second }
        if (entries.size > 90) {
            val editor = prefs.edit()
            entries.drop(90).forEach { editor.remove(it.first) }
            editor.apply()
        }
    }

    private fun sha256(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun rememberSearch(query: String) {
        val clean = query.trim().replace(Regex("\\s+"), " ").take(80)
        if (clean.length < 2) return
        synchronized(lock) {
            val prefs = memoryPrefs()
            val rows = readRows(prefs.getString("searches", "[]"))
            val existing = rows.firstOrNull { it.optString("query").equals(clean, ignoreCase = true) }
            if (existing != null) {
                existing.put("count", existing.optInt("count", 0) + 1)
                existing.put("lastUsed", System.currentTimeMillis())
            } else rows.add(JSONObject().put("query", clean).put("count", 1).put("lastUsed", System.currentTimeMillis()))
            writeRows(prefs, "searches", rows.sortedByDescending { it.optLong("lastUsed") }.take(30))
        }
    }

    fun recentSearches(limit: Int = 8): List<String> = synchronized(lock) {
        readRows(memoryPrefs().getString("searches", "[]"))
            .sortedByDescending { it.optLong("lastUsed") }
            .take(limit.coerceIn(1, 30))
            .map { it.optString("query") }
            .filter { it.isNotBlank() }
    }

    fun rememberVisit(key: String, title: String, kind: String) {
        if (key.isBlank() || title.isBlank()) return
        synchronized(lock) {
            val prefs = memoryPrefs()
            val rows = readRows(prefs.getString("visits", "[]"))
            val existing = rows.firstOrNull { it.optString("key") == key }
            if (existing != null) {
                existing.put("title", title.take(100))
                existing.put("kind", kind.take(40))
                existing.put("lastUsed", System.currentTimeMillis())
                existing.put("count", existing.optInt("count", 0) + 1)
            } else rows.add(
                JSONObject().put("key", key).put("title", title.take(100))
                    .put("kind", kind.take(40)).put("count", 1).put("lastUsed", System.currentTimeMillis())
            )
            writeRows(prefs, "visits", rows.sortedByDescending { it.optLong("lastUsed") }.take(40))
        }
    }

    fun recentVisits(limit: Int = 10): List<JSONObject> = synchronized(lock) {
        readRows(memoryPrefs().getString("visits", "[]"))
            .sortedByDescending { it.optLong("lastUsed") }
            .take(limit.coerceIn(1, 40))
            .map { JSONObject(it.toString()) }
    }

    fun clearSearchHistory() {
        memoryPrefs().edit().remove("searches").apply()
    }

    fun memorySummary(): JSONObject = synchronized(lock) {
        val prefs = memoryPrefs()
        JSONObject()
            .put("recentSearches", readRows(prefs.getString("searches", "[]")).size)
            .put("recentEntities", readRows(prefs.getString("visits", "[]")).size)
            .put("cacheEntries", appContext?.getSharedPreferences(CACHE_FILE, Context.MODE_PRIVATE)
                ?.all?.keys?.count { it.startsWith("response_") } ?: 0)
            .put("scope", "on-device-only")
            .put("lastResponseMode", lastResponseMode)
            .put("lastSuccessfulFetchAt", lastSuccessfulFetchAt)
    }

    private fun memoryPrefs() = requireNotNull(appContext).getSharedPreferences(MEMORY_FILE, Context.MODE_PRIVATE)

    private fun readRows(raw: String?): MutableList<JSONObject> = runCatching {
        val array = JSONArray(raw ?: "[]")
        (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let { row -> JSONObject(row.toString()) } }
            .toMutableList()
    }.getOrDefault(mutableListOf())

    private fun writeRows(prefs: android.content.SharedPreferences, key: String, rows: List<JSONObject>) {
        val array = JSONArray()
        rows.forEach { array.put(it) }
        prefs.edit().putString(key, array.toString()).apply()
    }
}

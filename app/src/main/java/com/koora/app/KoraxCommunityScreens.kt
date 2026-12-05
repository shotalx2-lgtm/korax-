package com.koora.app

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

internal data class KoraxPublicComment(
    val id: String,
    val displayName: String,
    val text: String,
    val createdAt: String
)

internal object KoraxCommunityIdentity {
    private const val PREFS = "korax_community_identity_v1"

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun installationId(context: Context): String {
        val store = preferences(context)
        val existing = store.getString("installation_id", "").orEmpty()
        if (UUID_REGEX.matches(existing)) return existing
        val generated = UUID.randomUUID().toString()
        store.edit().putString("installation_id", generated).apply()
        return generated
    }

    fun displayName(context: Context): String =
        preferences(context).getString("display_name", "مشجع")
            ?.trim()?.takeIf { it.isNotBlank() } ?: "مشجع"

    fun setDisplayName(context: Context, value: String) {
        val cleaned = value.replace(Regex("[\\u0000-\\u001f\\u007f]"), " ")
            .replace(Regex("\\s+"), " ").trim().take(24)
        preferences(context).edit()
            .putString("display_name", cleaned.ifBlank { "مشجع" }).apply()
    }

    private val UUID_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$")
}

internal object KoraxCommentsApi {
    private const val TIMEOUT_MS = 12_000

    private fun endpoint(): String {
        val api = BuildConfig.KOORA_API_BASE_URL.trim().trimEnd('/')
        return api.removeSuffix("/korax-api") + "/korax-comments"
    }

    suspend fun listNews(articleUrl: String): List<KoraxPublicComment> =
        withContext(Dispatchers.IO) {
            require(articleUrl.startsWith("https://")) { "رابط الخبر غير صالح." }
            val response = post(
                JSONObject()
                    .put("action", "list")
                    .put("article_url", articleUrl)
            )
            val rows = response.optJSONArray("comments") ?: JSONArray()
            (0 until rows.length()).mapNotNull { index ->
                val row = rows.optJSONObject(index) ?: return@mapNotNull null
                val text = row.optString("comment_text").trim()
                if (text.isBlank()) return@mapNotNull null
                KoraxPublicComment(
                    id = row.optString("id").ifBlank { "$index-$text" },
                    displayName = row.optString("display_name").ifBlank { "مشجع" },
                    text = text,
                    createdAt = row.optString("created_at")
                )
            }
        }

    suspend fun submitNews(
        context: Context,
        article: NewsItem,
        commentText: String,
        displayName: String
    ) = withContext(Dispatchers.IO) {
        val cleanText = commentText.replace(Regex("[\\u0000-\\u001f\\u007f]"), " ")
            .replace(Regex("\\s+"), " ").trim().take(1200)
        require(cleanText.length >= 2) { "اكتب تعليقًا من حرفين على الأقل." }
        KoraxCommunityIdentity.setDisplayName(context, displayName)
        post(
            JSONObject()
                .put("action", "submit")
                .put("article_url", article.url)
                .put("article_title", article.title.take(260))
                .put("installation_id", KoraxCommunityIdentity.installationId(context))
                .put("display_name", KoraxCommunityIdentity.displayName(context))
                .put("comment_text", cleanText)
        )
    }

    private fun post(body: JSONObject): JSONObject {
        val connection = (URL(endpoint()).openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.doOutput = true
            connection.useCaches = false
            connection.setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "application/json")
            connection.outputStream.use { output ->
                output.write(body.toString().toByteArray(Charsets.UTF_8))
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val result = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
            if (status !in 200..299) {
                throw IOException(messageFor(result.optString("error"), status))
            }
            return result
        } finally {
            connection.disconnect()
        }
    }

    private fun messageFor(code: String, status: Int): String = when (code) {
        "COMMENT_RATE_LIMITED" -> "وصلت إلى الحد المسموح للتعليقات حاليًا. جرّب لاحقًا."
        "COMMENT_COOLDOWN" -> "انتظر قليلًا قبل نشر تعليق جديد."
        "INVALID_COMMENT_LENGTH" -> "اكتب تعليقًا من حرفين على الأقل."
        "INVALID_ARTICLE_URL" -> "تعذر التحقق من رابط الخبر."
        "UNAUTHORIZED" -> "تعذر التحقق من خدمة التعليقات."
        "COMMENTS_SERVER_NOT_CONFIGURED" -> "خدمة التعليقات غير مكتملة الإعداد حاليًا."
        "COMMENT_SAVE_FAILED", "COMMENTS_READ_FAILED" -> "تعذر حفظ أو تحميل التعليقات الآن."
        else -> if (status == 429) "طلبات كثيرة جدًا. حاول بعد قليل."
            else "خدمة التعليقات غير متاحة الآن (HTTP $status)."
    }
}

@Composable
internal fun KoraxNewsCommentsPanel(article: NewsItem, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var comments by remember(article.url) { mutableStateOf<List<KoraxPublicComment>>(emptyList()) }
    var loading by remember(article.url) { mutableStateOf(true) }
    var sending by remember(article.url) { mutableStateOf(false) }
    var draft by remember(article.url) { mutableStateOf("") }
    var displayName by remember(article.url) {
        mutableStateOf(KoraxCommunityIdentity.displayName(context))
    }
    var message by remember(article.url) { mutableStateOf("") }
    var isError by remember(article.url) { mutableStateOf(false) }

    suspend fun refresh() {
        loading = true
        message = ""
        val result = runCatching { KoraxCommentsApi.listNews(article.url) }
        comments = result.getOrDefault(emptyList())
        if (result.isFailure) {
            val reason = result.exceptionOrNull()?.message.orEmpty()
            message = reason.takeIf { it.isNotBlank() && it.any { ch -> ch in 'ء'..'ي' } }
                ?: "تعذر تحميل التعليقات. تحقق من اتصال الإنترنت وحاول مرة أخرى."
            isError = true
        }
        loading = false
    }

    LaunchedEffect(article.url) { refresh() }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row {
            Column(Modifier.weight(1f)) {
                Text("مناقشة الخبر", color = KText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("تعليقات عامة بدون إنشاء حساب", color = KMuted, fontSize = 9.sp)
            }
            TextButton(
                enabled = !loading,
                onClick = { scope.launch { refresh() } }
            ) { Text("تحديث", color = KLime, fontSize = 10.sp) }
        }

        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it.take(24) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("اسم العرض") },
            placeholder = { Text("مشجع") }
        )

        when {
            loading -> Row {
                CircularProgressIndicator(Modifier.padding(end = 8.dp).size(18.dp), color = KLime, strokeWidth = 2.dp)
                Text("جارٍ تحميل التعليقات...", color = KMuted, fontSize = 10.sp)
            }
            comments.isEmpty() -> Text(
                "لا توجد تعليقات بعد. ابدأ النقاش باحترام.",
                color = KMuted, fontSize = 10.sp
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 210.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(comments, key = { it.id }) { comment ->
                    Column(Modifier.fillMaxWidth()) {
                        Row {
                            Text(
                                comment.displayName,
                                color = KLime,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(formatCommunityDate(comment.createdAt), color = KMuted, fontSize = 8.sp)
                        }
                        Text(
                            comment.text,
                            color = KText,
                            fontSize = 11.sp,
                            lineHeight = 17.sp
                        )
                    }
                    if (comment != comments.last()) Divider(color = KBorder)
                }
            }
        }

        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it.take(1200); message = ""; isError = false },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            label = { Text("اكتب تعليقك") },
            placeholder = { Text("شارك رأيك في الخبر...") },
            minLines = 2,
            maxLines = 4
        )

        if (message.isNotBlank()) {
            Text(message, color = if (isError) Color(0xFFFF7777) else KLime, fontSize = 9.sp)
        }

        Button(
            enabled = draft.trim().length >= 2 && !sending,
            onClick = {
                scope.launch {
                    sending = true
                    message = ""
                    isError = false
                    val result = runCatching {
                        KoraxCommentsApi.submitNews(context, article, draft, displayName)
                    }
                    if (result.isSuccess) {
                        displayName = KoraxCommunityIdentity.displayName(context)
                        draft = ""
                        message = "تم نشر تعليقك."
                        isError = false
                        refresh()
                    } else {
                        message = result.exceptionOrNull()?.message ?: "تعذر نشر التعليق."
                        isError = true
                    }
                    sending = false
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = KLime, contentColor = Color.Black)
        ) {
            if (sending) CircularProgressIndicator(Modifier.size(17.dp), color = Color.Black, strokeWidth = 2.dp)
            else Text("نشر التعليق", fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }

        Text(
            "يرجى احترام الآخرين. يتم تحديد عدد التعليقات وتنظيف النصوص على الخادم للحد من الإساءة والرسائل المزعجة.",
            color = KMuted, fontSize = 8.sp, lineHeight = 13.sp
        )
    }
}

private fun formatCommunityDate(raw: String): String {
    if (raw.isBlank()) return ""
    return runCatching {
        DateTimeFormatter.ofPattern("d MMM • HH:mm", Locale("ar"))
            .withZone(ZoneId.systemDefault())
            .format(Instant.parse(raw))
    }.getOrDefault("")
}

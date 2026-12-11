package com.tasks3d.app.data

import com.tasks3d.app.ui.theme.HumorEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.util.Base64
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class GeminiParsedResult(
    val action: String, // "create_task", "update_task", "clarify", "chat"
    val taskId: Long? = null,
    val title: String = "",
    val notes: String = "",
    val dueDateMillis: Long? = null,
    val hasTime: Boolean = false,
    val reminderMode: Int = 0,
    val priority: Int = 0,
    val repeatRule: Int = 0,
    val reply: String = ""
)

object GeminiAssistantClient {

    suspend fun processCommand(
        text: String,
        proxyUrl: String,
        userName: String,
        language: AppLanguage,
        history: List<Pair<Boolean, String>> = emptyList(),
        tasksContext: List<Pair<Long, String>> = emptyList()
    ): GeminiParsedResult = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) {
            return@withContext GeminiParsedResult("clarify", reply = HumorEngine.clarifyJoke(userName, language))
        }

        val cleanUrl = proxyUrl.trim()
        if (cleanUrl.isBlank() || !cleanUrl.startsWith("http")) {
            val msg = if (language == AppLanguage.ARABIC) {
                "⚠️ رابط وسيط Gemini (GEMINI_PROXY_URL) غير مضاف في البناء الحالي. ضيفه في GitHub Actions Secrets وأعد البناء."
            } else {
                "⚠️ GEMINI_PROXY_URL is missing in this build. Add it to GitHub Actions Secrets and rebuild."
            }
            return@withContext GeminiParsedResult("chat", reply = msg)
        }

        return@withContext callProxy(trimmed, cleanUrl, userName, language, history, tasksContext)
    }

    private fun callProxy(
        text: String,
        proxyUrl: String,
        userName: String,
        language: AppLanguage,
        history: List<Pair<Boolean, String>> = emptyList(),
        tasksContext: List<Pair<Long, String>> = emptyList()
    ): GeminiParsedResult {
        return try {
            val nowStr = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).format(Date())
            val conn = (URL(proxyUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                doOutput = true
                connectTimeout = 25000
                readTimeout = 45000
            }
            val histStr = history.takeLast(8).joinToString("\n") { (isUser, msg) ->
                (if (isUser) "المستخدم: " else "جيمي: ") + msg.substringBefore("\n")
            }
            val tasksStr = tasksContext.take(15).joinToString("\n") { (id, info) -> "#$id: $info" }
            val payload = JSONObject().apply {
                put("text", text)
                put("userName", userName)
                put("currentDate", nowStr)
                put("language", language.code)
                put("history", histStr)
                put("tasks", tasksStr)
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }

            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() } }.getOrNull().orEmpty().take(180)
                val msg = if (language == AppLanguage.ARABIC) {
                    "⚠️ خطأ من الوسيط (HTTP $code): $errBody"
                } else {
                    "⚠️ Proxy error (HTTP $code): $errBody"
                }
                return GeminiParsedResult("chat", reply = msg)
            }

            val rawBody = conn.inputStream.bufferedReader().use { it.readText() }.trim()
            val cleaned = rawBody.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val json = JSONObject(cleaned)

            if (json.length() == 0 || json.has("error")) {
                val errDetail = json.optString("error", "Empty response")
                val msg = if (language == AppLanguage.ARABIC) {
                    "⚠️ الوسيط رد ببيانات فارغة أو خطأ من Gemini ($errDetail). راجع GEMINI_API_KEY في Cloudflare."
                } else {
                    "⚠️ Proxy returned empty/error response ($errDetail). Check GEMINI_API_KEY in Cloudflare."
                }
                return GeminiParsedResult("chat", reply = msg)
            }

            val iso = if (json.isNull("dueDateIso")) null else json.optString("dueDateIso", "")
            val parsedMillis = iso?.takeIf { it.isNotBlank() && it != "null" }?.let {
                runCatching { SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).parse(it)?.time }.getOrNull()
            }

            val parsedTaskId = if (json.isNull("taskId")) null else json.optLong("taskId", -1L).takeIf { it > 0L }
            GeminiParsedResult(
                action = json.optString("action", "create_task"),
                taskId = parsedTaskId,
                title = json.optString("title", "").trim(),
                notes = json.optString("notes", "").trim(),
                dueDateMillis = parsedMillis,
                hasTime = json.optBoolean("hasTime", parsedMillis != null),
                reminderMode = json.optInt("reminderMode", 0),
                priority = json.optInt("priority", 0),
                repeatRule = json.optInt("repeatRule", 0),
                reply = json.optString("reply", "").trim()
            )
        } catch (e: Exception) {
            val msg = if (language == AppLanguage.ARABIC) {
                "⚠️ تعذر الاتصال بالوسيط (${e.javaClass.simpleName}): ${e.localizedMessage ?: "تأكد من الإنترنت"}"
            } else {
                "⚠️ Failed to reach AI proxy (${e.javaClass.simpleName}): ${e.localizedMessage ?: "Check internet"}"
            }
            GeminiParsedResult("chat", reply = msg)
        }
    }

    suspend fun generateAiJoke(
        scenario: String,
        contextText: String,
        userName: String,
        language: AppLanguage,
        proxyUrl: String
    ): String? = withContext(Dispatchers.IO) {
        val cleanUrl = proxyUrl.trim()
        if (cleanUrl.isBlank() || !cleanUrl.startsWith("http")) return@withContext null
        val promptText = when (scenario) {
            "overdue" -> if (language == AppLanguage.ARABIC)
                "قول جملة واحدة قصيرة ودمها خفيف ومختلفة بتفكر المستخدم إن مهمة ($contextText) متأخرة من غير ما تعمل مهمة جديدة."
            else
                "Write one short witty funny nudge reminding the user that task ($contextText) is overdue. Do not create a task."
            "all_completed" -> if (language == AppLanguage.ARABIC)
                "قول إفيه واحد قصير ومبهج ومختلف احتفالاً إن المستخدم خلص كل مهامه وآخرهم ($contextText). لا تعمل مهمة جديدة."
            else
                "Write one short celebratory witty joke because the user completed all tasks including ($contextText). Do not create a task."
            "notification" -> if (language == AppLanguage.ARABIC)
                "قول إفيه مصري قصير جداً (أقل من 12 كلمة) ومختلف لتنبيه المستخدم بميعاد مهمة: ($contextText). لا تعمل مهمة جديدة."
            else
                "Write one super short witty notification reminder (under 12 words) for task: ($contextText). Do not create a task."
            else -> if (language == AppLanguage.ARABIC)
                "رحب بالمستخدم بإفيه مصري خفيف ومختلف في جملة واحدة قصيرة واسأله عن مهمته الجاية. لا تعمل مهمة جديدة."
            else
                "Greet the user with one short witty original line and ask for their next task. Do not create a task."
        }
        val res = callProxy(promptText, cleanUrl, userName, language)
        res.reply.takeIf { it.isNotBlank() && !it.startsWith("⚠️") }
    }

    suspend fun generateTtsAudio(
        text: String,
        language: AppLanguage,
        proxyUrl: String
    ): Pair<ByteArray, Int>? = withContext(Dispatchers.IO) {
        val cleanUrl = proxyUrl.trim()
        if (cleanUrl.isBlank() || !cleanUrl.startsWith("http") || text.isBlank()) return@withContext null
        try {
            val conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                doOutput = true
                connectTimeout = 15000
                readTimeout = 25000
            }
            val payload = JSONObject().apply {
                put("mode", "tts")
                put("text", text)
                put("language", language.code)
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
            if (conn.responseCode !in 200..299) return@withContext null
            val raw = conn.inputStream.bufferedReader().use { it.readText() }.trim()
            val json = JSONObject(raw)
            val b64 = json.optString("audioBase64", "")
            if (b64.isBlank()) return@withContext null
            val rate = json.optInt("sampleRate", 24000).coerceIn(8000, 48000)
            Base64.decode(b64, Base64.DEFAULT) to rate
        } catch (_: Exception) {
            null
        }
    }
}

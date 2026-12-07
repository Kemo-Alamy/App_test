package com.tasks3d.app.data

import com.tasks3d.app.ui.theme.HumorEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class GeminiParsedResult(
    val action: String, // "create_task", "clarify", "chat"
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
        language: AppLanguage
    ): GeminiParsedResult = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) {
            return@withContext GeminiParsedResult("clarify", reply = HumorEngine.clarifyJoke(userName, language))
        }

        if (proxyUrl.isNotBlank() && proxyUrl.startsWith("http")) {
            val remote = callProxy(trimmed, proxyUrl, userName, language)
            if (remote != null) return@withContext remote
        }

        return@withContext localSmartParse(trimmed, userName, language)
    }

    private fun callProxy(
        text: String,
        proxyUrl: String,
        userName: String,
        language: AppLanguage
    ): GeminiParsedResult? {
        return runCatching {
            val nowStr = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).format(Date())
            val conn = (URL(proxyUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                doOutput = true
                connectTimeout = 8000
                readTimeout = 12000
            }
            val payload = JSONObject().apply {
                put("text", text)
                put("userName", userName)
                put("currentDate", nowStr)
                put("language", language.code)
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }

            if (conn.responseCode !in 200..299) return null
            val rawBody = conn.inputStream.bufferedReader().use { it.readText() }.trim()
            val cleaned = rawBody.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val json = JSONObject(cleaned)
            if (json.length() == 0) return null

            val iso = if (json.isNull("dueDateIso")) null else json.optString("dueDateIso", "")
            val parsedMillis = iso?.takeIf { it.isNotBlank() }?.let {
                runCatching { SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).parse(it)?.time }.getOrNull()
            }

            GeminiParsedResult(
                action = json.optString("action", "create_task"),
                title = json.optString("title", ""),
                notes = json.optString("notes", ""),
                dueDateMillis = parsedMillis,
                hasTime = json.optBoolean("hasTime", parsedMillis != null),
                reminderMode = json.optInt("reminderMode", 0),
                priority = json.optInt("priority", 0),
                repeatRule = json.optInt("repeatRule", 0),
                reply = json.optString("reply", "")
            )
        }.getOrNull()
    }

    private fun normalizeDigits(input: String): String {
        val ar = "٠١٢٣٤٥٦٧٨٩"
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = ar.indexOf(ch)
            sb.append(if (idx >= 0) ('0' + idx) else ch)
        }
        return sb.toString()
    }

    private fun localSmartParse(rawText: String, userName: String, lang: AppLanguage): GeminiParsedResult {
        val text = normalizeDigits(rawText)
        val lower = text.lowercase()
        if (text.length < 3 || lower in listOf("مرحبا", "اهلا", "hello", "hi", "ازيك", "عامل ايه")) {
            return GeminiParsedResult("clarify", reply = HumorEngine.greeting(userName, lang))
        }

        val cal = Calendar.getInstance()
        var hasDate = false
        if ("بكرة" in text || "بكرا" in text || "غدا" in text || "غداً" in text || "tomorrow" in lower) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            hasDate = true
        } else if ("اليوم" in text || "النهارده" in text || "today" in lower) {
            hasDate = true
        }

        var hasTime = false
        val hourMatch = Regex("(\\d{1,2})(?::(\\d{2}))?").find(text)
        if (hourMatch != null && ("الساعة" in text || "ساعة" in text || "pm" in lower || "am" in lower || "مساء" in text || "صباح" in text || ":" in hourMatch.value)) {
            var h = hourMatch.groupValues.getOrNull(1)?.toIntOrNull() ?: 9
            val m = hourMatch.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
            if (("مساء" in text || "م" in text || "pm" in lower) && h < 12) h += 12
            if (("صباح" in text || "ص" in text || "am" in lower) && h == 12) h = 0
            cal.set(Calendar.HOUR_OF_DAY, h.coerceIn(0, 23))
            cal.set(Calendar.MINUTE, m.coerceIn(0, 59))
            cal.set(Calendar.SECOND, 0)
            hasTime = true
            hasDate = true
        } else if (hasDate) {
            cal.set(Calendar.HOUR_OF_DAY, 9)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
        }

        val reminder = when {
            "منبه" in text || "alarm" in lower -> 2
            "اشعار" in text || "إشعار" in text || "notify" in lower || "reminder" in lower -> 1
            hasDate || hasTime -> 1
            else -> 0
        }

        val repeat = when {
            "يوميا" in text || "يومياً" in text || "كل يوم" in text || "daily" in lower -> 1
            "اسبوعيا" in text || "أسبوعياً" in text || "كل اسبوع" in text || "weekly" in lower -> 2
            "شهريا" in text || "شهرياً" in text || "monthly" in lower -> 3
            else -> 0
        }

        val cleanTitle = text
            .replace(Regex("عايز أضيف|عايز اضيف|عاوز أضيف|عاوز اضيف|ضيفلي|ضيف لي|أضف لي|اضف لي|حددلي مهمة|حددلي مهمه|حدد لي مهمة|اضف مهمة|أضف مهمة|اعمل مهمة|اعملي مهمة|فكرني ب|فكرني|ذكرني ب|ذكرني|ممكن تضيف|مهمة اسمها|اسمها|تفاصيلها|مع منبه|بمنبه|بإشعار|باشعار|بكرة|بكرا|غداً|غدا|اليوم|النهارده|النهاردة|صباحاً|صباحا|مساءً|مساءا|يومياً|يوميا|أسبوعياً|اسبوعيا|شهرياً|شهريا|remind me to|remind me|add task"), " ")
            .replace(Regex("(?:الساعة|ساعة|at)?\\s*\\d{1,2}(?::\\d{2})?\\s*(?:am|pm|ص|م)?"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { text }

        return GeminiParsedResult(
            action = "create_task",
            title = cleanTitle,
            dueDateMillis = if (hasDate) cal.timeInMillis else null,
            hasTime = hasTime,
            reminderMode = reminder,
            repeatRule = repeat,
            reply = HumorEngine.taskCreatedJoke(cleanTitle, userName, lang)
        )
    }
}

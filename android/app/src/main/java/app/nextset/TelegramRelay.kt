package app.nextset

import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.Base64
import org.json.JSONObject

internal val telegramRelayBaseUrl = BuildConfig.TELEGRAM_RELAY_URL
internal val telegramBotUrl = BuildConfig.TELEGRAM_BOT_URL
internal val telegramConfigured get() = telegramRelayBaseUrl.isNotEmpty() && telegramBotUrl.isNotEmpty()
internal const val telegramReportMime = "application/vnd.next-set.coach"

internal data class TelegramProfile(
    val connected: Boolean,
    val name: String?,
    val username: String?,
    val trainerName: String?,
    val routeId: String?,
)

internal object TelegramRelay {
    fun createLink(): Pair<String, String> {
        val code = randomToken()
        val key = randomToken()
        request("POST", "/app/telegram/link", key, JSONObject().put("code", code).put("key", key))
        return code to key
    }

    fun profile(key: String): TelegramProfile {
        val json = request("GET", "/app/telegram/profile", key)
        return TelegramProfile(
            connected = json.optBoolean("connected"),
            name = json.nonNullString("name"),
            username = json.nonNullString("username"),
            trainerName = json.nonNullString("trainerName"),
            routeId = json.nonNullString("routeId"),
        )
    }

    fun invite(key: String): String = request("POST", "/app/telegram/invite", key, JSONObject()).getString("code")

    fun submitReport(key: String, report: ByteArray) {
        request("POST", "/app/telegram/report", key, report, telegramReportMime)
    }

    private fun JSONObject.nonNullString(key: String): String? = if (isNull(key)) null else optString(key).takeIf(String::isNotBlank)

    private fun randomToken(): String = ByteArray(24).also(SecureRandom()::nextBytes).let {
        Base64.getUrlEncoder().withoutPadding().encodeToString(it)
    }

    private fun request(method: String, path: String, key: String, body: JSONObject? = null): JSONObject =
        request(method, path, key, body?.toString()?.toByteArray(Charsets.UTF_8), "application/json")

    private fun request(method: String, path: String, key: String, body: ByteArray?, contentType: String): JSONObject {
        check(telegramConfigured) { "Telegram не настроен для этой сборки." }
        val connection = (URL(telegramRelayBaseUrl + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            instanceFollowRedirects = false
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Authorization", "Bearer $key")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", contentType)
            }
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = runCatching { JSONObject(response).optString("error") }.getOrDefault("")
                throw TelegramRelayException(code, detail)
            }
            return JSONObject(response)
        } finally {
            connection.disconnect()
        }
    }
}

internal class TelegramRelayException(val statusCode: Int, val reason: String) :
    Exception(
        when (statusCode) {
            400 -> "Отчёт не принят. Подготовь его заново."
            401 -> "Сеанс Telegram истёк. Переподключи аккаунт."
            409 -> when (reason) {
                "not_connected" -> "Подключи Telegram и тренера перед отправкой."
                "route_changed" -> "Маршрут изменился. Обнови статус и подготовь отчёт заново."
                "delivery_in_progress" -> "Этот отчёт уже отправляется или был доставлен."
                else -> "Маршрут изменился или отчёт уже отправляется. Обнови статус."
            }
            503 -> "Telegram временно недоступен. Попробуй позже."
            else -> "Сервис Telegram недоступен ($statusCode)."
        },
    )

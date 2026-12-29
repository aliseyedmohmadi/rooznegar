package ir.rooznegar.planner.data

import ir.rooznegar.planner.model.AppData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class CloudSyncResult(
    val ok: Boolean,
    val direction: String, // "pulled" | "pushed" | "error"
    val message: String,
    val data: AppData? = null
)

object CloudSync {
    private fun normalizeBaseUrl(raw: String): String {
        var u = raw.trim().trimEnd('/')
        if (u.endsWith("/mcp", ignoreCase = true)) u = u.dropLast(4).trimEnd('/')
        if (u.endsWith("/api/sync", ignoreCase = true)) u = u.dropLast(9).trimEnd('/')
        return u
    }

    private fun parseIsoUtcMs(iso: String): Long {
        if (iso.isBlank()) return 0L
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSSSSS'Z'"
        )
        for (p in patterns) {
            try {
                val sdf = SimpleDateFormat(p, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
                return sdf.parse(iso.take(24).let { if (it.endsWith("Z")) it else "${it.take(19)}Z" })?.time ?: 0L
            } catch (_: Exception) {
            }
        }
        return 0L
    }

    suspend fun pull(local: AppData, baseUrlRaw: String, tokenRaw: String): CloudSyncResult = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(baseUrlRaw)
        val token = tokenRaw.trim()
        if (baseUrl.isEmpty() || token.isEmpty()) {
            return@withContext CloudSyncResult(false, "error", "آدرس سرور یا توکن وارد نشده است")
        }
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("$baseUrl/api/sync").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 15000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext CloudSyncResult(false, "error", "HTTP $code")
            }
            val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val remote = Storage.deserialize(raw).withSettings(
                mapOf(
                    "cloud_sync_url" to baseUrl,
                    "cloud_sync_token" to token,
                    "cloud_sync_auto" to local.getSetting("cloud_sync_auto", "1"),
                    "cloud_sync_last" to Storage.nowIso()
                )
            )
            CloudSyncResult(true, "pulled", "اطلاعات از سرور ابری دریافت شد", remote)
        } catch (e: Exception) {
            CloudSyncResult(false, "error", e.message ?: "خطای اتصال")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun push(local: AppData, baseUrlRaw: String, tokenRaw: String): CloudSyncResult = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(baseUrlRaw)
        val token = tokenRaw.trim()
        if (baseUrl.isEmpty() || token.isEmpty()) {
            return@withContext CloudSyncResult(false, "error", "آدرس سرور یا توکن وارد نشده است")
        }
        var conn: HttpURLConnection? = null
        try {
            val stamped = local.copy(updatedAt = Storage.nowIso()).withSettings(
                mapOf("cloud_sync_url" to baseUrl, "cloud_sync_token" to token)
            )
            val bytes = Storage.serialize(stamped).toByteArray(Charsets.UTF_8)
            conn = (URL("$baseUrl/api/sync").openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                doOutput = true
                connectTimeout = 15000
                readTimeout = 15000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setFixedLengthStreamingMode(bytes.size)
            }
            conn.outputStream.use { it.write(bytes) }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext CloudSyncResult(false, "error", "HTTP $code")
            }
            val done = stamped.withSetting("cloud_sync_last", Storage.nowIso())
            CloudSyncResult(true, "pushed", "اطلاعات به سرور ابری ارسال شد", done)
        } catch (e: Exception) {
            CloudSyncResult(false, "error", e.message ?: "خطای اتصال")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun smartSync(local: AppData, baseUrlRaw: String, tokenRaw: String): CloudSyncResult {
        val pulled = pull(local, baseUrlRaw, tokenRaw)
        if (!pulled.ok || pulled.data == null) return pulled
        val remote = pulled.data
        val localEmpty = local.tasks.isEmpty() && local.inboxItems.isEmpty() && local.habits.isEmpty() && local.goals.isEmpty()
        val remoteHasAny = remote.tasks.isNotEmpty() || remote.inboxItems.isNotEmpty() || remote.habits.isNotEmpty() || remote.goals.isNotEmpty()
        if (localEmpty && remoteHasAny) return pulled
        val lMs = parseIsoUtcMs(local.updatedAt)
        val rMs = parseIsoUtcMs(remote.updatedAt)
        if (rMs > lMs + 2000L) return pulled
        if (lMs > 0L && rMs > 0L && kotlin.math.abs(lMs - rMs) <= 2000L) {
            return CloudSyncResult(true, "unchanged", "اطلاعات به‌روز است", null)
        }
        return push(local, baseUrlRaw, tokenRaw)
    }
}

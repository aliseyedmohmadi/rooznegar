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
    val direction: String, // "pulled" | "pushed" | "unchanged" | "conflict" | "error"
    val message: String,
    val data: AppData? = null,
    val etag: String? = null
)

object CloudSync {
    private fun cleanEtag(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return raw.trim().removePrefix("W/").trim().trim('"').takeIf { it.isNotEmpty() }
    }

    internal fun isDataEmpty(data: AppData): Boolean =
        data.tasks.isEmpty() &&
            data.inboxItems.isEmpty() &&
            data.habits.isEmpty() &&
            data.goals.isEmpty() &&
            data.dailyReports.isEmpty() &&
            data.dayTemplates.isEmpty() &&
            data.recurrenceRules.isEmpty()

    internal fun isAllowedBaseUrl(raw: String): Boolean {
        return try {
            val uri = java.net.URI(raw)
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
            val host = uri.host?.lowercase(Locale.US) ?: return false
            when (scheme) {
                "https" -> true
                "http" -> host == "localhost" || host == "127.0.0.1"
                else -> false
            }
        } catch (_: Exception) {
            false
        }
    }

    internal fun normalizeBaseUrl(raw: String): String {
        var u = raw.trim().trimEnd('/')
        if (u.endsWith("/mcp", ignoreCase = true)) u = u.dropLast(4).trimEnd('/')
        if (u.endsWith("/api/sync", ignoreCase = true)) u = u.dropLast(9).trimEnd('/')
        return if (isAllowedBaseUrl(u)) u else ""
    }

    internal fun parseIsoUtcMs(iso: String): Long {
        if (iso.isBlank()) return 0L
        return try {
            val m = Regex("^(\\d{4}-\\d{2}-\\d{2})T(\\d{2}:\\d{2}:\\d{2})(?:\\.(\\d+))?(Z|[+-]\\d{2}(?::?\\d{2})?)?$").matchEntire(iso.trim())
            if (m != null) {
                val datePart = m.groupValues[1]
                val timePart = m.groupValues[2]
                val fracRaw = m.groupValues[3]
                val fracMs = fracRaw.padEnd(3, '0').take(3)
                val tzRaw = m.groupValues[4].ifEmpty { "Z" }
                val normTz = when {
                    tzRaw == "Z" -> "Z"
                    tzRaw.contains(":") -> tzRaw
                    tzRaw.length == 5 -> "${tzRaw.take(3)}:${tzRaw.drop(3)}"
                    tzRaw.length == 3 -> "${tzRaw}:00"
                    else -> "Z"
                }
                val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US)
                sdf.parse("${datePart}T${timePart}.${fracMs}${normTz}")?.time ?: 0L
            } else {
                0L
            }
        } catch (_: Exception) {
            try {
                val base = iso.trim().take(19)
                SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(base)?.time ?: 0L
            } catch (_: Exception) {
                0L
            }
        }
    }

    suspend fun pull(
        local: AppData,
        baseUrlRaw: String,
        tokenRaw: String,
        timeoutMs: Int = 15000
    ): CloudSyncResult = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(baseUrlRaw)
        val token = tokenRaw.trim()
        if (baseUrl.isEmpty() || token.isEmpty()) {
            val msg = if (baseUrlRaw.isNotBlank() && baseUrl.isEmpty()) "آدرس سرور نامعتبر است (فقط HTTPS مجاز است)" else "آدرس سرور یا توکن وارد نشده است"
            return@withContext CloudSyncResult(false, "error", msg)
        }
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("$baseUrl/api/sync").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                try { conn.errorStream?.close() } catch (_: Exception) {}
                return@withContext CloudSyncResult(false, "error", "HTTP $code")
            }
            val etag = cleanEtag(conn.getHeaderField("ETag"))
            val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            if (!Storage.hasExplicitUpdatedAt(raw)) {
                return@withContext CloudSyncResult(false, "error", "پاسخ سرور فاقد updatedAt معتبر است")
            }
            val parsedRemote = Storage.deserialize(raw, strictSchema = true)
            if (parseIsoUtcMs(parsedRemote.updatedAt) <= 0L) {
                return@withContext CloudSyncResult(false, "error", "زمان‌بندی پاسخ سرور نامعتبر است")
            }
            val remote = Storage.preserveLocalOnlySettings(local, parsedRemote).withSettings(
                mapOf(
                    "cloud_sync_url" to baseUrl,
                    "cloud_sync_token" to token,
                    "cloud_sync_auto" to local.getSetting("cloud_sync_auto", "1"),
                    "cloud_sync_last" to Storage.nowIso()
                )
            )
            CloudSyncResult(true, "pulled", "اطلاعات از سرور ابری دریافت شد", remote, etag)
        } catch (e: Exception) {
            CloudSyncResult(false, "error", e.message ?: "خطای اتصال")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun push(
        local: AppData,
        baseUrlRaw: String,
        tokenRaw: String,
        ifMatchEtag: String? = null,
        timeoutMs: Int = 15000
    ): CloudSyncResult = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(baseUrlRaw)
        val token = tokenRaw.trim()
        if (baseUrl.isEmpty() || token.isEmpty()) {
            val msg = if (baseUrlRaw.isNotBlank() && baseUrl.isEmpty()) "آدرس سرور نامعتبر است (فقط HTTPS مجاز است)" else "آدرس سرور یا توکن وارد نشده است"
            return@withContext CloudSyncResult(false, "error", msg)
        }
        var conn: HttpURLConnection? = null
        try {
            val stamp = if (local.updatedAt.isNotBlank() && parseIsoUtcMs(local.updatedAt) > 0L) local.updatedAt else Storage.nowIso()
            val stamped = local.copy(updatedAt = stamp).withSettings(
                mapOf("cloud_sync_url" to baseUrl, "cloud_sync_token" to token)
            )
            val bytes = Storage.serialize(stamped, stripLocalSecrets = true).toByteArray(Charsets.UTF_8)
            conn = (URL("$baseUrl/api/sync").openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                doOutput = true
                instanceFollowRedirects = false
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                cleanEtag(ifMatchEtag)?.let {
                    setRequestProperty("If-Match", "\"$it\"")
                }
                setFixedLengthStreamingMode(bytes.size)
            }
            conn.outputStream.use { it.write(bytes) }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_CONFLICT) {
                val curEtag = cleanEtag(conn.getHeaderField("ETag"))
                try { conn.errorStream?.close() } catch (_: Exception) {}
                return@withContext CloudSyncResult(false, "conflict", "نسخه سرور همزمان تغییر کرده است؛ در حال دریافت مجدد", null, curEtag)
            }
            if (code !in 200..299) {
                try { conn.errorStream?.close() } catch (_: Exception) {}
                return@withContext CloudSyncResult(false, "error", "HTTP $code")
            }
            val newEtag = cleanEtag(conn.getHeaderField("ETag"))
            try { conn.inputStream?.close() } catch (_: Exception) {}
            val done = stamped.withSetting("cloud_sync_last", Storage.nowIso())
            CloudSyncResult(true, "pushed", "اطلاعات به سرور ابری ارسال شد", done, newEtag)
        } catch (e: Exception) {
            CloudSyncResult(false, "error", e.message ?: "خطای اتصال")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun smartSync(
        local: AppData,
        baseUrlRaw: String,
        tokenRaw: String,
        timeoutMs: Int = 15000
    ): CloudSyncResult {
        val pulled = pull(local, baseUrlRaw, tokenRaw, timeoutMs)
        if (!pulled.ok || pulled.data == null) return pulled
        val remote = pulled.data
        val hasEverSynced = local.getSetting("cloud_sync_last", "").isNotBlank()
        if (pulled.etag.equals("empty", ignoreCase = true) && !isDataEmpty(local)) {
            return push(local, baseUrlRaw, tokenRaw, pulled.etag, timeoutMs)
        }
        if (!hasEverSynced && isDataEmpty(local) && !isDataEmpty(remote)) return pulled
        val lMs = parseIsoUtcMs(local.updatedAt)
        val rMs = parseIsoUtcMs(remote.updatedAt)
        if (rMs <= 0L) return CloudSyncResult(false, "error", "زمان‌بندی سرور نامعتبر است")
        if (lMs <= 0L || rMs > lMs) return pulled
        if (rMs == lMs) {
            return CloudSyncResult(true, "unchanged", "همه‌چیز به‌روز است ✓", null, pulled.etag)
        }
        return push(local, baseUrlRaw, tokenRaw, pulled.etag, timeoutMs)
    }
}

package ir.rooznegar.planner.data

import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.model.AppData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class CloudSyncResult(
    val ok: Boolean,
    val direction: String, // "pulled" | "pushed" | "unchanged" | "conflict" | "error"
    val message: String,
    val data: AppData? = null,
    val etag: String? = null,
    val remoteUpdatedAt: String? = null,
    val remoteTaskCount: Int? = null,
    val contentMismatch: Boolean = false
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

    internal fun stripInvisibleControls(raw: String): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch == '\u200E' || ch == '\u200F' || ch == '\uFEFF' ||
                ch in '\u202A'..'\u202E' ||
                ch in '\u2066'..'\u2069'
            ) continue
            sb.append(ch)
        }
        return sb.toString().trim()
    }

    internal fun cleanToken(raw: String): String = stripInvisibleControls(raw)

    internal fun isAllowedBaseUrl(raw: String): Boolean {
        return try {
            val uri = URI(raw)
            if (!uri.rawUserInfo.isNullOrEmpty() || !uri.rawQuery.isNullOrEmpty() || !uri.rawFragment.isNullOrEmpty()) {
                return false
            }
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
        var u = stripInvisibleControls(raw).trimEnd('/')
        if (u.isEmpty()) return ""
        if (u.endsWith("/mcp", ignoreCase = true)) u = u.dropLast(4).trimEnd('/')
        if (u.endsWith("/api/sync", ignoreCase = true)) u = u.dropLast(9).trimEnd('/')
        return if (isAllowedBaseUrl(u)) u else ""
    }

    private fun readErrorBodySnippet(conn: HttpURLConnection): String {
        return try {
            val es = conn.errorStream ?: return ""
            val buf = ByteArray(1024)
            val n = es.use { it.read(buf) }
            if (n > 0) String(buf, 0, n, Charsets.UTF_8).trim().take(200) else ""
        } catch (_: Exception) {
            ""
        }
    }

    private fun parseIsoEpochSecondsAndNanos(iso: String): Pair<Long, Int>? {
        if (iso.isBlank()) return null
        val m = Regex("^(\\d{4}-\\d{2}-\\d{2})T(\\d{2}:\\d{2}:\\d{2})(?:\\.(\\d+))?(Z|[+-]\\d{2}(?::?\\d{2})?)?$").matchEntire(iso.trim())
            ?: return null
        return try {
            val datePart = m.groupValues[1]
            val timePart = m.groupValues[2]
            val fracRaw = m.groupValues[3]
            val nanos = fracRaw.padEnd(9, '0').take(9).toIntOrNull() ?: 0
            val tzRaw = m.groupValues[4].ifEmpty { "Z" }
            val normTz = when {
                tzRaw == "Z" -> "Z"
                tzRaw.contains(":") -> tzRaw
                tzRaw.length == 5 -> "${tzRaw.take(3)}:${tzRaw.drop(3)}"
                tzRaw.length == 3 -> "${tzRaw}:00"
                else -> "Z"
            }
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)
            val sec = (sdf.parse("${datePart}T${timePart}${normTz}")?.time ?: return null) / 1000L
            sec to nanos
        } catch (_: Exception) {
            null
        }
    }

    internal fun compareIsoTimestamps(a: String, b: String): Int {
        val pa = parseIsoEpochSecondsAndNanos(a)
        val pb = parseIsoEpochSecondsAndNanos(b)
        if (pa != null && pb != null) {
            val cSec = pa.first.compareTo(pb.first)
            return if (cSec != 0) cSec else pa.second.compareTo(pb.second)
        }
        return parseIsoUtcMs(a).compareTo(parseIsoUtcMs(b))
    }

    internal fun computeContentFingerprint(data: AppData): String {
        val sb = StringBuilder()
        data.categories.sortedBy { it.id }.forEach { c ->
            sb.append("C|").append(c.id).append('|').append(c.name).append('|').append(c.color).append('\n')
        }
        data.tasks.sortedBy { it.id }.forEach { t ->
            sb.append("T|").append(t.id).append('|').append(t.date).append('|')
                .append(t.type).append('|').append(t.startTime ?: "").append('|')
                .append(t.endTime ?: "").append('|').append(t.title).append('|')
                .append(if (t.isDone) "1" else "0").append('|').append(t.categoryId ?: "").append('|')
                .append(t.resultNote).append('|').append(t.priority).append('|')
                .append(if (t.isStarred) "1" else "0").append('|')
                .append(t.estimatedMinutes?.toString() ?: "").append('|')
                .append(t.actualSeconds).append('|').append(t.goalId ?: "").append('|')
                .append(t.recurrenceId ?: "").append('|')
                .append(t.carriedToDate ?: "").append('|')
                .append(t.carriedToTaskId ?: "").append('\n')
            t.subtasks.sortedBy { it.id }.forEach { s ->
                sb.append("TS|").append(t.id).append('|').append(s.id).append('|')
                    .append(s.title).append('|').append(if (s.isDone) "1" else "0").append('\n')
            }
        }
        data.inboxItems.sortedBy { it.id }.forEach { it ->
            sb.append("I|").append(it.id).append('|').append(it.title).append('|')
                .append(it.categoryId ?: "").append('|').append(it.priority).append('|')
                .append(it.note).append('\n')
            it.subtasks.sortedBy { s -> s.id }.forEach { s ->
                sb.append("IS|").append(it.id).append('|').append(s.id).append('|')
                    .append(s.title).append('|').append(if (s.isDone) "1" else "0").append('\n')
            }
        }
        data.recurrenceRules.sortedBy { it.id }.forEach { r ->
            val dows = r.daysOfWeek.sorted().joinToString(",")
            val excl = r.excludedDates.sorted().joinToString(",")
            sb.append("R|").append(r.id).append('|').append(r.title).append('|')
                .append(r.type).append('|').append(r.startTime ?: "").append('|').append(r.endTime ?: "").append('|')
                .append(r.categoryId ?: "").append('|').append(r.priority).append('|')
                .append(r.estimatedMinutes?.toString() ?: "").append('|')
                .append(r.goalId ?: "").append('|')
                .append(if (r.isActive) "1" else "0").append('|').append(r.startDate).append('|')
                .append(dows).append('|').append(excl).append('\n')
        }
        data.habits.sortedBy { it.id }.forEach { h ->
            sb.append("H|").append(h.id).append('|').append(h.title).append('|').append(h.color).append('\n')
        }
        data.habitLogs.entries.sortedBy { it.key }.forEach { (k, v) ->
            sb.append("HL|").append(k).append('|').append(v.sorted().joinToString(",")).append('\n')
        }
        data.goals.sortedBy { it.id }.forEach { g ->
            sb.append("G|").append(g.id).append('|').append(g.title).append('|')
                .append(g.scope).append('|').append(g.periodKey).append('|')
                .append(g.color).append('|').append(if (g.isArchived) "1" else "0").append('|')
                .append(g.note).append('\n')
        }
        data.dayTemplates.sortedBy { it.id }.forEach { tpl ->
            sb.append("DT|").append(tpl.id).append('|').append(tpl.name).append('\n')
            tpl.items.sortedBy { it.id }.forEach { ti ->
                sb.append("DTI|").append(tpl.id).append('|').append(ti.id).append('|')
                    .append(ti.title).append('|').append(ti.type).append('|')
                    .append(ti.startTime ?: "").append('|').append(ti.endTime ?: "").append('|')
                    .append(ti.categoryId ?: "").append('|').append(ti.priority).append('|')
                    .append(ti.estimatedMinutes?.toString() ?: "").append('\n')
            }
        }
        data.dailyReports.entries.sortedBy { it.key }.forEach { (k, v) ->
            sb.append("DR|").append(k).append('|').append(v.content).append('\n')
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(sb.toString().toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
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
        val token = cleanToken(tokenRaw)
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
                val body = readErrorBodySnippet(conn)
                return@withContext CloudSyncResult(false, "error", if (body.isNotEmpty()) "HTTP $code: $body" else "HTTP $code")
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
                    "cloud_sync_etag" to (etag ?: ""),
                    "cloud_sync_auto" to local.getSetting("cloud_sync_auto", "1"),
                    "cloud_sync_last" to Storage.nowIso()
                )
            )
            CloudSyncResult(
                ok = true,
                direction = "pulled",
                message = "اطلاعات از سرور ابری دریافت شد",
                data = remote,
                etag = etag,
                remoteUpdatedAt = parsedRemote.updatedAt,
                remoteTaskCount = parsedRemote.tasks.size
            )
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
        val token = cleanToken(tokenRaw)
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
                val body = readErrorBodySnippet(conn)
                return@withContext CloudSyncResult(false, "error", if (body.isNotEmpty()) "HTTP $code: $body" else "HTTP $code")
            }
            val newEtag = cleanEtag(conn.getHeaderField("ETag"))
            try { conn.inputStream?.close() } catch (_: Exception) {}
            val done = stamped.withSettings(
                mapOf(
                    "cloud_sync_last" to Storage.nowIso(),
                    "cloud_sync_etag" to (newEtag ?: "")
                )
            )
            CloudSyncResult(
                ok = true,
                direction = "pushed",
                message = "اطلاعات به سرور ابری ارسال شد",
                data = done,
                etag = newEtag,
                remoteUpdatedAt = stamp,
                remoteTaskCount = done.tasks.size
            )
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
        val cmp = if (lMs > 0L) compareIsoTimestamps(remote.updatedAt, local.updatedAt) else 1
        if (lMs <= 0L || cmp > 0) return pulled
        if (cmp == 0) {
            val localFp = computeContentFingerprint(local)
            val remoteFp = computeContentFingerprint(remote)
            val mismatch = localFp != remoteFp
            val msg = if (mismatch) {
                "هشدار: زمان‌بندی یکی است ولی اطلاعات فرق دارد! (لوکال: ${Jalali.toPersianDigits(local.tasks.size)} کار / سرور: ${Jalali.toPersianDigits(remote.tasks.size)} کار) — Push یا Pull بزن"
            } else {
                "همه‌چیز به‌روز است ✓ (سرور: ${Jalali.toPersianDigits(remote.tasks.size)} کار)"
            }
            return CloudSyncResult(
                ok = true,
                direction = "unchanged",
                message = msg,
                data = null,
                etag = pulled.etag,
                remoteUpdatedAt = remote.updatedAt,
                remoteTaskCount = remote.tasks.size,
                contentMismatch = mismatch
            )
        }
        return push(local, baseUrlRaw, tokenRaw, pulled.etag, timeoutMs)
    }
}

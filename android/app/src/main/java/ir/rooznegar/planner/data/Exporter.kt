package ir.rooznegar.planner.data

import android.app.Activity
import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import ir.rooznegar.planner.model.AppData
import ir.rooznegar.planner.model.FormatHelper
import ir.rooznegar.planner.model.HabitHelper
import ir.rooznegar.planner.model.PeriodHelper
import ir.rooznegar.planner.model.TaskItem
import kotlin.math.roundToInt

object Exporter {
    private fun enumerateDates(startIso: String, endIso: String): List<String> {
        val out = mutableListOf<String>()
        var cur = startIso
        var guard = 0
        while (cur <= endIso && guard < 400) {
            out.add(cur)
            cur = Jalali.addDaysIso(cur, 1)
            guard++
        }
        return out
    }

    private fun catName(data: AppData, id: String?): String =
        if (id.isNullOrBlank()) "" else data.categories.firstOrNull { it.id == id }?.name.orEmpty()

    fun buildMarkdown(lang: String, data: AppData, startIso: String, endIso: String, title: String): String {
        val isRtl = Loc.isRtl(lang)
        val dates = enumerateDates(startIso, endIso)
        val rangeTasks = data.tasks.filter { it.date >= startIso && it.date <= endIso }
        val total = rangeTasks.size
        val done = rangeTasks.count { it.isDone }
        val totalEst = rangeTasks.sumOf { FormatHelper.effectiveMinutes(it) }
        val totalAct = rangeTasks.sumOf { it.actualSeconds }
        val pct = if (total > 0) (done * 100.0 / total).roundToInt() else 0

        val sb = StringBuilder()
        sb.appendLine("# $title\n")
        if (isRtl) {
            val period = if (startIso == endIso) Jalali.formatShort(startIso, true)
            else "${Jalali.formatShort(startIso, true)} تا ${Jalali.formatShort(endIso, true)}"
            sb.appendLine("- **بازه:** $period")
            sb.appendLine("- **انجام‌شده:** ${Jalali.toPersianDigits(done)} از ${Jalali.toPersianDigits(total)} (${Jalali.toPersianDigits(pct)}٪)")
            sb.appendLine("- **زمان تخمینی / واقعی:** ${FormatHelper.formatMinutes(lang, totalEst)} / ${FormatHelper.formatActualShort(lang, totalAct)}")
        } else {
            val period = if (startIso == endIso) Jalali.formatShort(startIso, false)
            else "${Jalali.formatShort(startIso, false)} – ${Jalali.formatShort(endIso, false)}"
            sb.appendLine("- **Period:** $period")
            sb.appendLine("- **Completed:** $done / $total ($pct%)")
            sb.appendLine("- **Estimated / Actual Time:** ${FormatHelper.formatMinutes(lang, totalEst)} / ${FormatHelper.formatActualShort(lang, totalAct)}")
        }
        sb.appendLine()

        if (data.habits.isNotEmpty() && dates.isNotEmpty()) {
            val today = Jalali.todayIso()
            val asOf = if (endIso > today) today else endIso
            sb.appendLine("## ${Loc.t(lang, "عادت‌های روزانه", "Habits Summary")}")
            data.habits.forEach { h ->
                val hd = dates.count { HabitHelper.isDoneOnDate(data.habitLogs, h.id, it) }
                val hp = (hd * 100.0 / dates.size).roundToInt()
                val st = HabitHelper.currentStreak(data.habitLogs, h.id, asOf)
                val streakLbl = Loc.t(lang, "زنجیره", "Streak")
                sb.appendLine("- ${h.title}: ${Loc.digits(lang, hd)}/${Loc.digits(lang, dates.size)} (${Loc.percent(lang, hp)}) • $streakLbl: ${Loc.digits(lang, st)}")
            }
            sb.appendLine()
        }

        val activeGoals = data.goals.filter { !it.isArchived }
        if (activeGoals.isNotEmpty()) {
            sb.appendLine("## ${Loc.t(lang, "اهداف فعال", "Active Goals")}")
            activeGoals.forEach { g ->
                val gt = data.tasks.filter { it.goalId == g.id }
                val gd = gt.count { it.isDone }
                val gp = if (gt.isNotEmpty()) (gd * 100.0 / gt.size).roundToInt() else 0
                sb.appendLine("- **${g.title}** (${PeriodHelper.formatGoalPeriod(lang, g)}): ${Loc.digits(lang, gd)}/${Loc.digits(lang, gt.size)} (${Loc.percent(lang, gp)})")
            }
            sb.appendLine()
        }

        dates.forEach { d ->
            val hourly = rangeTasks.filter { it.date == d && it.type == "hourly" }.sortedBy { it.startTime ?: "99:99" }
            val free = rangeTasks.filter { it.date == d && it.type != "hourly" }.sortedBy { it.sortOrder }
            val rep = data.dailyReports[d]?.content?.trim().orEmpty()
            if (dates.size > 1 && hourly.isEmpty() && free.isEmpty() && rep.isEmpty()) return@forEach
            sb.appendLine("---\n## ${Jalali.formatFull(d, isRtl)}\n")
            if (hourly.isNotEmpty()) {
                sb.appendLine("### ${Loc.t(lang, "برنامه ساعتی", "Scheduled Tasks")}")
                hourly.forEach { appendTaskMd(sb, lang, data, it) }
                sb.appendLine()
            }
            if (free.isNotEmpty()) {
                sb.appendLine("### ${Loc.t(lang, "کارهای آزاد", "Open Tasks")}")
                free.forEach { appendTaskMd(sb, lang, data, it) }
                sb.appendLine()
            }
            if (rep.isNotEmpty()) {
                sb.appendLine("### ${Loc.t(lang, "گزارش آزاد پایان روز", "End-of-Day Reflection")}")
                sb.appendLine(rep)
                sb.appendLine()
            }
        }
        return sb.toString()
    }

    private fun appendTaskMd(sb: StringBuilder, lang: String, data: AppData, t: TaskItem) {
        val chk = if (t.isDone) "[x]" else "[ ]"
        val star = if (t.isStarred) "⭐ " else ""
        val time = if (t.type == "hourly" && (!t.startTime.isNullOrBlank() || !t.endTime.isNullOrBlank())) {
            "`${t.startTime ?: "--"}–${t.endTime ?: "--"}` "
        } else ""
        val cat = catName(data, t.categoryId)
        val meta = buildString {
            if (cat.isNotBlank()) append(" `#$cat`")
            if (t.estimatedMinutes != null) append(" • ${Loc.t(lang, "تخمین", "Est")}: ${FormatHelper.formatMinutes(lang, t.estimatedMinutes)}")
            if (t.actualSeconds > 0) append(" • ${Loc.t(lang, "واقعی", "Actual")}: ${FormatHelper.formatActualShort(lang, t.actualSeconds)}")
        }
        sb.appendLine("- $chk $star$time${t.title}$meta")
        t.subtasks.forEach { s -> sb.appendLine("  - ${if (s.isDone) "[x]" else "[ ]"} ${s.title}") }
        if (t.resultNote.isNotBlank()) {
            t.resultNote.trim().replace("\r\n", "\n").replace("\r", "\n").lines().forEach { line ->
                sb.appendLine("  > $line")
            }
        }
    }

    private fun foldIcsLine(line: String): String {
        val bytes = line.toByteArray(Charsets.UTF_8)
        if (bytes.size <= 75) return line
        val sb = StringBuilder()
        var curBytes = 0
        var first = true
        for (cp in line.codePoints().toArray()) {
            val ch = String(Character.toChars(cp))
            val len = ch.toByteArray(Charsets.UTF_8).size
            val limit = if (first) 75 else 74
            if (curBytes + len > limit && curBytes > 0) {
                sb.append("\r\n ")
                curBytes = 0
                first = false
            }
            sb.append(ch)
            curBytes += len
        }
        return sb.toString()
    }

    private fun sanitizeIcsUid(raw: String): String {
        val cleaned = raw.replace(Regex("[^A-Za-z0-9._-]"), "")
        return cleaned.ifBlank { UUID.randomUUID().toString() }
    }

    fun buildIcs(data: AppData, startIso: String, endIso: String): String {
        val sdfUtc = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val dtStamp = sdfUtc.format(Date())
        val lines = mutableListOf(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:-//Rooznegar//Android 3.2//EN",
            "CALSCALE:GREGORIAN"
        )
        data.tasks
            .filter { it.date >= startIso && it.date <= endIso }
            .forEach { t ->
                val d = t.date.replace("-", "")
                lines.add("BEGIN:VEVENT")
                lines.add("UID:${sanitizeIcsUid(t.id)}@rooznegar.local")
                lines.add("DTSTAMP:$dtStamp")
                val summary = if (t.isDone) "✓ ${t.title}" else t.title
                lines.add("SUMMARY:${escapeIcs(summary)}")
                if (t.type == "hourly" && FormatHelper.isValidTimeHHmm(t.startTime)) {
                    val sp = t.startTime!!.split(":")
                    val startMin = sp[0].toInt() * 60 + sp[1].toInt()
                    var endDate = t.date
                    val endMin = if (FormatHelper.isValidTimeHHmm(t.endTime)) {
                        val ep = t.endTime!!.split(":")
                        val em = ep[0].toInt() * 60 + ep[1].toInt()
                        if (em > startMin) em else startMin + (t.estimatedMinutes?.takeIf { it > 0 } ?: 60)
                    } else {
                        startMin + (t.estimatedMinutes?.takeIf { it > 0 } ?: 60)
                    }
                    val totalEndDays = endMin / 1440
                    val remEndMin = endMin % 1440
                    if (totalEndDays > 0) endDate = Jalali.addDaysIso(t.date, totalEndDays)
                    val sStr = String.format(Locale.US, "%02d%02d00", startMin / 60, startMin % 60)
                    val eStr = String.format(Locale.US, "%02d%02d00", remEndMin / 60, remEndMin % 60)
                    lines.add("DTSTART:${d}T$sStr")
                    lines.add("DTEND:${endDate.replace("-", "")}T$eStr")
                } else {
                    val nextDay = Jalali.addDaysIso(t.date, 1).replace("-", "")
                    lines.add("DTSTART;VALUE=DATE:$d")
                    lines.add("DTEND;VALUE=DATE:$nextDay")
                }
                if (t.resultNote.isNotBlank()) lines.add("DESCRIPTION:${escapeIcs(t.resultNote)}")
                // RFC 5545 §3.8.1.11: STATUS:COMPLETED is only valid on VTODO, never VEVENT
                lines.add("STATUS:CONFIRMED")
                if (t.isDone) lines.add("TRANSP:TRANSPARENT")
                lines.add("END:VEVENT")
            }
        lines.add("END:VCALENDAR")
        return lines.joinToString("\r\n") { foldIcsLine(it) } + "\r\n"
    }

    private fun escapeIcs(text: String): String =
        text.replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace("\\", "\\\\")
            .replace("\n", "\\n")
            .replace(",", "\\,")
            .replace(";", "\\;")

    private fun renderInlineMarkdownHtml(escaped: String): String {
        return escaped
            .replace(Regex("\\*\\*(.+?)\\*\\*"), "<strong>$1</strong>")
            .replace(Regex("`([^`]+)`"), "<code>$1</code>")
            .replace("[x] ", "☑ ")
            .replace("[ ] ", "☐ ")
    }

    fun buildHtml(lang: String, data: AppData, startIso: String, endIso: String, title: String): String {
        val dir = if (Loc.isRtl(lang)) "rtl" else "ltr"
        val md = buildMarkdown(lang, data, startIso, endIso, title)
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .lines()
            .joinToString("\n") { line ->
                when {
                    line.startsWith("# ") -> "<h1>${renderInlineMarkdownHtml(line.drop(2))}</h1>"
                    line.startsWith("## ") -> "<h2>${renderInlineMarkdownHtml(line.drop(3))}</h2>"
                    line.startsWith("### ") -> "<h3>${renderInlineMarkdownHtml(line.drop(4))}</h3>"
                    line == "---" -> "<hr/>"
                    line.startsWith("- ") -> "<div class='li'>• ${renderInlineMarkdownHtml(line.drop(2))}</div>"
                    line.startsWith("  - ") -> "<div class='sub'>◦ ${renderInlineMarkdownHtml(line.drop(4))}</div>"
                    line.startsWith("  &gt; ") -> "<blockquote>${renderInlineMarkdownHtml(line.drop(7))}</blockquote>"
                    line.isBlank() -> ""
                    else -> "<p>${renderInlineMarkdownHtml(line)}</p>"
                }
            }
        return """
            <!doctype html>
            <html dir="$dir" lang="$lang">
            <head>
            <meta charset="utf-8"/>
            <style>
              body { font-family: sans-serif; padding: 20px; color: #1f2937; line-height: 1.65; }
              h1 { color: #b45a3c; border-bottom: 2px solid #e5e7eb; padding-bottom: 6px; }
              h2 { margin-top: 22px; color: #111827; }
              h3 { color: #374151; margin-bottom: 4px; }
              code { background: #f3f4f6; padding: 1px 4px; border-radius: 4px; font-size: 0.9em; }
              .li { margin: 4px 0; }
              .sub { margin: 2px 18px; color: #4b5563; font-size: 0.92em; }
              blockquote { margin: 4px 20px; padding: 6px 12px; border-inline-start: 3px solid #d1d5db; color: #4b5563; background: #f9fafb; }
              hr { border: none; border-top: 1px solid #e5e7eb; margin: 18px 0; }
            </style>
            </head>
            <body>$md</body>
            </html>
        """.trimIndent()
    }

    fun printHtml(context: Context, jobName: String, html: String) {
        var ctxWalk: Context? = context
        var act: Activity? = null
        while (ctxWalk is android.content.ContextWrapper) {
            if (ctxWalk is Activity) { act = ctxWalk; break }
            ctxWalk = ctxWalk.baseContext
        }
        val safeCtx = act ?: context
        if (act != null && (act.isFinishing || act.isDestroyed)) return
        try {
            val webView = WebView(safeCtx)
            val wvRef = java.lang.ref.WeakReference(webView)
            val actRef = java.lang.ref.WeakReference(act)
            val handler = android.os.Handler(android.os.Looper.getMainLooper())
            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    try {
                        val a = actRef.get()
                        if (a != null && (a.isFinishing || a.isDestroyed)) {
                            view?.destroy()
                            return
                        }
                        val pm = safeCtx.getSystemService(Context.PRINT_SERVICE) as PrintManager
                        val adapter = webView.createPrintDocumentAdapter(jobName)
                        val job = pm.print(jobName, adapter, PrintAttributes.Builder().build())
                        var checks = 0
                        val checker = object : Runnable {
                            override fun run() {
                                checks++
                                val done = try {
                                    job.isCompleted || job.isCancelled || job.isFailed
                                } catch (_: Exception) {
                                    true
                                }
                                val host = actRef.get()
                                if (done || checks >= 150 || (host != null && (host.isFinishing || host.isDestroyed))) {
                                    try { wvRef.get()?.destroy() } catch (_: Exception) {}
                                } else {
                                    handler.postDelayed(this, 2_000L)
                                }
                            }
                        }
                        handler.postDelayed(checker, 3_000L)
                    } catch (_: Exception) {
                        Toast.makeText(safeCtx, "خطا در چاپ / ساخت PDF", Toast.LENGTH_SHORT).show()
                        try { view?.destroy() } catch (_: Exception) {}
                    }
                }
            }
            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        } catch (_: Exception) {
            Toast.makeText(safeCtx, "سرویس WebView برای ساخت PDF در دسترس نیست", Toast.LENGTH_SHORT).show()
        }
    }
}

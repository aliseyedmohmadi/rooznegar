package ir.rooznegar.planner.data

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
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
            sb.appendLine("## ${Loc.t(lang, "عادت‌های روزانه", "Habits Summary")}")
            data.habits.forEach { h ->
                val hd = dates.count { HabitHelper.isDoneOnDate(data.habitLogs, h.id, it) }
                val hp = (hd * 100.0 / dates.size).roundToInt()
                val st = HabitHelper.currentStreak(data.habitLogs, h.id, endIso)
                sb.appendLine("- ${h.title}: ${Loc.digits(lang, hd)}/${Loc.digits(lang, dates.size)} (${Loc.percent(lang, hp)}) • Streak: ${Loc.digits(lang, st)}")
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
            if (t.estimatedMinutes != null) append(" • Est: ${FormatHelper.formatMinutes(lang, t.estimatedMinutes)}")
            if (t.actualSeconds > 0) append(" • Actual: ${FormatHelper.formatActualShort(lang, t.actualSeconds)}")
        }
        sb.appendLine("- $chk $star$time${t.title}$meta")
        t.subtasks.forEach { s -> sb.appendLine("  - ${if (s.isDone) "[x]" else "[ ]"} ${s.title}") }
        if (t.resultNote.isNotBlank()) sb.appendLine("  > ${t.resultNote.trim()}")
    }

    fun buildIcs(data: AppData, startIso: String, endIso: String): String {
        val sb = StringBuilder()
        sb.appendLine("BEGIN:VCALENDAR")
        sb.appendLine("VERSION:2.0")
        sb.appendLine("PRODID:-//Rooznegar//Android 3.2//EN")
        sb.appendLine("CALSCALE:GREGORIAN")
        data.tasks
            .filter { it.date >= startIso && it.date <= endIso }
            .forEach { t ->
                val d = t.date.replace("-", "")
                sb.appendLine("BEGIN:VEVENT")
                sb.appendLine("UID:${t.id}@rooznegar.local")
                sb.appendLine("SUMMARY:${escapeIcs(t.title)}")
                if (t.type == "hourly" && FormatHelper.isValidTimeHHmm(t.startTime)) {
                    val s = t.startTime!!.replace(":", "") + "00"
                    val e = if (FormatHelper.isValidTimeHHmm(t.endTime)) t.endTime!!.replace(":", "") + "00" else s
                    sb.appendLine("DTSTART:${d}T$s")
                    sb.appendLine("DTEND:${d}T$e")
                } else {
                    val nextDay = Jalali.addDaysIso(t.date, 1).replace("-", "")
                    sb.appendLine("DTSTART;VALUE=DATE:$d")
                    sb.appendLine("DTEND;VALUE=DATE:$nextDay")
                }
                if (t.resultNote.isNotBlank()) sb.appendLine("DESCRIPTION:${escapeIcs(t.resultNote)}")
                sb.appendLine("STATUS:${if (t.isDone) "COMPLETED" else "CONFIRMED"}")
                sb.appendLine("END:VEVENT")
            }
        sb.appendLine("END:VCALENDAR")
        return sb.toString()
    }

    private fun escapeIcs(text: String): String =
        text.replace("\\", "\\\\").replace("\n", "\\n").replace(",", "\\,").replace(";", "\\;")

    fun buildHtml(lang: String, data: AppData, startIso: String, endIso: String, title: String): String {
        val dir = if (Loc.isRtl(lang)) "rtl" else "ltr"
        val md = buildMarkdown(lang, data, startIso, endIso, title)
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .lines()
            .joinToString("\n") { line ->
                when {
                    line.startsWith("# ") -> "<h1>${line.drop(2)}</h1>"
                    line.startsWith("## ") -> "<h2>${line.drop(3)}</h2>"
                    line.startsWith("### ") -> "<h3>${line.drop(4)}</h3>"
                    line == "---" -> "<hr/>"
                    line.startsWith("- ") -> "<div class='li'>• ${line.drop(2)}</div>"
                    line.startsWith("  - ") -> "<div class='sub'>◦ ${line.drop(4)}</div>"
                    line.startsWith("  &gt; ") -> "<blockquote>${line.drop(7)}</blockquote>"
                    line.isBlank() -> ""
                    else -> "<p>$line</p>"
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
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                val pm = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                val adapter = webView.createPrintDocumentAdapter(jobName)
                pm.print(jobName, adapter, PrintAttributes.Builder().build())
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }
}

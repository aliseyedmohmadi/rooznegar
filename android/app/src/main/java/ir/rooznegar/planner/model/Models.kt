package ir.rooznegar.planner.model

import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import java.util.UUID

fun newId(prefix: String): String = "$prefix-${UUID.randomUUID().toString().take(8)}"

data class CategoryItem(
    val id: String = newId("cat"),
    val name: String = "",
    val color: String = "#C26D4A",
    val sortOrder: Int = 0,
    val createdAt: String = ""
)

data class SubtaskItem(
    val id: String = newId("sub"),
    val title: String = "",
    val isDone: Boolean = false
)

data class TaskItem(
    val id: String = newId("task"),
    val date: String = Jalali.todayIso(),
    val type: String = "free", // "hourly" | "free"
    val startTime: String? = null,
    val endTime: String? = null,
    val title: String = "",
    val isDone: Boolean = false,
    val categoryId: String? = null,
    val resultNote: String = "",
    val priority: String = "medium", // "high" | "medium" | "low"
    val isStarred: Boolean = false,
    val estimatedMinutes: Int? = null,
    val actualSeconds: Int = 0,
    val goalId: String? = null,
    val recurrenceId: String? = null,
    val carriedToDate: String? = null,
    val carriedToTaskId: String? = null,
    val subtasks: List<SubtaskItem> = emptyList(),
    val sortOrder: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = ""
)

data class RecurrenceRule(
    val id: String = newId("rec"),
    val title: String = "",
    val type: String = "free",
    val startTime: String? = null,
    val endTime: String? = null,
    val categoryId: String? = null,
    val priority: String = "medium",
    val estimatedMinutes: Int? = null,
    val goalId: String? = null,
    val daysOfWeek: List<Int> = emptyList(), // 0=Sat .. 6=Fri; empty => every day
    val startDate: String = "",
    val isActive: Boolean = true,
    val excludedDates: List<String> = emptyList(),
    val createdAt: String = ""
)

data class HabitItem(
    val id: String = newId("hab"),
    val title: String = "",
    val color: String = "#0D9488",
    val sortOrder: Int = 0,
    val createdAt: String = ""
)

data class GoalItem(
    val id: String = newId("goal"),
    val title: String = "",
    val scope: String = "week", // "week" | "month"
    val periodKey: String = "",
    val color: String = "#7C3AED",
    val note: String = "",
    val isArchived: Boolean = false,
    val createdAt: String = ""
)

data class InboxItem(
    val id: String = newId("inb"),
    val title: String = "",
    val categoryId: String? = null,
    val priority: String = "medium",
    val note: String = "",
    val subtasks: List<SubtaskItem> = emptyList(),
    val createdAt: String = "",
    val updatedAt: String = ""
)

data class TemplateTaskItem(
    val id: String = newId("tt"),
    val title: String = "",
    val type: String = "free", // "hourly" | "free"
    val startTime: String? = null,
    val endTime: String? = null,
    val categoryId: String? = null,
    val priority: String = "medium",
    val estimatedMinutes: Int? = null
)

data class DayTemplate(
    val id: String = newId("tpl"),
    val name: String = "",
    val items: List<TemplateTaskItem> = emptyList(),
    val createdAt: String = ""
)

data class DailyReportItem(
    val date: String = "",
    val content: String = "",
    val updatedAt: String = ""
)

data class AppData(
    val schemaVersion: Int = 3,
    val app: String = "rooznegar",
    val updatedAt: String = "",
    val categories: List<CategoryItem> = emptyList(),
    val tasks: List<TaskItem> = emptyList(),
    val inboxItems: List<InboxItem> = emptyList(),
    val recurrenceRules: List<RecurrenceRule> = emptyList(),
    val habits: List<HabitItem> = emptyList(),
    val habitLogs: Map<String, List<String>> = emptyMap(),
    val goals: List<GoalItem> = emptyList(),
    val dayTemplates: List<DayTemplate> = emptyList(),
    val dailyReports: Map<String, DailyReportItem> = emptyMap(),
    val settings: Map<String, String> = emptyMap()
) {
    fun getSetting(key: String, fallback: String): String = settings[key] ?: fallback

    fun getIntSetting(key: String, fallback: Int, min: Int, max: Int): Int {
        val v = settings[key]?.trim()?.toIntOrNull() ?: return fallback
        return v.coerceIn(min, max)
    }

    fun withSetting(key: String, value: String): AppData =
        copy(settings = settings.toMutableMap().apply { put(key, value) })

    fun withSettings(pairs: Map<String, String>): AppData =
        copy(settings = settings.toMutableMap().apply { putAll(pairs) })
}

object HabitHelper {
    fun isDoneOnDate(logs: Map<String, List<String>>, habitId: String, isoDate: String): Boolean =
        logs[isoDate]?.contains(habitId) == true

    fun toggle(logs: Map<String, List<String>>, habitId: String, isoDate: String): Map<String, List<String>> {
        val next = logs.toMutableMap()
        val list = next[isoDate]?.toMutableList() ?: mutableListOf()
        if (list.contains(habitId)) {
            list.removeAll { it == habitId }
            if (list.isEmpty()) next.remove(isoDate) else next[isoDate] = list
        } else {
            list.add(habitId)
            next[isoDate] = list
        }
        return next
    }

    fun currentStreak(logs: Map<String, List<String>>, habitId: String, asOfIso: String): Int {
        var cursor = asOfIso
        if (!isDoneOnDate(logs, habitId, cursor)) {
            cursor = Jalali.addDaysIso(cursor, -1)
            if (!isDoneOnDate(logs, habitId, cursor)) return 0
        }
        var streak = 0
        while (isDoneOnDate(logs, habitId, cursor) && streak < 3650) {
            streak++
            cursor = Jalali.addDaysIso(cursor, -1)
        }
        return streak
    }

    fun bestStreak(logs: Map<String, List<String>>, habitId: String): Int {
        val doneDates = logs.entries
            .filter { it.value.contains(habitId) && Jalali.isValidIsoDate(it.key) }
            .map { it.key }
            .sorted()
        if (doneDates.isEmpty()) return 0
        var best = 1
        var cur = 1
        for (i in 1 until doneDates.size) {
            if (Jalali.addDaysIso(doneDates[i - 1], 1) == doneDates[i]) {
                cur++
                if (cur > best) best = cur
            } else {
                cur = 1
            }
        }
        return best
    }
}

object PeriodHelper {
    fun ruleMatchesDate(rule: RecurrenceRule, isoDate: String): Boolean {
        if (!rule.isActive) return false
        if (rule.startDate.isNotBlank() && isoDate < rule.startDate) return false
        if (rule.excludedDates.contains(isoDate)) return false
        if (rule.daysOfWeek.isEmpty() || rule.daysOfWeek.distinct().size >= 7) return true
        return rule.daysOfWeek.contains(Jalali.getIranianWeekday(isoDate))
    }

    fun formatRecurrenceDays(lang: String, rule: RecurrenceRule): String {
        if (rule.daysOfWeek.isEmpty() || rule.daysOfWeek.distinct().size >= 7) {
            return Loc.t(lang, "هر روز", "Every day")
        }
        val isRtl = Loc.isRtl(lang)
        val sorted = rule.daysOfWeek.distinct().sorted().filter { it in 0..6 }
        return sorted.joinToString(if (isRtl) "، " else ", ") {
            if (isRtl) Jalali.weekdayFull[it] else Jalali.weekdayShortEn[it]
        }
    }

    fun formatGoalPeriod(lang: String, goal: GoalItem): String {
        val isRtl = Loc.isRtl(lang)
        if (goal.scope == "month" && goal.periodKey.isNotBlank()) {
            val parts = goal.periodKey.split("-")
            if (parts.size == 2) {
                val jy = parts[0].toIntOrNull()
                val jm = parts[1].toIntOrNull()
                if (jy != null && jm != null && jm in 1..12) {
                    return Loc.t(lang, "ماه ", "Month: ") + Jalali.formatMonthTitle(jy, jm, isRtl)
                }
            }
        }
        if (Jalali.isValidIsoDate(goal.periodKey)) {
            val endIso = Jalali.addDaysIso(goal.periodKey, 6)
            val js = Jalali.isoToJalali(goal.periodKey)
            val je = Jalali.isoToJalali(endIso)
            return if (js.month == je.month) {
                if (isRtl) "هفته ${Jalali.toPersianDigits(js.day)} تا ${Jalali.toPersianDigits(je.day)} ${Jalali.monthNames[js.month - 1]}"
                else "Week ${js.day}–${je.day} ${Jalali.monthNamesEn[js.month - 1]}"
            } else {
                if (isRtl) "هفته ${Jalali.formatShort(goal.periodKey, true)} تا ${Jalali.toPersianDigits(je.day)} ${Jalali.monthNames[je.month - 1]}"
                else "Week ${js.day} ${Jalali.monthNamesEn[js.month - 1]} – ${je.day} ${Jalali.monthNamesEn[je.month - 1]}"
            }
        }
        return if (goal.scope == "month") Loc.t(lang, "ماهانه", "Monthly") else Loc.t(lang, "هفتگی", "Weekly")
    }

    fun ensureRecurringTasksForDate(data: AppData, isoDate: String, nowIso: String): AppData {
        if (data.recurrenceRules.isEmpty()) return data
        val existingRuleIds = data.tasks
            .filter { it.date == isoDate && !it.recurrenceId.isNullOrBlank() }
            .mapNotNull { it.recurrenceId }
            .toSet()
        val existingIds = data.tasks.map { it.id }.toSet()
        val added = mutableListOf<TaskItem>()
        for (rule in data.recurrenceRules) {
            if (!ruleMatchesDate(rule, isoDate)) continue
            if (existingRuleIds.contains(rule.id)) continue
            val detId = "task-rec-${rule.id}-$isoDate"
            if (existingIds.contains(detId)) continue
            added.add(
                TaskItem(
                    id = detId,
                    date = isoDate,
                    type = rule.type,
                    startTime = rule.startTime,
                    endTime = rule.endTime,
                    title = rule.title,
                    isDone = false,
                    categoryId = rule.categoryId,
                    priority = rule.priority,
                    estimatedMinutes = rule.estimatedMinutes,
                    goalId = rule.goalId,
                    recurrenceId = rule.id,
                    sortOrder = data.tasks.size + added.size,
                    createdAt = nowIso,
                    updatedAt = nowIso
                )
            )
        }
        return if (added.isEmpty()) data else data.copy(tasks = data.tasks + added)
    }
}

object FormatHelper {
    fun normalizeTimeHHmm(raw: String): String? {
        val clean = Jalali.normalizeDigits(raw).trim()
        val m = Regex("^(\\d{1,2}):(\\d{2})$").matchEntire(clean) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || min !in 0..59) return null
        return String.format(java.util.Locale.US, "%02d:%02d", h, min)
    }

    fun parseTimeMinutes(value: String?): Int? {
        val norm = normalizeTimeHHmm(value ?: return null) ?: return null
        val p = norm.split(":")
        return p[0].toInt() * 60 + p[1].toInt()
    }

    fun isValidTimeHHmm(value: String?): Boolean {
        if (value.isNullOrBlank()) return false
        val m = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$").matchEntire(value.trim())
        return m != null
    }

    fun effectiveMinutes(task: TaskItem): Int {
        if (task.estimatedMinutes != null && task.estimatedMinutes > 0) {
            return task.estimatedMinutes
        }
        if (task.type == "hourly" && isValidTimeHHmm(task.startTime) && isValidTimeHHmm(task.endTime)) {
            val sp = task.startTime!!.trim().split(":")
            val ep = task.endTime!!.trim().split(":")
            val sm = sp[0].toInt() * 60 + sp[1].toInt()
            val em = ep[0].toInt() * 60 + ep[1].toInt()
            if (em > sm) return em - sm
        }
        return 0
    }

    fun formatClock(totalSeconds: Int): String {
        val s = totalSeconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, sec)
        else String.format(java.util.Locale.US, "%02d:%02d", m, sec)
    }

    fun formatActualShort(lang: String, totalSeconds: Int): String {
        if (totalSeconds <= 0) return Loc.t(lang, "۰ دقیقه", "0m")
        if (totalSeconds < 60) {
            return if (Loc.isRtl(lang)) "${Jalali.toPersianDigits(totalSeconds)} ثانیه" else "${totalSeconds}s"
        }
        return formatMinutes(lang, totalSeconds / 60)
    }

    fun formatMinutes(lang: String, minutes: Int): String {
        if (minutes <= 0) return Loc.t(lang, "۰ دقیقه", "0m")
        val h = minutes / 60
        val m = minutes % 60
        return if (Loc.isRtl(lang)) {
            when {
                h > 0 && m > 0 -> "${Jalali.toPersianDigits(h)}س ${Jalali.toPersianDigits(m)}د"
                h > 0 -> "${Jalali.toPersianDigits(h)} ساعت"
                else -> "${Jalali.toPersianDigits(m)} دقیقه"
            }
        } else {
            when {
                h > 0 && m > 0 -> "${h}h ${m}m"
                h > 0 -> "${h}h"
                else -> "${m}m"
            }
        }
    }

    fun priorityLabel(lang: String, priority: String): String = when (priority) {
        "high" -> Loc.t(lang, "بالا", "High")
        "low" -> Loc.t(lang, "پایین", "Low")
        else -> Loc.t(lang, "متوسط", "Medium")
    }

    fun normalizePersianSearch(text: String): String {
        val sb = StringBuilder(text.length)
        for (c in text) {
            when (c) {
                'ي' -> sb.append('ی')
                'ك' -> sb.append('ک')
                'ة', 'ۀ' -> sb.append('ه')
                '\u200C' -> sb.append(' ')
                in '۰'..'۹' -> sb.append('0' + (c - '۰'))
                in '٠'..'٩' -> sb.append('0' + (c - '٠'))
                else -> sb.append(c.lowercaseChar())
            }
        }
        return sb.toString().trim().replace(Regex("\\s+"), " ")
    }
}

val CategoryPaletteColors = listOf(
    "#C26D4A", "#3F6EA6", "#4C8B6D", "#7C3AED",
    "#D97706", "#DC4C64", "#0891B2", "#65A30D",
    "#BE185D", "#0F766E", "#4F46E5", "#475569"
)

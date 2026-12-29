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
    val daysOfWeek: List<Int> = emptyList(),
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
    val dailyReports: Map<String, DailyReportItem> = emptyMap(),
    val settings: Map<String, String> = emptyMap()
) {
    fun getSetting(key: String, fallback: String): String = settings[key] ?: fallback

    fun withSetting(key: String, value: String): AppData =
        copy(settings = settings.toMutableMap().apply { put(key, value) })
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

object FormatHelper {
    fun formatClock(totalSeconds: Int): String {
        val s = totalSeconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, sec)
        else String.format("%02d:%02d", m, sec)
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
}

val CategoryPaletteColors = listOf(
    "#C26D4A", "#3F6EA6", "#4C8B6D", "#7C3AED",
    "#D97706", "#DC4C64", "#0891B2", "#65A30D",
    "#BE185D", "#0F766E", "#4F46E5", "#475569"
)

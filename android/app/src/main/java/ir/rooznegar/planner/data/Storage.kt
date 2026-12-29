package ir.rooznegar.planner.data

import android.content.Context
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.model.AppData
import ir.rooznegar.planner.model.CategoryItem
import ir.rooznegar.planner.model.DailyReportItem
import ir.rooznegar.planner.model.DayTemplate
import ir.rooznegar.planner.model.GoalItem
import ir.rooznegar.planner.model.HabitItem
import ir.rooznegar.planner.model.InboxItem
import ir.rooznegar.planner.model.RecurrenceRule
import ir.rooznegar.planner.model.SubtaskItem
import ir.rooznegar.planner.model.TaskItem
import ir.rooznegar.planner.model.TemplateTaskItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object Storage {
    private const val FILE_NAME = "planner.json"
    private const val BACKUP_NAME = "planner.json.bak"
    private const val AUTO_BACKUP_DIR = "auto-backups"
    private const val MAX_AUTO_BACKUPS = 14

    fun nowIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    fun defaultData(): AppData {
        val ts = nowIso()
        return AppData(
            schemaVersion = 3,
            app = "rooznegar",
            updatedAt = ts,
            categories = listOf(
                CategoryItem(id = "cat-design", name = "طراحی", color = "#C26D4A", sortOrder = 0, createdAt = ts),
                CategoryItem(id = "cat-uni", name = "دانشگاه", color = "#3F6EA6", sortOrder = 1, createdAt = ts),
                CategoryItem(id = "cat-personal", name = "شخصی", color = "#4C8B6D", sortOrder = 2, createdAt = ts)
            ),
            settings = mapOf(
                "theme" to "paper",
                "language" to "fa",
                "daily_capacity_minutes" to "480",
                "pomodoro_focus_minutes" to "25",
                "pomodoro_short_break_minutes" to "5",
                "pomodoro_long_break_minutes" to "15",
                "reminders_enabled" to "1",
                "reminder_lead_minutes" to "10",
                "app_lock_enabled" to "0",
                "auto_backup_enabled" to "1",
                "widget_theme_mode" to "match",
                "widget_filter" to "today_overdue",
                "widget_opacity" to "0.92"
            )
        )
    }

    fun load(context: Context): AppData {
        val mainFile = File(context.filesDir, FILE_NAME)
        val bakFile = File(context.filesDir, BACKUP_NAME)
        if (mainFile.exists()) {
            try {
                return deserialize(mainFile.readText(Charsets.UTF_8))
            } catch (_: Exception) {
            }
        }
        if (bakFile.exists()) {
            try {
                return deserialize(bakFile.readText(Charsets.UTF_8))
            } catch (_: Exception) {
            }
        }
        val fresh = defaultData()
        save(context, fresh)
        return fresh
    }

    fun save(context: Context, data: AppData, preserveUpdatedAt: Boolean = false) {
        val mainFile = File(context.filesDir, FILE_NAME)
        val bakFile = File(context.filesDir, BACKUP_NAME)
        val tmpFile = File(context.filesDir, "$FILE_NAME.tmp")
        val stamp = if (preserveUpdatedAt && data.updatedAt.isNotBlank()) data.updatedAt else nowIso()
        val json = serialize(data.copy(updatedAt = stamp))
        tmpFile.writeText(json, Charsets.UTF_8)
        if (mainFile.exists()) {
            try {
                mainFile.copyTo(bakFile, overwrite = true)
            } catch (_: Exception) {
            }
        }
        if (!tmpFile.renameTo(mainFile)) {
            mainFile.writeText(json, Charsets.UTF_8)
            tmpFile.delete()
        }
    }

    fun listAutoBackups(context: Context): List<File> {
        val dir = File(context.filesDir, AUTO_BACKUP_DIR)
        if (!dir.exists()) return emptyList()
        return (dir.listFiles { f -> f.name.startsWith("rooznegar-auto-") && f.name.endsWith(".json") } ?: emptyArray())
            .sortedByDescending { it.name }
    }

    fun runAutoBackup(context: Context, data: AppData, forceNow: Boolean): Pair<AppData, File?> {
        if (!forceNow && data.getSetting("auto_backup_enabled", "1") != "1") return data to null
        val today = Jalali.todayIso()
        if (!forceNow && data.getSetting("last_auto_backup_date", "") == today) return data to null
        val dir = File(context.filesDir, AUTO_BACKUP_DIR)
        if (!dir.exists()) dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date())
        val out = File(dir, "rooznegar-auto-$stamp.json")
        out.writeText(serialize(data), Charsets.UTF_8)
        val all = listAutoBackups(context)
        for (i in MAX_AUTO_BACKUPS until all.size) {
            try { all[i].delete() } catch (_: Exception) {}
        }
        val next = data.withSettings(
            mapOf(
                "last_auto_backup_date" to today,
                "last_auto_backup_at" to nowIso()
            )
        )
        save(context, next)
        return next to out
    }

    fun serialize(data: AppData): String {
        val root = JSONObject()
        root.put("schemaVersion", data.schemaVersion)
        root.put("app", data.app)
        root.put("updatedAt", data.updatedAt.ifBlank { nowIso() })

        root.put("categories", JSONArray().apply {
            data.categories.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("color", c.color)
                    put("sortOrder", c.sortOrder)
                    put("createdAt", c.createdAt)
                })
            }
        })

        root.put("tasks", JSONArray().apply {
            data.tasks.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("date", t.date)
                    put("type", t.type)
                    put("startTime", t.startTime ?: JSONObject.NULL)
                    put("endTime", t.endTime ?: JSONObject.NULL)
                    put("title", t.title)
                    put("isDone", t.isDone)
                    put("categoryId", t.categoryId ?: JSONObject.NULL)
                    put("resultNote", t.resultNote)
                    put("priority", t.priority)
                    put("isStarred", t.isStarred)
                    put("estimatedMinutes", t.estimatedMinutes ?: JSONObject.NULL)
                    put("actualSeconds", t.actualSeconds)
                    put("goalId", t.goalId ?: JSONObject.NULL)
                    put("recurrenceId", t.recurrenceId ?: JSONObject.NULL)
                    put("subtasks", serializeSubtasks(t.subtasks))
                    put("sortOrder", t.sortOrder)
                    put("createdAt", t.createdAt)
                    put("updatedAt", t.updatedAt)
                })
            }
        })

        root.put("inboxItems", JSONArray().apply {
            data.inboxItems.forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("categoryId", item.categoryId ?: JSONObject.NULL)
                    put("priority", item.priority)
                    put("note", item.note)
                    put("subtasks", serializeSubtasks(item.subtasks))
                    put("createdAt", item.createdAt)
                    put("updatedAt", item.updatedAt)
                })
            }
        })

        root.put("recurrenceRules", JSONArray().apply {
            data.recurrenceRules.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("type", r.type)
                    put("startTime", r.startTime ?: JSONObject.NULL)
                    put("endTime", r.endTime ?: JSONObject.NULL)
                    put("categoryId", r.categoryId ?: JSONObject.NULL)
                    put("priority", r.priority)
                    put("estimatedMinutes", r.estimatedMinutes ?: JSONObject.NULL)
                    put("goalId", r.goalId ?: JSONObject.NULL)
                    put("daysOfWeek", JSONArray(r.daysOfWeek))
                    put("startDate", r.startDate)
                    put("isActive", r.isActive)
                    put("excludedDates", JSONArray(r.excludedDates))
                    put("createdAt", r.createdAt)
                })
            }
        })

        root.put("habits", JSONArray().apply {
            data.habits.forEach { h ->
                put(JSONObject().apply {
                    put("id", h.id)
                    put("title", h.title)
                    put("color", h.color)
                    put("sortOrder", h.sortOrder)
                    put("createdAt", h.createdAt)
                })
            }
        })

        root.put("habitLogs", JSONObject().apply {
            data.habitLogs.forEach { (date, ids) ->
                put(date, JSONArray(ids))
            }
        })

        root.put("goals", JSONArray().apply {
            data.goals.forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id)
                    put("title", g.title)
                    put("scope", g.scope)
                    put("periodKey", g.periodKey)
                    put("color", g.color)
                    put("note", g.note)
                    put("isArchived", g.isArchived)
                    put("createdAt", g.createdAt)
                })
            }
        })

        root.put("dayTemplates", JSONArray().apply {
            data.dayTemplates.forEach { tpl ->
                put(JSONObject().apply {
                    put("id", tpl.id)
                    put("name", tpl.name)
                    put("createdAt", tpl.createdAt)
                    put("items", JSONArray().apply {
                        tpl.items.forEach { it ->
                            put(JSONObject().apply {
                                put("id", it.id)
                                put("title", it.title)
                                put("type", it.type)
                                put("startTime", it.startTime ?: JSONObject.NULL)
                                put("endTime", it.endTime ?: JSONObject.NULL)
                                put("categoryId", it.categoryId ?: JSONObject.NULL)
                                put("priority", it.priority)
                                put("estimatedMinutes", it.estimatedMinutes ?: JSONObject.NULL)
                            })
                        }
                    })
                })
            }
        })

        root.put("dailyReports", JSONObject().apply {
            data.dailyReports.forEach { (date, rep) ->
                put(date, JSONObject().apply {
                    put("date", rep.date.ifBlank { date })
                    put("content", rep.content)
                    put("updatedAt", rep.updatedAt)
                })
            }
        })

        root.put("settings", JSONObject().apply {
            data.settings.forEach { (k, v) -> put(k, v) }
        })

        return root.toString(2)
    }

    private fun serializeSubtasks(list: List<SubtaskItem>): JSONArray = JSONArray().apply {
        list.forEach { s ->
            put(JSONObject().apply {
                put("id", s.id)
                put("title", s.title)
                put("isDone", s.isDone)
            })
        }
    }

    private fun parseSubtasks(arr: JSONArray?): List<SubtaskItem> {
        if (arr == null) return emptyList()
        val out = mutableListOf<SubtaskItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(SubtaskItem(o.optString("id"), o.optString("title"), o.optBoolean("isDone", false)))
        }
        return out
    }

    fun deserialize(raw: String): AppData {
        val root = JSONObject(raw)

        val categories = mutableListOf<CategoryItem>()
        root.optJSONArray("categories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                categories.add(
                    CategoryItem(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        color = o.optString("color", "#C26D4A"),
                        sortOrder = o.optInt("sortOrder", i),
                        createdAt = o.optString("createdAt")
                    )
                )
            }
        }

        val tasks = mutableListOf<TaskItem>()
        root.optJSONArray("tasks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                tasks.add(
                    TaskItem(
                        id = o.optString("id"),
                        date = o.optString("date"),
                        type = o.optString("type", "free"),
                        startTime = o.optStringOrNull("startTime"),
                        endTime = o.optStringOrNull("endTime"),
                        title = o.optString("title"),
                        isDone = o.optBoolean("isDone", false),
                        categoryId = o.optStringOrNull("categoryId"),
                        resultNote = o.optString("resultNote"),
                        priority = o.optString("priority", "medium"),
                        isStarred = o.optBoolean("isStarred", false),
                        estimatedMinutes = o.optIntOrNull("estimatedMinutes"),
                        actualSeconds = o.optInt("actualSeconds", 0),
                        goalId = o.optStringOrNull("goalId"),
                        recurrenceId = o.optStringOrNull("recurrenceId"),
                        subtasks = parseSubtasks(o.optJSONArray("subtasks")),
                        sortOrder = o.optInt("sortOrder", i),
                        createdAt = o.optString("createdAt"),
                        updatedAt = o.optString("updatedAt")
                    )
                )
            }
        }

        val inboxItems = mutableListOf<InboxItem>()
        root.optJSONArray("inboxItems")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                inboxItems.add(
                    InboxItem(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        categoryId = o.optStringOrNull("categoryId"),
                        priority = o.optString("priority", "medium"),
                        note = o.optString("note"),
                        subtasks = parseSubtasks(o.optJSONArray("subtasks")),
                        createdAt = o.optString("createdAt"),
                        updatedAt = o.optString("updatedAt")
                    )
                )
            }
        }

        val recurrenceRules = mutableListOf<RecurrenceRule>()
        root.optJSONArray("recurrenceRules")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val dows = mutableListOf<Int>()
                o.optJSONArray("daysOfWeek")?.let { da ->
                    for (j in 0 until da.length()) dows.add(da.optInt(j))
                }
                val excl = mutableListOf<String>()
                o.optJSONArray("excludedDates")?.let { ea ->
                    for (j in 0 until ea.length()) excl.add(ea.optString(j))
                }
                recurrenceRules.add(
                    RecurrenceRule(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        type = o.optString("type", "free"),
                        startTime = o.optStringOrNull("startTime"),
                        endTime = o.optStringOrNull("endTime"),
                        categoryId = o.optStringOrNull("categoryId"),
                        priority = o.optString("priority", "medium"),
                        estimatedMinutes = o.optIntOrNull("estimatedMinutes"),
                        goalId = o.optStringOrNull("goalId"),
                        daysOfWeek = dows,
                        startDate = o.optString("startDate"),
                        isActive = o.optBoolean("isActive", true),
                        excludedDates = excl,
                        createdAt = o.optString("createdAt")
                    )
                )
            }
        }

        val habits = mutableListOf<HabitItem>()
        root.optJSONArray("habits")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                habits.add(
                    HabitItem(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        color = o.optString("color", "#0D9488"),
                        sortOrder = o.optInt("sortOrder", i),
                        createdAt = o.optString("createdAt")
                    )
                )
            }
        }

        val habitLogs = mutableMapOf<String, List<String>>()
        root.optJSONObject("habitLogs")?.let { obj ->
            obj.keys().forEach { date ->
                val arr = obj.optJSONArray(date)
                val ids = mutableListOf<String>()
                if (arr != null) {
                    for (i in 0 until arr.length()) ids.add(arr.optString(i))
                }
                if (ids.isNotEmpty()) habitLogs[date] = ids
            }
        }

        val goals = mutableListOf<GoalItem>()
        root.optJSONArray("goals")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                goals.add(
                    GoalItem(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        scope = o.optString("scope", "week"),
                        periodKey = o.optString("periodKey"),
                        color = o.optString("color", "#7C3AED"),
                        note = o.optString("note"),
                        isArchived = o.optBoolean("isArchived", false),
                        createdAt = o.optString("createdAt")
                    )
                )
            }
        }

        val dayTemplates = mutableListOf<DayTemplate>()
        root.optJSONArray("dayTemplates")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val items = mutableListOf<TemplateTaskItem>()
                o.optJSONArray("items")?.let { ia ->
                    for (j in 0 until ia.length()) {
                        val io = ia.optJSONObject(j) ?: continue
                        items.add(
                            TemplateTaskItem(
                                id = io.optString("id"),
                                title = io.optString("title"),
                                type = io.optString("type", "free"),
                                startTime = io.optStringOrNull("startTime"),
                                endTime = io.optStringOrNull("endTime"),
                                categoryId = io.optStringOrNull("categoryId"),
                                priority = io.optString("priority", "medium"),
                                estimatedMinutes = io.optIntOrNull("estimatedMinutes")
                            )
                        )
                    }
                }
                dayTemplates.add(
                    DayTemplate(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        items = items,
                        createdAt = o.optString("createdAt")
                    )
                )
            }
        }

        val dailyReports = mutableMapOf<String, DailyReportItem>()
        root.optJSONObject("dailyReports")?.let { obj ->
            obj.keys().forEach { date ->
                val o = obj.optJSONObject(date)
                if (o != null) {
                    dailyReports[date] = DailyReportItem(
                        date = o.optString("date", date),
                        content = o.optString("content"),
                        updatedAt = o.optString("updatedAt")
                    )
                }
            }
        }

        val settings = mutableMapOf<String, String>()
        root.optJSONObject("settings")?.let { obj ->
            obj.keys().forEach { key -> settings[key] = obj.optString(key) }
        }

        return AppData(
            schemaVersion = root.optInt("schemaVersion", 3),
            app = root.optString("app", "rooznegar"),
            updatedAt = root.optString("updatedAt"),
            categories = categories,
            tasks = tasks,
            inboxItems = inboxItems,
            recurrenceRules = recurrenceRules,
            habits = habits,
            habitLogs = habitLogs,
            goals = goals,
            dayTemplates = dayTemplates,
            dailyReports = dailyReports,
            settings = settings
        )
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key)
}

package ir.rooznegar.planner.data

import android.content.Context
import ir.rooznegar.planner.model.AppData
import ir.rooznegar.planner.model.CategoryItem
import ir.rooznegar.planner.model.DailyReportItem
import ir.rooznegar.planner.model.GoalItem
import ir.rooznegar.planner.model.HabitItem
import ir.rooznegar.planner.model.InboxItem
import ir.rooznegar.planner.model.RecurrenceRule
import ir.rooznegar.planner.model.SubtaskItem
import ir.rooznegar.planner.model.TaskItem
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
                "pomodoro_long_break_minutes" to "15"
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
                // fallback to backup below
            }
        }
        if (bakFile.exists()) {
            try {
                return deserialize(bakFile.readText(Charsets.UTF_8))
            } catch (_: Exception) {
                // fallback to default
            }
        }
        val fresh = defaultData()
        save(context, fresh)
        return fresh
    }

    fun save(context: Context, data: AppData) {
        val mainFile = File(context.filesDir, FILE_NAME)
        val bakFile = File(context.filesDir, BACKUP_NAME)
        val tmpFile = File(context.filesDir, "$FILE_NAME.tmp")
        val json = serialize(data.copy(updatedAt = nowIso()))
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
            out.add(
                SubtaskItem(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    isDone = o.optBoolean("isDone", false)
                )
            )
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
                        estimatedMinutes = if (o.has("estimatedMinutes") && !o.isNull("estimatedMinutes")) o.optInt("estimatedMinutes") else null,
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
                    for (i in 0 until arr.length()) {
                        ids.add(arr.optString(i))
                    }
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
            obj.keys().forEach { key ->
                settings[key] = obj.optString(key)
            }
        }

        return AppData(
            schemaVersion = root.optInt("schemaVersion", 3),
            app = root.optString("app", "rooznegar"),
            updatedAt = root.optString("updatedAt"),
            categories = categories,
            tasks = tasks,
            inboxItems = inboxItems,
            habits = habits,
            habitLogs = habitLogs,
            goals = goals,
            dailyReports = dailyReports,
            settings = settings
        )
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotBlank() }
}

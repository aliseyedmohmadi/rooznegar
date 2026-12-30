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
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

object Storage {
    const val SUPPORTED_SCHEMA_VERSION = 3
    private const val FILE_NAME = "planner.json"
    private const val BACKUP_NAME = "planner.json.bak"
    private const val AUTO_BACKUP_DIR = "auto-backups"
    private const val MAX_AUTO_BACKUPS = 14
    private val ioLock = Any()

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
                "widget_opacity" to "0.92",
                "widget_show_completed" to "1",
                "widget_show_meta" to "1",
                "widget_show_filter_bar" to "1",
                "widget_auto_refresh_minutes" to "30"
            )
        )
    }

    private fun writeFileAtomic(target: File, content: String) {
        val dir = target.parentFile ?: throw IllegalStateException("Missing parent directory for ${target.path}")
        if (!dir.exists()) dir.mkdirs()
        val tmp = File.createTempFile("rz-", ".tmp", dir)
        try {
            FileOutputStream(tmp).use { fos ->
                fos.write(content.toByteArray(Charsets.UTF_8))
                fos.flush()
                fos.fd.sync()
            }
            if (!tmp.renameTo(target)) {
                // Fallback for filesystems that disallow rename over existing file
                val backupCopy = if (target.exists()) File.createTempFile("rz-old-", ".tmp", dir) else null
                try {
                    if (backupCopy != null) {
                        if (!target.renameTo(backupCopy)) {
                            throw java.io.IOException("Atomic replace failed for ${target.name}")
                        }
                    }
                    if (!tmp.renameTo(target)) {
                        backupCopy?.renameTo(target)
                        throw java.io.IOException("Atomic rename failed for ${target.name}")
                    }
                    backupCopy?.delete()
                } finally {
                    if (backupCopy != null && backupCopy.exists() && target.exists()) backupCopy.delete()
                }
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    private fun isValidJsonObject(file: File): Boolean {
        return try {
            val raw = file.readText(Charsets.UTF_8)
            raw.isNotBlank() && JSONObject(raw).opt("tasks") is JSONArray
        } catch (_: Exception) {
            false
        }
    }

    private fun utcStamp(): String {
        val sdf = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    fun createSafetyBackup(context: Context, prefix: String = "pre-import"): File? = synchronized(ioLock) {
        val mainFile = File(context.filesDir, FILE_NAME)
        if (!mainFile.exists()) return null
        return try {
            val out = File(context.filesDir, "planner.$prefix-${utcStamp()}.json")
            writeFileAtomic(out, mainFile.readText(Charsets.UTF_8))
            out
        } catch (_: Exception) {
            null
        }
    }

    fun load(context: Context): AppData = synchronized(ioLock) {
        val mainFile = File(context.filesDir, FILE_NAME)
        val bakFile = File(context.filesDir, BACKUP_NAME)
        val mainExists = mainFile.exists()
        val bakExists = bakFile.exists()
        if (mainExists) {
            try {
                val raw = mainFile.readText(Charsets.UTF_8)
                if (raw.isNotBlank()) return deserialize(raw, strictSchema = false)
            } catch (_: Exception) {
            }
            // Quarantine corrupt main file before backup recovery so forensic copy is never lost
            try {
                val corruptCopy = File(context.filesDir, "planner.corrupt-${utcStamp()}.json")
                writeFileAtomic(corruptCopy, mainFile.readText(Charsets.UTF_8))
            } catch (_: Exception) {
            }
        }
        if (bakExists) {
            try {
                val raw = bakFile.readText(Charsets.UTF_8)
                if (raw.isNotBlank()) {
                    val recovered = deserialize(raw, strictSchema = false)
                    writeFileAtomic(mainFile, serialize(recovered))
                    return recovered
                }
            } catch (_: Exception) {
            }
        }
        val fresh = defaultData()
        // Never overwrite existing corrupt/unreadable planner.json or .bak with empty default data
        if (!mainExists && !bakExists) {
            save(context, fresh)
        }
        return fresh
    }

    fun save(context: Context, data: AppData, preserveUpdatedAt: Boolean = false) = synchronized(ioLock) {
        val mainFile = File(context.filesDir, FILE_NAME)
        val bakFile = File(context.filesDir, BACKUP_NAME)
        val stamp = if (preserveUpdatedAt && data.updatedAt.isNotBlank()) data.updatedAt else nowIso()
        val json = serialize(data.copy(updatedAt = stamp))
        if (mainFile.exists() && isValidJsonObject(mainFile)) {
            try {
                writeFileAtomic(bakFile, mainFile.readText(Charsets.UTF_8))
            } catch (_: Exception) {
            }
        }
        writeFileAtomic(mainFile, json)
    }

    fun listAutoBackups(context: Context): List<File> = synchronized(ioLock) {
        val dir = File(context.filesDir, AUTO_BACKUP_DIR)
        if (!dir.exists()) return emptyList()
        return (dir.listFiles { f -> f.name.startsWith("rooznegar-auto-") && f.name.endsWith(".json") } ?: emptyArray())
            .sortedByDescending { it.name }
    }

    private val localOnlySettingExact = setOf(
        "auto_backup_dir",
        "last_auto_backup_date",
        "last_auto_backup_at",
        "last_backup_at",
        "minimize_to_tray"
    )
    private val localOnlySettingPrefixes = listOf("cloud_sync_", "app_lock_", "widget_")

    fun isLocalOnlySettingKey(key: String): Boolean =
        key in localOnlySettingExact || localOnlySettingPrefixes.any { key.startsWith(it) }

    fun stripLocalOnlySettings(settings: Map<String, String>): Map<String, String> =
        settings.filterKeys { !isLocalOnlySettingKey(it) }

    fun preserveLocalOnlySettings(local: AppData, incoming: AppData): AppData {
        val merged = stripLocalOnlySettings(incoming.settings).toMutableMap()
        local.settings.forEach { (k, v) ->
            if (isLocalOnlySettingKey(k)) merged[k] = v
        }
        return incoming.copy(settings = merged)
    }

    fun runAutoBackup(context: Context, data: AppData, forceNow: Boolean): Pair<AppData, File?> = synchronized(ioLock) {
        if (!forceNow && data.getSetting("auto_backup_enabled", "1") != "1") return data to null
        val today = Jalali.todayIso()
        if (!forceNow && data.getSetting("last_auto_backup_date", "") == today) return data to null
        val dir = File(context.filesDir, AUTO_BACKUP_DIR)
        if (!dir.exists()) dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date())
        val out = File(dir, "rooznegar-auto-$stamp.json")
        writeFileAtomic(out, serialize(data, stripLocalSecrets = true))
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
        save(context, next, preserveUpdatedAt = true)
        return next to out
    }

    fun serialize(data: AppData, stripLocalSecrets: Boolean = false): String {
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
                    put("carriedToDate", t.carriedToDate ?: JSONObject.NULL)
                    put("carriedToTaskId", t.carriedToTaskId ?: JSONObject.NULL)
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
            val map = if (stripLocalSecrets) stripLocalOnlySettings(data.settings) else data.settings
            map.forEach { (k, v) -> put(k, v) }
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
        val seen = mutableSetOf<String>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val title = o.optStringSafe("title").trim()
            if (title.isEmpty()) continue
            out.add(
                SubtaskItem(
                    id = uniqueId(o.optStringSafe("id"), seen),
                    title = title,
                    isDone = o.optBoolAny("isDone", "is_done", false)
                )
            )
        }
        return out
    }

    fun hasExplicitUpdatedAt(raw: String): Boolean {
        return try {
            val root = JSONObject(raw)
            root.optStringAny("updatedAt", "updated_at").isNotBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun deserialize(raw: String, strictSchema: Boolean = false): AppData {
        val root = JSONObject(raw)
        val schemaVersion = root.optIntAny("schemaVersion", "schema_version", -1)
        val appTag = root.optStringSafe("app")
        val tasksArr = root.optJSONArray("tasks")
        if (strictSchema) {
            require(appTag.equals("rooznegar", ignoreCase = true)) { "Invalid app tag" }
            require(schemaVersion in 1..SUPPORTED_SCHEMA_VERSION) { "Unsupported schemaVersion: $schemaVersion" }
            require(tasksArr != null) { "Missing tasks array" }
        }
        val resolvedSchema = if (schemaVersion in 1..SUPPORTED_SCHEMA_VERSION) schemaVersion else SUPPORTED_SCHEMA_VERSION
        val resolvedUpdatedAt = root.optStringAny("updatedAt", "updated_at")

        val categories = mutableListOf<CategoryItem>()
        val validCatIds = mutableSetOf<String>()
        root.optJSONArray("categories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optStringSafe("name").trim()
                if (name.isEmpty()) continue
                val id = uniqueId(o.optStringSafe("id"), validCatIds)
                val rawColor = o.optStringSafe("color", "#C26D4A")
                val color = if (rawColor.startsWith("#")) rawColor else "#C26D4A"
                categories.add(
                    CategoryItem(
                        id = id,
                        name = name,
                        color = color,
                        sortOrder = o.optIntAny("sortOrder", "sort_order", i),
                        createdAt = o.optStringAny("createdAt", "created_at", resolvedUpdatedAt)
                    )
                )
            }
        }

        val tasks = mutableListOf<TaskItem>()
        val seenTaskIds = mutableSetOf<String>()
        tasksArr?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optStringSafe("title").trim()
                val date = o.optStringSafe("date").trim()
                if (title.isEmpty() || !Jalali.isValidIsoDate(date)) continue
                val id = uniqueId(o.optStringSafe("id"), seenTaskIds)
                val type = if (o.optStringSafe("type") == "hourly") "hourly" else "free"
                val rawCat = o.optStringOrNullAny("categoryId", "category_id")
                val catId = rawCat?.takeIf { validCatIds.contains(it) }
                tasks.add(
                    TaskItem(
                        id = id,
                        date = date,
                        type = type,
                        startTime = if (type == "hourly") o.optStringOrNullAny("startTime", "start_time") else null,
                        endTime = if (type == "hourly") o.optStringOrNullAny("endTime", "end_time") else null,
                        title = title,
                        isDone = o.optBoolAny("isDone", "is_done", false),
                        categoryId = catId,
                        resultNote = o.optStringAny("resultNote", "result_note"),
                        priority = normalizePriority(o.optStringSafe("priority", "medium")),
                        isStarred = o.optBoolAny("isStarred", "is_starred", false),
                        estimatedMinutes = o.optPositiveIntOrNullAny("estimatedMinutes", "estimated_minutes"),
                        actualSeconds = o.optIntAny("actualSeconds", "actual_seconds", 0).coerceAtLeast(0),
                        goalId = o.optStringOrNullAny("goalId", "goal_id"),
                        recurrenceId = o.optStringOrNullAny("recurrenceId", "recurrence_id"),
                        carriedToDate = o.optStringOrNullAny("carriedToDate", "carried_to_date"),
                        carriedToTaskId = o.optStringOrNullAny("carriedToTaskId", "carried_to_task_id"),
                        subtasks = parseSubtasks(o.optJSONArray("subtasks")),
                        sortOrder = o.optIntAny("sortOrder", "sort_order", i),
                        createdAt = o.optStringAny("createdAt", "created_at", resolvedUpdatedAt),
                        updatedAt = o.optStringAny("updatedAt", "updated_at", resolvedUpdatedAt)
                    )
                )
            }
        }

        val inboxItems = mutableListOf<InboxItem>()
        val seenInboxIds = mutableSetOf<String>()
        root.optArrayAny("inboxItems", "inbox_items")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optStringSafe("title").trim()
                if (title.isEmpty()) continue
                val id = uniqueId(o.optStringSafe("id"), seenInboxIds)
                val catId = o.optStringOrNullAny("categoryId", "category_id")?.takeIf { validCatIds.contains(it) }
                inboxItems.add(
                    InboxItem(
                        id = id,
                        title = title,
                        categoryId = catId,
                        priority = normalizePriority(o.optStringSafe("priority", "medium")),
                        note = o.optStringSafe("note"),
                        subtasks = parseSubtasks(o.optJSONArray("subtasks")),
                        createdAt = o.optStringAny("createdAt", "created_at", resolvedUpdatedAt),
                        updatedAt = o.optStringAny("updatedAt", "updated_at", resolvedUpdatedAt)
                    )
                )
            }
        }

        val goals = mutableListOf<GoalItem>()
        val validGoalIds = mutableSetOf<String>()
        root.optJSONArray("goals")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optStringSafe("title").trim()
                if (title.isEmpty()) continue
                val id = uniqueId(o.optStringSafe("id"), validGoalIds)
                goals.add(
                    GoalItem(
                        id = id,
                        title = title,
                        scope = if (o.optStringSafe("scope") == "month") "month" else "week",
                        periodKey = o.optStringAny("periodKey", "period_key"),
                        color = o.optStringSafe("color", "#7C3AED"),
                        note = o.optStringSafe("note"),
                        isArchived = o.optBoolAny("isArchived", "is_archived", false),
                        createdAt = o.optStringAny("createdAt", "created_at", resolvedUpdatedAt)
                    )
                )
            }
        }
        val cleanTasks = tasks.map { t ->
            if (!t.goalId.isNullOrBlank() && !validGoalIds.contains(t.goalId)) t.copy(goalId = null) else t
        }

        val recurrenceRules = mutableListOf<RecurrenceRule>()
        val seenRuleIds = mutableSetOf<String>()
        root.optArrayAny("recurrenceRules", "recurrence_rules")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optStringSafe("title").trim()
                if (title.isEmpty()) continue
                val id = uniqueId(o.optStringSafe("id"), seenRuleIds)
                val type = if (o.optStringSafe("type") == "hourly") "hourly" else "free"
                val dows = mutableListOf<Int>()
                o.optArrayAny("daysOfWeek", "days_of_week")?.let { da ->
                    for (j in 0 until da.length()) {
                        val dv = da.optInt(j, -1)
                        if (dv in 0..6 && !dows.contains(dv)) dows.add(dv)
                    }
                }
                val excl = mutableListOf<String>()
                o.optArrayAny("excludedDates", "excluded_dates")?.let { ea ->
                    for (j in 0 until ea.length()) {
                        val ds = ea.optString(j)
                        if (Jalali.isValidIsoDate(ds) && !excl.contains(ds)) excl.add(ds)
                    }
                }
                val rawStart = o.optStringAny("startDate", "start_date")
                recurrenceRules.add(
                    RecurrenceRule(
                        id = id,
                        title = title,
                        type = type,
                        startTime = if (type == "hourly") o.optStringOrNullAny("startTime", "start_time") else null,
                        endTime = if (type == "hourly") o.optStringOrNullAny("endTime", "end_time") else null,
                        categoryId = o.optStringOrNullAny("categoryId", "category_id")?.takeIf { validCatIds.contains(it) },
                        priority = normalizePriority(o.optStringSafe("priority", "medium")),
                        estimatedMinutes = o.optPositiveIntOrNullAny("estimatedMinutes", "estimated_minutes"),
                        goalId = o.optStringOrNullAny("goalId", "goal_id")?.takeIf { validGoalIds.contains(it) },
                        daysOfWeek = dows,
                        startDate = if (Jalali.isValidIsoDate(rawStart)) rawStart else Jalali.todayIso(),
                        isActive = o.optBoolAny("isActive", "is_active", true),
                        excludedDates = excl,
                        createdAt = o.optStringAny("createdAt", "created_at", resolvedUpdatedAt)
                    )
                )
            }
        }

        val habits = mutableListOf<HabitItem>()
        val validHabitIds = mutableSetOf<String>()
        root.optJSONArray("habits")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optStringSafe("title").trim()
                if (title.isEmpty()) continue
                val id = uniqueId(o.optStringSafe("id"), validHabitIds)
                habits.add(
                    HabitItem(
                        id = id,
                        title = title,
                        color = o.optStringSafe("color", "#0D9488"),
                        sortOrder = o.optIntAny("sortOrder", "sort_order", i),
                        createdAt = o.optStringAny("createdAt", "created_at", resolvedUpdatedAt)
                    )
                )
            }
        }

        val habitLogs = mutableMapOf<String, List<String>>()
        root.optObjectAny("habitLogs", "habit_logs")?.let { obj ->
            obj.keys().forEach { date ->
                if (!Jalali.isValidIsoDate(date)) return@forEach
                val arr = obj.optJSONArray(date)
                val ids = mutableListOf<String>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val hid = if (arr.isNull(i)) "" else arr.optString(i)
                        if (hid.isNotBlank() && validHabitIds.contains(hid) && !ids.contains(hid)) ids.add(hid)
                    }
                }
                if (ids.isNotEmpty()) habitLogs[date] = ids
            }
        }

        val dayTemplates = mutableListOf<DayTemplate>()
        val seenTplIds = mutableSetOf<String>()
        root.optArrayAny("dayTemplates", "day_templates")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optStringSafe("name").trim()
                if (name.isEmpty()) continue
                val id = uniqueId(o.optStringSafe("id"), seenTplIds)
                val items = mutableListOf<TemplateTaskItem>()
                val seenItemIds = mutableSetOf<String>()
                o.optJSONArray("items")?.let { ia ->
                    for (j in 0 until ia.length()) {
                        val io = ia.optJSONObject(j) ?: continue
                        val ititle = io.optStringSafe("title").trim()
                        if (ititle.isEmpty()) continue
                        val itype = if (io.optStringSafe("type") == "hourly") "hourly" else "free"
                        items.add(
                            TemplateTaskItem(
                                id = uniqueId(io.optStringSafe("id"), seenItemIds),
                                title = ititle,
                                type = itype,
                                startTime = if (itype == "hourly") io.optStringOrNullAny("startTime", "start_time") else null,
                                endTime = if (itype == "hourly") io.optStringOrNullAny("endTime", "end_time") else null,
                                categoryId = io.optStringOrNullAny("categoryId", "category_id")?.takeIf { validCatIds.contains(it) },
                                priority = normalizePriority(io.optStringSafe("priority", "medium")),
                                estimatedMinutes = io.optPositiveIntOrNullAny("estimatedMinutes", "estimated_minutes")
                            )
                        )
                    }
                }
                dayTemplates.add(
                    DayTemplate(
                        id = id,
                        name = name,
                        items = items,
                        createdAt = o.optStringAny("createdAt", "created_at", resolvedUpdatedAt)
                    )
                )
            }
        }

        val dailyReports = mutableMapOf<String, DailyReportItem>()
        val rawReports = if (root.has("dailyReports") && !root.isNull("dailyReports")) root.opt("dailyReports")
            else if (root.has("daily_reports") && !root.isNull("daily_reports")) root.opt("daily_reports")
            else null
        when (rawReports) {
            is JSONObject -> {
                rawReports.keys().forEach { date ->
                    if (!Jalali.isValidIsoDate(date)) return@forEach
                    val o = rawReports.optJSONObject(date)
                    if (o != null) {
                        dailyReports[date] = DailyReportItem(
                            date = o.optStringSafe("date", date),
                            content = o.optStringSafe("content"),
                            updatedAt = o.optStringAny("updatedAt", "updated_at", resolvedUpdatedAt)
                        )
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until rawReports.length()) {
                    val o = rawReports.optJSONObject(i) ?: continue
                    val date = o.optStringSafe("date")
                    if (!Jalali.isValidIsoDate(date)) continue
                    dailyReports[date] = DailyReportItem(
                        date = date,
                        content = o.optStringSafe("content"),
                        updatedAt = o.optStringAny("updatedAt", "updated_at", resolvedUpdatedAt)
                    )
                }
            }
        }

        val settings = mutableMapOf<String, String>()
        root.optJSONObject("settings")?.let { obj ->
            obj.keys().forEach { key ->
                settings[key] = if (obj.isNull(key)) "" else obj.optString(key, "")
            }
        }

        return AppData(
            schemaVersion = resolvedSchema,
            app = appTag.ifBlank { "rooznegar" },
            updatedAt = resolvedUpdatedAt,
            categories = categories,
            tasks = cleanTasks,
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

    private fun uniqueId(candidate: String, seen: MutableSet<String>): String {
        var id = candidate.trim().ifEmpty { UUID.randomUUID().toString() }
        while (!seen.add(id)) {
            id = UUID.randomUUID().toString()
        }
        return id
    }

    private fun normalizePriority(raw: String): String = when (raw.trim().lowercase(Locale.US)) {
        "high", "low" -> raw.trim().lowercase(Locale.US)
        else -> "medium"
    }

    private fun JSONObject.optStringSafe(key: String, fallback: String = ""): String =
        if (!has(key) || isNull(key)) fallback else optString(key, fallback)

    private fun JSONObject.optStringAny(primary: String, legacy: String, fallback: String = ""): String =
        when {
            has(primary) && !isNull(primary) -> optString(primary, fallback)
            has(legacy) && !isNull(legacy) -> optString(legacy, fallback)
            else -> fallback
        }

    private fun JSONObject.optStringOrNullAny(primary: String, legacy: String): String? =
        optStringAny(primary, legacy, "").trim().takeIf { it.isNotEmpty() }

    private fun JSONObject.optIntAny(primary: String, legacy: String, fallback: Int): Int =
        when {
            has(primary) && !isNull(primary) -> optInt(primary, fallback)
            has(legacy) && !isNull(legacy) -> optInt(legacy, fallback)
            else -> fallback
        }

    private fun JSONObject.optPositiveIntOrNullAny(primary: String, legacy: String): Int? {
        val raw = when {
            has(primary) && !isNull(primary) -> optInt(primary, -1)
            has(legacy) && !isNull(legacy) -> optInt(legacy, -1)
            else -> -1
        }
        return raw.takeIf { it > 0 }
    }

    private fun JSONObject.optBoolAny(primary: String, legacy: String, fallback: Boolean): Boolean =
        when {
            has(primary) && !isNull(primary) -> optBoolean(primary, fallback)
            has(legacy) && !isNull(legacy) -> optBoolean(legacy, fallback)
            else -> fallback
        }

    private fun JSONObject.optArrayAny(primary: String, legacy: String): JSONArray? =
        optJSONArray(primary) ?: optJSONArray(legacy)

    private fun JSONObject.optObjectAny(primary: String, legacy: String): JSONObject? =
        optJSONObject(primary) ?: optJSONObject(legacy)
}

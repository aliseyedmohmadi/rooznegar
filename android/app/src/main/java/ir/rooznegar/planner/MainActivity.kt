package ir.rooznegar.planner

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.rounded.Add
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import ir.rooznegar.planner.data.Storage
import ir.rooznegar.planner.model.AppData
import ir.rooznegar.planner.model.CategoryItem
import ir.rooznegar.planner.model.DailyReportItem
import ir.rooznegar.planner.model.GoalItem
import ir.rooznegar.planner.model.HabitHelper
import ir.rooznegar.planner.model.HabitItem
import ir.rooznegar.planner.model.InboxItem
import ir.rooznegar.planner.model.TaskItem
import ir.rooznegar.planner.model.newId
import ir.rooznegar.planner.ui.components.JalaliCalendarDialog
import ir.rooznegar.planner.ui.components.TaskEditorDialog
import ir.rooznegar.planner.ui.screens.DailyScreen
import ir.rooznegar.planner.ui.screens.GoalsScreen
import ir.rooznegar.planner.ui.screens.HabitsScreen
import ir.rooznegar.planner.ui.screens.InboxScreen
import ir.rooznegar.planner.ui.screens.SettingsScreen
import ir.rooznegar.planner.ui.theme.RooznegarTheme
import ir.rooznegar.planner.ui.theme.paletteById
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val initialData = Storage.load(applicationContext)

        setContent {
            val ctx = LocalContext.current
            var data by remember { mutableStateOf(initialData) }
            val lang = data.getSetting("language", "fa")
            val themeId = data.getSetting("theme", "paper")
            val palette = paletteById(themeId)

            var activeTab by remember { mutableStateOf("daily") }
            var selectedDate by remember { mutableStateOf(Jalali.todayIso()) }
            var showCalendar by remember { mutableStateOf(false) }

            var editingTask by remember { mutableStateOf<TaskItem?>(null) }
            var creatingTaskType by remember { mutableStateOf<String?>(null) }

            // Focus timer state
            var focusedTaskId by remember { mutableStateOf<String?>(null) }
            var focusRunning by remember { mutableStateOf(false) }
            var focusElapsed by remember { mutableIntStateOf(0) }

            fun updateData(next: AppData) {
                data = next
                Storage.save(ctx, next)
            }

            fun toast(msg: String) {
                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
            }

            LaunchedEffect(focusRunning, focusedTaskId) {
                while (focusRunning && focusedTaskId != null) {
                    delay(1000L)
                    focusElapsed += 1
                }
            }

            // Export JSON launcher
            val exportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) {
                    try {
                        ctx.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(Storage.serialize(data).toByteArray(Charsets.UTF_8))
                        }
                        toast(Loc.t(lang, "فایل پشتیبان ذخیره شد", "Backup exported"))
                    } catch (_: Exception) {
                        toast(Loc.t(lang, "خطا در ذخیره‌سازی فایل", "Export failed"))
                    }
                }
            }

            // Import JSON launcher
            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    try {
                        val content = ctx.contentResolver.openInputStream(uri)?.use { input ->
                            input.readBytes().toString(Charsets.UTF_8)
                        } ?: return@rememberLauncherForActivityResult
                        val imported = Storage.deserialize(content)
                        updateData(imported)
                        toast(Loc.t(lang, "اطلاعات با موفقیت بازیابی شد", "Backup imported"))
                    } catch (_: Exception) {
                        toast(Loc.t(lang, "فایل JSON معتبر نیست", "Invalid JSON backup"))
                    }
                }
            }

            RooznegarTheme(palette = palette, lang = lang) {
                Scaffold(
                    containerColor = palette.bg,
                    floatingActionButton = {
                        if (activeTab == "daily") {
                            FloatingActionButton(
                                onClick = { creatingTaskType = "free" },
                                containerColor = palette.accent,
                                contentColor = palette.accentText
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = Loc.t(lang, "کار جدید", "New Task"))
                            }
                        }
                    },
                    bottomBar = {
                        NavigationBar(containerColor = palette.surface) {
                            val navItems = listOf(
                                Triple("daily", Loc.t(lang, "امروز", "Today"), Icons.Rounded.Today),
                                Triple("inbox", Loc.t(lang, "صندوق", "Inbox"), Icons.Rounded.Inbox),
                                Triple("habits", Loc.t(lang, "عادت‌ها", "Habits"), Icons.Rounded.Repeat),
                                Triple("goals", Loc.t(lang, "اهداف", "Goals"), Icons.Rounded.Flag),
                                Triple("settings", Loc.t(lang, "تنظیمات", "Settings"), Icons.Rounded.Settings)
                            )
                            navItems.forEach { (id, label, icon) ->
                                NavigationBarItem(
                                    selected = activeTab == id,
                                    onClick = { activeTab = id },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = palette.accent,
                                        selectedTextColor = palette.accent,
                                        indicatorColor = palette.accentSoft,
                                        unselectedIconColor = palette.textMuted,
                                        unselectedTextColor = palette.textMuted
                                    )
                                )
                            }
                        }
                    }
                ) { padding ->
                    Box(modifier = Modifier.padding(padding)) {
                        when (activeTab) {
                            "daily" -> DailyScreen(
                                lang = lang,
                                selectedDate = selectedDate,
                                data = data,
                                focusedTaskId = focusedTaskId,
                                focusRunning = focusRunning,
                                focusElapsedSeconds = focusElapsed,
                                onChangeDate = { selectedDate = it },
                                onOpenCalendar = { showCalendar = true },
                                onAddTask = { t -> creatingTaskType = t },
                                onEditTask = { editingTask = it },
                                onToggleTask = { task ->
                                    val updated = data.tasks.map {
                                        if (it.id == task.id) it.copy(isDone = !it.isDone, updatedAt = Storage.nowIso()) else it
                                    }
                                    updateData(data.copy(tasks = updated))
                                },
                                onStartFocus = { task ->
                                    if (focusedTaskId == task.id) {
                                        focusRunning = !focusRunning
                                    } else {
                                        focusedTaskId = task.id
                                        focusElapsed = 0
                                        focusRunning = true
                                    }
                                },
                                onPauseResumeFocus = { focusRunning = !focusRunning },
                                onStopFocus = {
                                    val fid = focusedTaskId
                                    val elapsed = focusElapsed
                                    if (fid != null && elapsed > 0) {
                                        val updated = data.tasks.map {
                                            if (it.id == fid) it.copy(actualSeconds = it.actualSeconds + elapsed, updatedAt = Storage.nowIso())
                                            else it
                                        }
                                        updateData(data.copy(tasks = updated))
                                        toast(Loc.t(lang, "زمان تمرکز ذخیره شد", "Focus time saved"))
                                    }
                                    focusedTaskId = null
                                    focusRunning = false
                                    focusElapsed = 0
                                },
                                onSaveReport = { text ->
                                    val nextReports = data.dailyReports.toMutableMap()
                                    if (text.isBlank()) {
                                        nextReports.remove(selectedDate)
                                    } else {
                                        nextReports[selectedDate] = DailyReportItem(
                                            date = selectedDate,
                                            content = text.trim(),
                                            updatedAt = Storage.nowIso()
                                        )
                                    }
                                    updateData(data.copy(dailyReports = nextReports))
                                    toast(Loc.t(lang, "گزارش ذخیره شد", "Report saved"))
                                }
                            )

                            "inbox" -> InboxScreen(
                                lang = lang,
                                items = data.inboxItems,
                                onAdd = { title ->
                                    val item = InboxItem(id = newId("inb"), title = title, createdAt = Storage.nowIso(), updatedAt = Storage.nowIso())
                                    updateData(data.copy(inboxItems = data.inboxItems + item))
                                },
                                onMoveToToday = { item ->
                                    val task = TaskItem(
                                        id = newId("task"),
                                        date = Jalali.todayIso(),
                                        type = "free",
                                        title = item.title,
                                        categoryId = item.categoryId,
                                        priority = item.priority,
                                        resultNote = item.note,
                                        subtasks = item.subtasks,
                                        createdAt = Storage.nowIso(),
                                        updatedAt = Storage.nowIso()
                                    )
                                    updateData(
                                        data.copy(
                                            inboxItems = data.inboxItems.filterNot { it.id == item.id },
                                            tasks = data.tasks + task
                                        )
                                    )
                                    toast(Loc.t(lang, "به امروز منتقل شد", "Moved to Today"))
                                },
                                onDelete = { item ->
                                    updateData(data.copy(inboxItems = data.inboxItems.filterNot { it.id == item.id }))
                                }
                            )

                            "habits" -> HabitsScreen(
                                lang = lang,
                                habits = data.habits,
                                logs = data.habitLogs,
                                onAddHabit = { title, color ->
                                    val h = HabitItem(id = newId("hab"), title = title, color = color, sortOrder = data.habits.size, createdAt = Storage.nowIso())
                                    updateData(data.copy(habits = data.habits + h))
                                },
                                onToggleHabitDate = { hid, iso ->
                                    updateData(data.copy(habitLogs = HabitHelper.toggle(data.habitLogs, hid, iso)))
                                },
                                onDeleteHabit = { h ->
                                    updateData(data.copy(habits = data.habits.filterNot { it.id == h.id }))
                                }
                            )

                            "goals" -> GoalsScreen(
                                lang = lang,
                                data = data,
                                onAddGoal = { title, scope, color ->
                                    val pk = if (scope == "month") Jalali.jalaliMonthKey(selectedDate) else Jalali.weekStartIso(selectedDate)
                                    val g = GoalItem(id = newId("goal"), title = title, scope = scope, periodKey = pk, color = color, createdAt = Storage.nowIso())
                                    updateData(data.copy(goals = data.goals + g))
                                },
                                onDeleteGoal = { g ->
                                    updateData(data.copy(goals = data.goals.filterNot { it.id == g.id }))
                                }
                            )

                            "settings" -> SettingsScreen(
                                lang = lang,
                                currentThemeId = themeId,
                                data = data,
                                onSelectLanguage = { updateData(data.withSetting("language", it)) },
                                onSelectTheme = { updateData(data.withSetting("theme", it)) },
                                onAddCategory = { name, color ->
                                    val c = CategoryItem(id = newId("cat"), name = name, color = color, sortOrder = data.categories.size, createdAt = Storage.nowIso())
                                    updateData(data.copy(categories = data.categories + c))
                                },
                                onDeleteCategory = { cid ->
                                    updateData(data.copy(categories = data.categories.filterNot { it.id == cid }))
                                },
                                onExportJson = { exportLauncher.launch(Jalali.buildBackupFileName()) },
                                onImportJson = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                            )
                        }
                    }
                }

                if (showCalendar) {
                    JalaliCalendarDialog(
                        lang = lang,
                        selectedDate = selectedDate,
                        data = data,
                        onSelectDate = { selectedDate = it },
                        onDismiss = { showCalendar = false }
                    )
                }

                val createType = creatingTaskType
                if (createType != null) {
                    TaskEditorDialog(
                        lang = lang,
                        initial = null,
                        defaultDate = selectedDate,
                        defaultType = createType,
                        categories = data.categories,
                        goals = data.goals,
                        onSave = { created ->
                            val now = Storage.nowIso()
                            updateData(data.copy(tasks = data.tasks + created.copy(createdAt = now, updatedAt = now, sortOrder = data.tasks.size)))
                        },
                        onDismiss = { creatingTaskType = null }
                    )
                }

                val editTask = editingTask
                if (editTask != null) {
                    TaskEditorDialog(
                        lang = lang,
                        initial = editTask,
                        defaultDate = editTask.date,
                        categories = data.categories,
                        goals = data.goals,
                        onSave = { updatedTask ->
                            val list = data.tasks.map {
                                if (it.id == updatedTask.id) updatedTask.copy(updatedAt = Storage.nowIso()) else it
                            }
                            updateData(data.copy(tasks = list))
                        },
                        onDelete = { toDelete ->
                            updateData(data.copy(tasks = data.tasks.filterNot { it.id == toDelete.id }))
                        },
                        onDismiss = { editingTask = null }
                    )
                }
            }
        }
    }
}

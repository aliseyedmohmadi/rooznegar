package ir.rooznegar.planner

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.core.content.ContextCompat
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import ir.rooznegar.planner.data.CloudSync
import ir.rooznegar.planner.data.Exporter
import ir.rooznegar.planner.data.SecurityHelper
import ir.rooznegar.planner.data.Storage
import ir.rooznegar.planner.model.AppData
import ir.rooznegar.planner.model.CategoryItem
import ir.rooznegar.planner.model.DailyReportItem
import ir.rooznegar.planner.model.DayTemplate
import ir.rooznegar.planner.model.GoalItem
import ir.rooznegar.planner.model.HabitHelper
import ir.rooznegar.planner.model.HabitItem
import ir.rooznegar.planner.model.InboxItem
import ir.rooznegar.planner.model.PeriodHelper
import ir.rooznegar.planner.model.RecurrenceRule
import ir.rooznegar.planner.model.TaskItem
import ir.rooznegar.planner.model.TemplateTaskItem
import ir.rooznegar.planner.model.newId
import ir.rooznegar.planner.notifications.ReminderScheduler
import ir.rooznegar.planner.ui.components.AppLockScreen
import ir.rooznegar.planner.ui.components.DayTemplatesDialog
import ir.rooznegar.planner.ui.components.ExportDialog
import ir.rooznegar.planner.ui.components.GlobalSearchDialog
import ir.rooznegar.planner.ui.components.JalaliCalendarDialog
import ir.rooznegar.planner.ui.components.PassphraseDialog
import ir.rooznegar.planner.ui.components.SearchResult
import ir.rooznegar.planner.ui.components.TaskEditorDialog
import ir.rooznegar.planner.ui.components.YesterdayReviewDialog
import ir.rooznegar.planner.ui.screens.AnalyticsScreen
import ir.rooznegar.planner.ui.screens.DailyScreen
import ir.rooznegar.planner.ui.screens.GoalsHabitsHubScreen
import ir.rooznegar.planner.ui.screens.InboxScreen
import ir.rooznegar.planner.ui.screens.SettingsScreen
import ir.rooznegar.planner.ui.theme.RooznegarTheme
import ir.rooznegar.planner.ui.theme.paletteById
import ir.rooznegar.planner.widget.RooznegarWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var widgetNewTaskSignal = mutableStateOf(false)
    private var widgetOpenTaskSignal = mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        consumeWidgetIntent(intent)
    }

    private fun consumeWidgetIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(RooznegarWidgetProvider.EXTRA_NEW_TASK, false)) {
            widgetNewTaskSignal.value = true
            intent.removeExtra(RooznegarWidgetProvider.EXTRA_NEW_TASK)
        }
        val taskId = intent.getStringExtra(RooznegarWidgetProvider.EXTRA_OPEN_TASK_ID)
        if (!taskId.isNullOrBlank()) {
            widgetOpenTaskSignal.value = taskId
            intent.removeExtra(RooznegarWidgetProvider.EXTRA_OPEN_TASK_ID)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        consumeWidgetIntent(intent)

        var loaded = Storage.load(applicationContext)
        val today = Jalali.todayIso()
        val now = Storage.nowIso()
        loaded = PeriodHelper.ensureRecurringTasksForDate(loaded, today, now)
        loaded = PeriodHelper.ensureRecurringTasksForDate(loaded, Jalali.addDaysIso(today, 1), now)
        val (backedUpData, _) = Storage.runAutoBackup(applicationContext, loaded, forceNow = false)
        loaded = backedUpData
        Storage.save(applicationContext, loaded)
        ReminderScheduler.rescheduleAll(applicationContext, loaded)

        setContent {
            val ctx = LocalContext.current
            val scope = rememberCoroutineScope()
            var data by remember { mutableStateOf(loaded) }
            val lang = data.getSetting("language", "fa")
            val themeId = data.getSetting("theme", "paper")
            val palette = paletteById(themeId)

            var isLocked by remember { mutableStateOf(SecurityHelper.isAppLockEnabled(loaded)) }
            var activeTab by remember { mutableStateOf("daily") }
            var selectedDate by remember { mutableStateOf(today) }

            var showCalendar by remember { mutableStateOf(false) }
            var showSearch by remember { mutableStateOf(false) }
            var showTemplates by remember { mutableStateOf(false) }
            var showExportForDate by remember { mutableStateOf<String?>(null) }
            var yesterdayReview by remember { mutableStateOf<Pair<List<TaskItem>, String>?>(null) }

            var showSetPinDialog by remember { mutableStateOf(false) }
            var pendingEncryptExport by remember { mutableStateOf<String?>(null) }
            var pendingEncryptedImportRaw by remember { mutableStateOf<String?>(null) }
            var pendingExportPayload by remember { mutableStateOf<Pair<String, String>?>(null) } // content, mime

            var editingTask by remember { mutableStateOf<TaskItem?>(null) }
            var creatingTaskType by remember { mutableStateOf<String?>(null) }
            var autoBackupCount by remember { mutableIntStateOf(Storage.listAutoBackups(ctx).size) }

            // Focus / Pomodoro timer state
            var focusedTaskId by remember { mutableStateOf<String?>(null) }
            var focusMode by remember { mutableStateOf("stopwatch") } // stopwatch | pomodoro | short_break | long_break
            var focusRunning by remember { mutableStateOf(false) }
            var focusElapsed by remember { mutableIntStateOf(0) }
            var focusRemaining by remember { mutableIntStateOf(data.getIntSetting("pomodoro_focus_minutes", 25, 5, 120) * 60) }

            fun toast(msg: String) {
                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
            }

            var lastSyncedStamp by remember { mutableStateOf(loaded.updatedAt) }
            var lastResumePullMs by remember { mutableLongStateOf(0L) }
            val lifecycleOwner = this@MainActivity

            fun updateData(next: AppData, preserveUpdatedAt: Boolean = false) {
                val stamped = if (preserveUpdatedAt) next else next.copy(updatedAt = Storage.nowIso())
                if (preserveUpdatedAt) lastSyncedStamp = stamped.updatedAt
                data = stamped
                Storage.save(ctx, stamped, preserveUpdatedAt = true)
                RooznegarWidgetProvider.refreshAll(ctx)
                ReminderScheduler.rescheduleAll(ctx, stamped)
            }

            // Server-First: instant debounced push (800ms after any local change)
            val syncUrlSetting = data.getSetting("cloud_sync_url", "")
            val syncTokSetting = data.getSetting("cloud_sync_token", "")
            val syncAutoSetting = data.getSetting("cloud_sync_auto", "1") == "1"
            LaunchedEffect(data.updatedAt, syncUrlSetting, syncTokSetting, syncAutoSetting) {
                if (syncAutoSetting && syncUrlSetting.isNotBlank() && syncTokSetting.isNotBlank() &&
                    data.updatedAt.isNotBlank() && data.updatedAt != lastSyncedStamp
                ) {
                    delay(800L)
                    val res = CloudSync.push(data, syncUrlSetting, syncTokSetting)
                    if (res.ok && res.data != null) {
                        lastSyncedStamp = res.data.updatedAt
                        Storage.save(ctx, res.data, preserveUpdatedAt = true)
                    }
                }
            }

            // Server-First: pull immediately whenever user returns to app
            DisposableEffect(lifecycleOwner, syncUrlSetting, syncTokSetting, syncAutoSetting) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME &&
                        syncAutoSetting && syncUrlSetting.isNotBlank() && syncTokSetting.isNotBlank()
                    ) {
                        val nowMs = System.currentTimeMillis()
                        if (nowMs - lastResumePullMs > 10_000L) {
                            lastResumePullMs = nowMs
                            scope.launch {
                                val res = CloudSync.smartSync(data, syncUrlSetting, syncTokSetting)
                                if (res.ok && res.direction == "pulled" && res.data != null) {
                                    updateData(res.data, preserveUpdatedAt = true)
                                }
                            }
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            // Auto cloud sync every 1 minute (smart diff — avoids unnecessary KV writes)
            LaunchedEffect(syncUrlSetting, syncTokSetting, syncAutoSetting) {
                if (syncAutoSetting && syncUrlSetting.isNotBlank() && syncTokSetting.isNotBlank()) {
                    while (true) {
                        val res = CloudSync.smartSync(data, syncUrlSetting, syncTokSetting)
                        if (res.ok && res.direction == "pulled" && res.data != null) {
                            updateData(res.data, preserveUpdatedAt = true)
                        }
                        delay(60_000L)
                    }
                }
            }

            fun changeDate(newIso: String) {
                selectedDate = newIso
                val withRec = PeriodHelper.ensureRecurringTasksForDate(data, newIso, Storage.nowIso())
                if (withRec.tasks.size != data.tasks.size) updateData(withRec)
            }

            // Notification permission launcher (Android 13+)
            val notifPermLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { }
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            // Widget deep links
            LaunchedEffect(widgetNewTaskSignal.value) {
                if (widgetNewTaskSignal.value) {
                    activeTab = "daily"
                    selectedDate = Jalali.todayIso()
                    creatingTaskType = "free"
                    widgetNewTaskSignal.value = false
                }
            }
            LaunchedEffect(widgetOpenTaskSignal.value) {
                val tid = widgetOpenTaskSignal.value
                if (!tid.isNullOrBlank()) {
                    data.tasks.firstOrNull { it.id == tid }?.let {
                        activeTab = "daily"
                        selectedDate = it.date
                        editingTask = it
                    }
                    widgetOpenTaskSignal.value = null
                }
            }

            // Timer ticker
            LaunchedEffect(focusRunning, focusedTaskId, focusMode) {
                while (focusRunning && focusedTaskId != null) {
                    delay(1000L)
                    if (focusMode == "stopwatch") {
                        focusElapsed += 1
                    } else {
                        if (focusRemaining > 0) {
                            focusRemaining -= 1
                            if (focusMode == "pomodoro") focusElapsed += 1
                        }
                        if (focusRemaining <= 0) {
                            focusRunning = false
                            val isBreak = focusMode == "short_break" || focusMode == "long_break"
                            val msg = if (isBreak) Loc.t(lang, "استراحت تمام شد! آماده شروع تمرکز هستی؟", "Break finished! Ready to focus?")
                            else Loc.t(lang, "پومودورو تمام شد! زمان روی کار ذخیره شد.", "Pomodoro complete! Time saved.")
                            if (!isBreak && focusElapsed > 0) {
                                val fid = focusedTaskId
                                val sec = focusElapsed
                                updateData(data.copy(tasks = data.tasks.map {
                                    if (it.id == fid) it.copy(actualSeconds = it.actualSeconds + sec, updatedAt = Storage.nowIso()) else it
                                }))
                                focusElapsed = 0
                            }
                            toast(msg)
                            if (data.getSetting("reminders_enabled", "1") == "1") {
                                ReminderScheduler.showImmediate(ctx, Loc.t(lang, "روزنگار", "Rooznegar"), msg)
                            }
                        }
                    }
                }
            }

            // Export file launcher
            val createDocLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("*/*")
            ) { uri ->
                val payload = pendingExportPayload
                pendingExportPayload = null
                if (uri != null && payload != null) {
                    try {
                        ctx.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(payload.first.toByteArray(Charsets.UTF_8))
                        }
                        toast(Loc.t(lang, "فایل با موفقیت ذخیره شد", "File exported successfully"))
                    } catch (_: Exception) {
                        toast(Loc.t(lang, "خطا در ذخیره‌سازی فایل", "Export failed"))
                    }
                }
            }

            // Import JSON launcher (supports plain & rooznegar-enc-v1)
            val importLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    try {
                        val raw = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                            ?: return@rememberLauncherForActivityResult
                        if (SecurityHelper.isEncryptedEnvelope(raw)) {
                            pendingEncryptedImportRaw = raw
                        } else {
                            val imported = Storage.deserialize(raw)
                            updateData(imported)
                            toast(Loc.t(lang, "اطلاعات با موفقیت بازیابی شد", "Backup imported"))
                        }
                    } catch (_: Exception) {
                        toast(Loc.t(lang, "فایل پشتیبان معتبر نیست", "Invalid backup file"))
                    }
                }
            }

            RooznegarTheme(palette = palette, lang = lang) {
                if (isLocked) {
                    AppLockScreen(
                        lang = lang,
                        onUnlockAttempt = { candidate ->
                            val ok = SecurityHelper.verifyAppLock(data, candidate)
                            if (ok) isLocked = false
                            ok
                        }
                    )
                } else {
                    Scaffold(
                        containerColor = palette.bg,
                        floatingActionButton = {
                            if (activeTab == "daily") {
                                FloatingActionButton(
                                    onClick = { creatingTaskType = "free" },
                                    containerColor = palette.accent,
                                    contentColor = palette.accentText
                                ) {
                                    Icon(Icons.Rounded.Add, Loc.t(lang, "کار جدید", "New Task"))
                                }
                            }
                        },
                        bottomBar = {
                            NavigationBar(containerColor = palette.surface) {
                                val navItems = listOf(
                                    Triple("daily", Loc.t(lang, "امروز", "Today"), Icons.Rounded.Today),
                                    Triple("inbox", Loc.t(lang, "صندوق", "Inbox"), Icons.Rounded.Inbox),
                                    Triple("goals", Loc.t(lang, "اهداف", "Goals"), Icons.Rounded.Flag),
                                    Triple("analytics", Loc.t(lang, "تحلیل", "Stats"), Icons.Rounded.BarChart),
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
                                    focusMode = focusMode,
                                    focusRunning = focusRunning,
                                    focusDisplaySeconds = if (focusMode == "stopwatch") focusElapsed else focusRemaining,
                                    onChangeDate = { changeDate(it) },
                                    onOpenCalendar = { showCalendar = true },
                                    onOpenSearch = { showSearch = true },
                                    onOpenTemplates = { showTemplates = true },
                                    onOpenExport = { showExportForDate = selectedDate },
                                    onOpenYesterdayReview = { list, yIso -> yesterdayReview = list to yIso },
                                    onAddTask = { creatingTaskType = it },
                                    onEditTask = { editingTask = it },
                                    onToggleTask = { task ->
                                        updateData(data.copy(tasks = data.tasks.map {
                                            if (it.id == task.id) it.copy(isDone = !it.isDone, updatedAt = Storage.nowIso()) else it
                                        }))
                                    },
                                    onMoveToTomorrow = { task ->
                                        val nextDate = Jalali.addDaysIso(task.date, 1)
                                        updateData(data.copy(tasks = data.tasks.map {
                                            if (it.id == task.id) it.copy(date = nextDate, updatedAt = Storage.nowIso()) else it
                                        }))
                                        toast(Loc.t(lang, "به فردا منتقل شد", "Moved to next day"))
                                    },
                                    onStartFocus = { task ->
                                        if (focusedTaskId == task.id) {
                                            focusRunning = !focusRunning
                                        } else {
                                            focusedTaskId = task.id
                                            focusMode = "stopwatch"
                                            focusElapsed = 0
                                            focusRunning = true
                                        }
                                    },
                                    onChangeFocusMode = { mode ->
                                        focusMode = mode
                                        focusRunning = false
                                        focusRemaining = when (mode) {
                                            "short_break" -> data.getIntSetting("pomodoro_short_break_minutes", 5, 1, 30) * 60
                                            "long_break" -> data.getIntSetting("pomodoro_long_break_minutes", 15, 5, 60) * 60
                                            else -> data.getIntSetting("pomodoro_focus_minutes", 25, 5, 120) * 60
                                        }
                                    },
                                    onPauseResumeFocus = { focusRunning = !focusRunning },
                                    onStopFocus = {
                                        val fid = focusedTaskId
                                        val elapsed = focusElapsed
                                        if (fid != null && elapsed > 0 && (focusMode == "stopwatch" || focusMode == "pomodoro")) {
                                            updateData(data.copy(tasks = data.tasks.map {
                                                if (it.id == fid) it.copy(actualSeconds = it.actualSeconds + elapsed, updatedAt = Storage.nowIso()) else it
                                            }))
                                            toast(Loc.t(lang, "زمان تمرکز ذخیره شد", "Focus time saved"))
                                        }
                                        focusedTaskId = null
                                        focusRunning = false
                                        focusElapsed = 0
                                    },
                                    onSaveReport = { text ->
                                        val nextReports = data.dailyReports.toMutableMap()
                                        if (text.isBlank()) nextReports.remove(selectedDate)
                                        else nextReports[selectedDate] = DailyReportItem(selectedDate, text.trim(), Storage.nowIso())
                                        updateData(data.copy(dailyReports = nextReports))
                                        toast(Loc.t(lang, "گزارش ذخیره شد", "Report saved"))
                                    }
                                )

                                "inbox" -> InboxScreen(
                                    lang = lang,
                                    items = data.inboxItems,
                                    onAdd = { title, note ->
                                        val nowTs = Storage.nowIso()
                                        updateData(data.copy(inboxItems = data.inboxItems + InboxItem(id = newId("inb"), title = title, note = note, createdAt = nowTs, updatedAt = nowTs)))
                                    },
                                    onMoveToDate = { item, targetDate ->
                                        val nowTs = Storage.nowIso()
                                        val task = TaskItem(
                                            id = newId("task"), date = targetDate, type = "free",
                                            title = item.title, categoryId = item.categoryId, priority = item.priority,
                                            resultNote = item.note, subtasks = item.subtasks, createdAt = nowTs, updatedAt = nowTs
                                        )
                                        updateData(data.copy(inboxItems = data.inboxItems.filterNot { it.id == item.id }, tasks = data.tasks + task))
                                        toast(Loc.t(lang, "منتقل شد به ${Jalali.formatShort(targetDate, true)}", "Moved to ${Jalali.formatShort(targetDate, false)}"))
                                    },
                                    onDelete = { item -> updateData(data.copy(inboxItems = data.inboxItems.filterNot { it.id == item.id })) }
                                )

                                "goals" -> GoalsHabitsHubScreen(
                                    lang = lang,
                                    data = data,
                                    onAddGoal = { title, scope, color ->
                                        val pk = if (scope == "month") Jalali.jalaliMonthKey(selectedDate) else Jalali.weekStartIso(selectedDate)
                                        updateData(data.copy(goals = data.goals + GoalItem(id = newId("goal"), title = title, scope = scope, periodKey = pk, color = color, createdAt = Storage.nowIso())))
                                    },
                                    onToggleArchiveGoal = { g ->
                                        updateData(data.copy(goals = data.goals.map { if (it.id == g.id) it.copy(isArchived = !it.isArchived) else it }))
                                    },
                                    onDeleteGoal = { g -> updateData(data.copy(goals = data.goals.filterNot { it.id == g.id })) },
                                    onAddHabit = { title, color ->
                                        updateData(data.copy(habits = data.habits + HabitItem(id = newId("hab"), title = title, color = color, sortOrder = data.habits.size, createdAt = Storage.nowIso())))
                                    },
                                    onToggleHabitDate = { hid, iso ->
                                        updateData(data.copy(habitLogs = HabitHelper.toggle(data.habitLogs, hid, iso)))
                                    },
                                    onDeleteHabit = { h -> updateData(data.copy(habits = data.habits.filterNot { it.id == h.id })) },
                                    onAddRecurrence = { title, type, startTime, endTime, days ->
                                        val rule = RecurrenceRule(
                                            id = newId("rec"), title = title, type = type,
                                            startTime = startTime, endTime = endTime, daysOfWeek = days,
                                            startDate = Jalali.todayIso(), isActive = true, createdAt = Storage.nowIso()
                                        )
                                        var next = data.copy(recurrenceRules = data.recurrenceRules + rule)
                                        next = PeriodHelper.ensureRecurringTasksForDate(next, selectedDate, Storage.nowIso())
                                        updateData(next)
                                        toast(Loc.t(lang, "قانون تکرار ثبت شد", "Recurring rule added"))
                                    },
                                    onToggleRecurrenceActive = { rule ->
                                        updateData(data.copy(recurrenceRules = data.recurrenceRules.map {
                                            if (it.id == rule.id) it.copy(isActive = !it.isActive) else it
                                        }))
                                    },
                                    onDeleteRecurrence = { rule ->
                                        updateData(data.copy(recurrenceRules = data.recurrenceRules.filterNot { it.id == rule.id }))
                                    }
                                )

                                "analytics" -> AnalyticsScreen(
                                    lang = lang,
                                    data = data,
                                    onJumpToDate = { d ->
                                        changeDate(d)
                                        activeTab = "daily"
                                    },
                                    onOpenExport = { d -> showExportForDate = d }
                                )

                                "settings" -> SettingsScreen(
                                    lang = lang,
                                    currentThemeId = themeId,
                                    data = data,
                                    autoBackupCount = autoBackupCount,
                                    onSelectLanguage = { updateData(data.withSetting("language", it)) },
                                    onSelectTheme = { updateData(data.withSetting("theme", it)) },
                                    onUpdateSettings = { pairs -> updateData(data.withSettings(pairs)) },
                                    onAddCategory = { name, color ->
                                        updateData(data.copy(categories = data.categories + CategoryItem(id = newId("cat"), name = name, color = color, sortOrder = data.categories.size, createdAt = Storage.nowIso())))
                                    },
                                    onDeleteCategory = { cid -> updateData(data.copy(categories = data.categories.filterNot { it.id == cid })) },
                                    onSetPinClick = { showSetPinDialog = true },
                                    onClearPinClick = {
                                        updateData(SecurityHelper.clearAppLock(data))
                                        toast(Loc.t(lang, "قفل برنامه حذف شد", "App lock disabled"))
                                    },
                                    onLockNowClick = { isLocked = true },
                                    onPinWidgetClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            val mgr = AppWidgetManager.getInstance(ctx)
                                            val provider = ComponentName(ctx, RooznegarWidgetProvider::class.java)
                                            if (mgr.isRequestPinAppWidgetSupported) {
                                                mgr.requestPinAppWidget(provider, null, null)
                                            } else {
                                                toast(Loc.t(lang, "صفحه اصلی را نگه دار و از بخش Widgets ویجت روزنگار را اضافه کن", "Long-press Home Screen → Widgets → Rooznegar"))
                                            }
                                        } else {
                                            toast(Loc.t(lang, "صفحه اصلی را نگه دار و از بخش Widgets ویجت روزنگار را اضافه کن", "Long-press Home Screen → Widgets → Rooznegar"))
                                        }
                                    },
                                    onRefreshWidgetClick = {
                                        RooznegarWidgetProvider.refreshAll(ctx)
                                        toast(Loc.t(lang, "ویجت به‌روزرسانی شد", "Widget refreshed"))
                                    },
                                    onRunAutoBackupNow = {
                                        val (next, f) = Storage.runAutoBackup(ctx, data, forceNow = true)
                                        data = next
                                        autoBackupCount = Storage.listAutoBackups(ctx).size
                                        if (f != null) toast(Loc.t(lang, "پشتیبان خودکار ذخیره شد", "Auto-backup saved"))
                                    },
                                    onCloudSyncAction = { mode, url, token ->
                                        scope.launch {
                                            val res = when (mode) {
                                                "push" -> CloudSync.push(data, url, token)
                                                "pull" -> CloudSync.pull(data, url, token)
                                                else -> CloudSync.smartSync(data, url, token)
                                            }
                                            if (res.ok && res.data != null) {
                                                updateData(res.data, preserveUpdatedAt = true)
                                                toast(res.message)
                                            } else if (res.ok) {
                                                toast(res.message)
                                            } else {
                                                toast(Loc.t(lang, "خطای سینک: ", "Sync error: ") + res.message)
                                            }
                                        }
                                    },
                                    onOpenExportDialog = { showExportForDate = selectedDate },
                                    onImportJson = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                                )
                            }
                        }
                    }

                    // Dialogs
                    if (showCalendar) {
                        JalaliCalendarDialog(lang, selectedDate, data, { changeDate(it) }, { showCalendar = false })
                    }
                    if (showSearch) {
                        GlobalSearchDialog(
                            lang = lang,
                            data = data,
                            onSelect = { hit ->
                                when (hit) {
                                    is SearchResult.TaskHit -> { changeDate(hit.task.date); activeTab = "daily"; editingTask = hit.task }
                                    is SearchResult.ReportHit -> { changeDate(hit.date); activeTab = "daily" }
                                    is SearchResult.InboxHit -> activeTab = "inbox"
                                    is SearchResult.HabitHit, is SearchResult.GoalHit -> activeTab = "goals"
                                }
                            },
                            onDismiss = { showSearch = false }
                        )
                    }
                    if (showTemplates) {
                        val dayTasks = data.tasks.filter { it.date == selectedDate }
                        DayTemplatesDialog(
                            lang = lang,
                            templates = data.dayTemplates,
                            currentDayTaskCount = dayTasks.size,
                            onSaveCurrentAsTemplate = { name ->
                                val tpl = DayTemplate(
                                    id = newId("tpl"), name = name, createdAt = Storage.nowIso(),
                                    items = dayTasks.map {
                                        TemplateTaskItem(newId("tt"), it.title, it.type, it.startTime, it.endTime, it.categoryId, it.priority, it.estimatedMinutes)
                                    }
                                )
                                updateData(data.copy(dayTemplates = data.dayTemplates + tpl))
                                toast(Loc.t(lang, "قالب ذخیره شد", "Template saved"))
                            },
                            onApplyTemplate = { tpl ->
                                val nowTs = Storage.nowIso()
                                val added = tpl.items.mapIndexed { idx, ti ->
                                    TaskItem(
                                        id = newId("task"), date = selectedDate, type = ti.type,
                                        startTime = ti.startTime, endTime = ti.endTime, title = ti.title,
                                        categoryId = ti.categoryId, priority = ti.priority,
                                        estimatedMinutes = ti.estimatedMinutes, sortOrder = data.tasks.size + idx,
                                        createdAt = nowTs, updatedAt = nowTs
                                    )
                                }
                                updateData(data.copy(tasks = data.tasks + added))
                                toast(Loc.t(lang, "قالب روی امروز اعمال شد", "Template applied"))
                            },
                            onDeleteTemplate = { tpl -> updateData(data.copy(dayTemplates = data.dayTemplates.filterNot { it.id == tpl.id })) },
                            onDismiss = { showTemplates = false }
                        )
                    }
                    yesterdayReview?.let { (undone, yIso) ->
                        YesterdayReviewDialog(
                            lang = lang,
                            undone = undone,
                            yesterdayIso = yIso,
                            onConfirm = { selected, removeOld ->
                                val nowTs = Storage.nowIso()
                                val tIso = Jalali.todayIso()
                                val moved = selected.map {
                                    it.copy(id = newId("task"), date = tIso, isDone = false, actualSeconds = 0, createdAt = nowTs, updatedAt = nowTs)
                                }
                                val selIds = selected.map { it.id }.toSet()
                                val base = if (removeOld) data.tasks.filterNot { selIds.contains(it.id) } else data.tasks
                                updateData(data.copy(tasks = base + moved))
                                toast(Loc.t(lang, "${Jalali.toPersianDigits(moved.size)} کار منتقل شد", "${moved.size} tasks moved"))
                            },
                            onDismiss = { yesterdayReview = null }
                        )
                    }
                    showExportForDate?.let { expDate ->
                        ExportDialog(
                            lang = lang,
                            activeDate = expDate,
                            onExportMarkdown = { s, e, t ->
                                pendingExportPayload = Exporter.buildMarkdown(lang, data, s, e, t) to "text/markdown"
                                createDocLauncher.launch("rooznegar-$s.md")
                            },
                            onExportIcs = { s, e ->
                                pendingExportPayload = Exporter.buildIcs(data, s, e) to "text/calendar"
                                createDocLauncher.launch("rooznegar-$s.ics")
                            },
                            onPrintPdf = { s, e, t ->
                                val html = Exporter.buildHtml(lang, data, s, e, t)
                                Exporter.printHtml(ctx, t, html)
                            },
                            onExportPlainJson = {
                                pendingExportPayload = Storage.serialize(data) to "application/json"
                                createDocLauncher.launch(Jalali.buildBackupFileName())
                            },
                            onExportEncryptedJson = {
                                pendingEncryptExport = Storage.serialize(data)
                            },
                            onDismiss = { showExportForDate = null }
                        )
                    }
                    if (showSetPinDialog) {
                        PassphraseDialog(
                            lang = lang,
                            title = Loc.t(lang, "تنظیم قفل برنامه", "Set App PIN / Passphrase"),
                            subtitle = Loc.t(lang, "با این رمز هنگام باز کردن برنامه از اطلاعات محافظت می‌شود.", "Protects access when opening Rooznegar."),
                            requireConfirm = true,
                            onConfirm = { pin ->
                                updateData(SecurityHelper.setAppLock(data, pin))
                                toast(Loc.t(lang, "قفل برنامه فعال شد", "App lock enabled"))
                            },
                            onDismiss = { showSetPinDialog = false }
                        )
                    }
                    pendingEncryptExport?.let { plainJson ->
                        PassphraseDialog(
                            lang = lang,
                            title = Loc.t(lang, "رمزگذاری فایل پشتیبان", "Encrypt Backup"),
                            subtitle = Loc.t(lang, "با AES-256-CBC + HMAC-SHA256 رمزگذاری می‌شود و در دسکتاپ هم باز می‌شود.", "Encrypted with AES-256-CBC + HMAC-SHA256 (compatible with desktop)."),
                            requireConfirm = true,
                            onConfirm = { pass ->
                                val enc = SecurityHelper.encryptBackupPayload(plainJson, pass)
                                pendingExportPayload = enc to "application/json"
                                createDocLauncher.launch(Jalali.buildBackupFileName().replace(".json", ".enc.json"))
                            },
                            onDismiss = { pendingEncryptExport = null }
                        )
                    }
                    pendingEncryptedImportRaw?.let { encRaw ->
                        PassphraseDialog(
                            lang = lang,
                            title = Loc.t(lang, "بازگشایی پشتیبان رمزگذاری‌شده", "Decrypt Backup"),
                            subtitle = Loc.t(lang, "گذرواژه فایل پشتیبان را وارد کن.", "Enter the passphrase for this encrypted backup."),
                            requireConfirm = false,
                            onConfirm = { pass ->
                                try {
                                    val plain = SecurityHelper.decryptBackupPayload(encRaw, pass)
                                    val imported = Storage.deserialize(plain)
                                    updateData(imported)
                                    toast(Loc.t(lang, "پشتیبان رمزگذاری‌شده بازیابی شد", "Encrypted backup restored"))
                                } catch (_: Exception) {
                                    toast(Loc.t(lang, "گذرواژه نادرست است یا فایل خراب است", "Wrong passphrase or corrupted file"))
                                }
                            },
                            onDismiss = { pendingEncryptedImportRaw = null }
                        )
                    }

                    val createType = creatingTaskType
                    if (createType != null) {
                        TaskEditorDialog(
                            lang = lang, initial = null, defaultDate = selectedDate, defaultType = createType,
                            categories = data.categories, goals = data.goals,
                            onSave = { created ->
                                val nowTs = Storage.nowIso()
                                updateData(data.copy(tasks = data.tasks + created.copy(createdAt = nowTs, updatedAt = nowTs, sortOrder = data.tasks.size)))
                            },
                            onDismiss = { creatingTaskType = null }
                        )
                    }
                    val editTask = editingTask
                    if (editTask != null) {
                        TaskEditorDialog(
                            lang = lang, initial = editTask, defaultDate = editTask.date,
                            categories = data.categories, goals = data.goals,
                            onSave = { updatedTask ->
                                updateData(data.copy(tasks = data.tasks.map {
                                    if (it.id == updatedTask.id) updatedTask.copy(updatedAt = Storage.nowIso()) else it
                                }))
                            },
                            onDelete = { toDelete -> updateData(data.copy(tasks = data.tasks.filterNot { it.id == toDelete.id })) },
                            onDismiss = { editingTask = null }
                        )
                    }
                }
            }
        }
    }
}

package ir.rooznegar.planner

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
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
import ir.rooznegar.planner.ui.components.FullDayTemplateEditorDialog
import ir.rooznegar.planner.ui.components.GlobalSearchDialog
import ir.rooznegar.planner.ui.components.InboxEditorDialog
import ir.rooznegar.planner.ui.components.JalaliCalendarDialog
import ir.rooznegar.planner.ui.components.PassphraseDialog
import ir.rooznegar.planner.ui.components.RecurrenceEditorDialog
import ir.rooznegar.planner.ui.components.RecurringDeleteChoiceDialog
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class RooznegarViewModel : ViewModel() {
    var initialized: Boolean = false
    val dataState = mutableStateOf(AppData())
    val isLockedState = mutableStateOf(false)
    val activeTabState = mutableStateOf("daily")
    val todayIsoState = mutableStateOf(Jalali.todayIso())
    val selectedDateState = mutableStateOf(Jalali.todayIso())

    val focusedTaskIdState = mutableStateOf<String?>(null)
    val focusModeState = mutableStateOf("stopwatch")
    val focusRunningState = mutableStateOf(false)
    val focusElapsedState = mutableIntStateOf(0)
    val focusRemainingState = mutableIntStateOf(25 * 60)
    var focusAnchorRealtimeMs: Long = 0L
    var focusAnchorElapsed: Int = 0
    var focusAnchorRemaining: Int = 0

    val pendingEncryptExportState = mutableStateOf<String?>(null)
    val pendingEncryptedImportRawState = mutableStateOf<String?>(null)
    val pendingExportPayloadState = mutableStateOf<Pair<String, String>?>(null)

    val lastSyncedStampState = mutableStateOf("")
    val lastCloudEtagState = mutableStateOf<String?>(null)
    val lastCloudErrorState = mutableStateOf("")
    val lastCloudRemoteUpdatedAtState = mutableStateOf("")
    val lastCloudRemoteTaskCountState = mutableStateOf<Int?>(null)
    val lastCloudMismatchState = mutableStateOf(false)
    val lastResumePullMsState = mutableLongStateOf(0L)
    var suppressNextLockOnStop: Boolean = false
    val syncMutex = Mutex()
    val persistMutex = Mutex()
}

class MainActivity : ComponentActivity() {
    private var widgetNewTaskSignal = mutableStateOf(false)
    private var widgetOpenTaskSignal = mutableStateOf<String?>(null)
    private var widgetOpenSettingsSignal = mutableStateOf(false)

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
        if (intent.getBooleanExtra(RooznegarWidgetProvider.EXTRA_OPEN_SETTINGS, false)) {
            widgetOpenSettingsSignal.value = true
            intent.removeExtra(RooznegarWidgetProvider.EXTRA_OPEN_SETTINGS)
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

        val vm = ViewModelProvider(this)[RooznegarViewModel::class.java]
        if (!vm.initialized) {
            var loaded = Storage.load(applicationContext)
            val beforeRecCount = loaded.tasks.size
            val today = Jalali.todayIso()
            val now = Storage.nowIso()
            loaded = PeriodHelper.ensureRecurringTasksForDate(loaded, today, now)
            loaded = PeriodHelper.ensureRecurringTasksForDate(loaded, Jalali.addDaysIso(today, 1), now)
            val recAdded = loaded.tasks.size != beforeRecCount
            val (backedUpData, _) = Storage.runAutoBackup(applicationContext, loaded, forceNow = false)
            loaded = backedUpData
            // Only write planner.json on startup when recurring rules actually added tasks (never bump updatedAt needlessly)
            if (recAdded) {
                Storage.save(applicationContext, loaded, preserveUpdatedAt = true)
            }
            ReminderScheduler.rescheduleAll(applicationContext, loaded)
            RooznegarWidgetProvider.scheduleAutoRefresh(applicationContext)

            vm.dataState.value = loaded
            vm.isLockedState.value = SecurityHelper.isAppLockEnabled(loaded)
            vm.todayIsoState.value = today
            vm.selectedDateState.value = today
            vm.lastSyncedStampState.value = loaded.updatedAt
            vm.lastCloudEtagState.value = loaded.getSetting("cloud_sync_etag", "").trim().takeIf { it.isNotEmpty() }
            vm.focusRemainingState.intValue = loaded.getIntSetting("pomodoro_focus_minutes", 25, 5, 120) * 60
            vm.initialized = true
        }

        setContent {
            val ctx = LocalContext.current
            val appCtx = ctx.applicationContext
            val scope = rememberCoroutineScope()
            var data by vm.dataState
            val lang = data.getSetting("language", "fa")
            val themeId = data.getSetting("theme", "paper")
            val palette = paletteById(themeId)

            var isLocked by vm.isLockedState
            var activeTab by vm.activeTabState
            var todayIso by vm.todayIsoState
            var selectedDate by vm.selectedDateState

            var showCalendar by remember { mutableStateOf(false) }
            var showSearch by remember { mutableStateOf(false) }
            var showTemplates by remember { mutableStateOf(false) }
            var showExportForDate by remember { mutableStateOf<String?>(null) }
            var yesterdayReview by remember { mutableStateOf<Pair<List<TaskItem>, String>?>(null) }

            var showSetPinDialog by remember { mutableStateOf(false) }
            var pendingPinVerifyAction by remember { mutableStateOf<String?>(null) } // "change" | "clear"
            var pendingEncryptExport by vm.pendingEncryptExportState
            var pendingEncryptedImportRaw by vm.pendingEncryptedImportRawState
            var pendingExportPayload by vm.pendingExportPayloadState // content, mime

            var editingTask by remember { mutableStateOf<TaskItem?>(null) }
            var creatingTaskType by remember { mutableStateOf<String?>(null) }
            var editingInbox by remember { mutableStateOf<InboxItem?>(null) }
            var editingRecurrence by remember { mutableStateOf<RecurrenceRule?>(null) }
            var pendingRecurringDelete by remember { mutableStateOf<TaskItem?>(null) }
            var editingTemplate by remember { mutableStateOf<DayTemplate?>(null) }
            var creatingEmptyTemplate by remember { mutableStateOf(false) }
            var autoBackupFiles by remember { mutableStateOf(emptyList<java.io.File>()) }
            var autoBackupCount by remember { mutableIntStateOf(0) }
            LaunchedEffect(Unit) {
                val files = withContext(Dispatchers.IO) { Storage.listAutoBackups(appCtx) }
                autoBackupFiles = files
                autoBackupCount = files.size
            }
            val snackbarHostState = remember { SnackbarHostState() }
            val latestData by rememberUpdatedState(data)

            // Focus / Pomodoro timer state (backed by ViewModel + monotonic clock anchor)
            var focusedTaskId by vm.focusedTaskIdState
            var focusMode by vm.focusModeState // stopwatch | pomodoro | short_break | long_break
            var focusRunning by vm.focusRunningState
            var focusElapsed by vm.focusElapsedState
            var focusRemaining by vm.focusRemainingState

            fun toast(msg: String) {
                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
            }

            var lastSyncedStamp by vm.lastSyncedStampState
            var lastCloudEtag by vm.lastCloudEtagState
            var lastCloudError by vm.lastCloudErrorState
            var lastCloudRemoteUpdatedAt by vm.lastCloudRemoteUpdatedAtState
            var lastCloudRemoteTaskCount by vm.lastCloudRemoteTaskCountState
            var lastCloudMismatch by vm.lastCloudMismatchState
            var lastResumePullMs by vm.lastResumePullMsState
            val syncMutex = vm.syncMutex
            val persistMutex = vm.persistMutex
            val lifecycleOwner = this@MainActivity

            fun updateData(next: AppData, preserveUpdatedAt: Boolean = false) {
                val stamped = if (preserveUpdatedAt) next else next.copy(updatedAt = Storage.nowIso())
                if (preserveUpdatedAt) lastSyncedStamp = stamped.updatedAt
                data = stamped
                scope.launch(Dispatchers.IO) {
                    persistMutex.withLock {
                        Storage.save(appCtx, stamped, preserveUpdatedAt = true)
                        RooznegarWidgetProvider.refreshAll(appCtx)
                        ReminderScheduler.rescheduleAll(appCtx, stamped)
                    }
                }
            }

            suspend fun saveSynced(nextData: AppData) {
                withContext(Dispatchers.IO) {
                    persistMutex.withLock {
                        Storage.save(appCtx, nextData, preserveUpdatedAt = true)
                        RooznegarWidgetProvider.refreshAll(appCtx)
                    }
                }
            }

            fun configuredDurationForMode(mode: String, src: AppData = latestData): Int = when (mode) {
                "short_break" -> src.getIntSetting("pomodoro_short_break_minutes", 5, 1, 30) * 60
                "long_break" -> src.getIntSetting("pomodoro_long_break_minutes", 15, 5, 60) * 60
                else -> src.getIntSetting("pomodoro_focus_minutes", 25, 5, 120) * 60
            }

            fun stopTimerIfTaskGone(nextData: AppData) {
                val fid = focusedTaskId ?: return
                val t = nextData.tasks.firstOrNull { it.id == fid }
                if (t == null || t.isDone) {
                    focusRunning = false
                    focusedTaskId = null
                    focusElapsed = 0
                    vm.focusAnchorElapsed = 0
                    focusRemaining = configuredDurationForMode(focusMode, nextData)
                    vm.focusAnchorRemaining = focusRemaining
                }
            }

            fun anchorFocusClock() {
                vm.focusAnchorRealtimeMs = SystemClock.elapsedRealtime()
                vm.focusAnchorElapsed = focusElapsed
                vm.focusAnchorRemaining = focusRemaining
            }

            fun flushFocusElapsed(stopTimer: Boolean = false, clearTask: Boolean = false) {
                val fid = focusedTaskId
                val sec = focusElapsed
                val isCountedMode = focusMode == "stopwatch" || focusMode == "pomodoro"
                if (fid != null && sec > 0 && isCountedMode) {
                    val cur = latestData
                    updateData(cur.copy(tasks = cur.tasks.map {
                        if (it.id == fid) it.copy(actualSeconds = it.actualSeconds + sec, updatedAt = Storage.nowIso()) else it
                    }))
                    focusElapsed = 0
                    vm.focusAnchorElapsed = 0
                }
                if (stopTimer) focusRunning = false
                if (clearTask) {
                    focusedTaskId = null
                    focusElapsed = 0
                    vm.focusAnchorElapsed = 0
                    focusRemaining = configuredDurationForMode(focusMode)
                    vm.focusAnchorRemaining = focusRemaining
                }
            }

            fun showDeltaUndo(message: String, undoTransform: (AppData) -> AppData) {
                scope.launch {
                    val res = snackbarHostState.showSnackbar(
                        message = message,
                        actionLabel = Loc.t(lang, "برگردان", "Undo"),
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        updateData(undoTransform(latestData))
                    }
                }
            }

            fun cleanDeleteCategory(src: AppData, cid: String): AppData = src.copy(
                categories = src.categories.filterNot { it.id == cid },
                tasks = src.tasks.map { if (it.categoryId == cid) it.copy(categoryId = null) else it },
                inboxItems = src.inboxItems.map { if (it.categoryId == cid) it.copy(categoryId = null) else it },
                recurrenceRules = src.recurrenceRules.map { if (it.categoryId == cid) it.copy(categoryId = null) else it },
                dayTemplates = src.dayTemplates.map { tpl ->
                    tpl.copy(items = tpl.items.map { if (it.categoryId == cid) it.copy(categoryId = null) else it })
                }
            )

            fun runSyncNow() {
                val url = latestData.getSetting("cloud_sync_url", "")
                val tok = latestData.getSetting("cloud_sync_token", "")
                if (url.isBlank() || tok.isBlank()) {
                    toast(Loc.t(lang, "ابتدا در تنظیمات آدرس سرور و SYNC_TOKEN را وارد کن", "Set Server URL & SYNC_TOKEN in Settings first"))
                    return
                }
                toast(Loc.t(lang, "در حال بروزرسانی…", "Syncing…"))
                scope.launch {
                    syncMutex.withLock {
                        val cur = latestData
                        val res = CloudSync.smartSync(cur, url, tok)
                        if (res.ok && res.direction == "pulled" && res.data != null) {
                            lastCloudEtag = res.etag
                            lastCloudError = ""
                            lastCloudMismatch = false
                            lastCloudRemoteUpdatedAt = res.remoteUpdatedAt ?: res.data.updatedAt
                            lastCloudRemoteTaskCount = res.remoteTaskCount ?: res.data.tasks.size
                            if (latestData.updatedAt == cur.updatedAt) {
                                stopTimerIfTaskGone(res.data)
                                updateData(res.data, preserveUpdatedAt = true)
                                toast(Loc.t(lang, "بروزرسانی شد (نسخه جدیدتر دریافت شد)", "Synced — newer version pulled"))
                            }
                        } else if (res.ok && res.direction == "pushed" && res.data != null) {
                            lastCloudEtag = res.etag
                            lastCloudError = ""
                            lastCloudMismatch = false
                            lastCloudRemoteUpdatedAt = res.remoteUpdatedAt ?: res.data.updatedAt
                            lastCloudRemoteTaskCount = res.remoteTaskCount ?: res.data.tasks.size
                            if (latestData.updatedAt == cur.updatedAt) {
                                lastSyncedStamp = res.data.updatedAt
                                data = res.data
                                saveSynced(res.data)
                            }
                            toast(Loc.t(lang, "بروزرسانی شد (تغییرات ارسال شد)", "Synced — changes pushed"))
                        } else if (res.ok) {
                            lastCloudEtag = res.etag
                            lastSyncedStamp = cur.updatedAt
                            lastCloudRemoteUpdatedAt = res.remoteUpdatedAt ?: ""
                            lastCloudRemoteTaskCount = res.remoteTaskCount
                            lastCloudMismatch = res.contentMismatch
                            lastCloudError = if (res.contentMismatch) res.message else ""
                            val stampedMeta = latestData.withSettings(
                                mapOf(
                                    "cloud_sync_etag" to (res.etag ?: ""),
                                    "cloud_sync_last" to Storage.nowIso()
                                )
                            )
                            data = stampedMeta
                            saveSynced(stampedMeta)
                            toast(res.message)
                        } else {
                            lastCloudMismatch = false
                            lastCloudError = Loc.t(lang, "خطای سینک: ", "Sync error: ") + res.message
                            toast(lastCloudError)
                        }
                    }
                }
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
                    syncMutex.withLock {
                        val cur = latestData
                        if (cur.updatedAt.isBlank() || cur.updatedAt == lastSyncedStamp) return@withLock
                        val res = CloudSync.push(cur, syncUrlSetting, syncTokSetting, lastCloudEtag)
                        if (res.ok && res.data != null) {
                            lastCloudEtag = res.etag
                            lastCloudError = ""
                            lastCloudMismatch = false
                            lastCloudRemoteUpdatedAt = res.remoteUpdatedAt ?: res.data.updatedAt
                            lastCloudRemoteTaskCount = res.remoteTaskCount ?: res.data.tasks.size
                            if (latestData.updatedAt == cur.updatedAt) {
                                lastSyncedStamp = res.data.updatedAt
                                data = res.data
                                saveSynced(res.data)
                            }
                        } else if (res.direction == "conflict") {
                            lastCloudEtag = res.etag
                            val merged = CloudSync.smartSync(latestData, syncUrlSetting, syncTokSetting)
                            if (merged.ok && latestData.updatedAt == cur.updatedAt) {
                                lastCloudEtag = merged.etag
                                lastCloudRemoteUpdatedAt = merged.remoteUpdatedAt ?: lastCloudRemoteUpdatedAt
                                lastCloudRemoteTaskCount = merged.remoteTaskCount ?: lastCloudRemoteTaskCount
                                if (merged.direction == "pulled" && merged.data != null) {
                                    lastCloudError = ""
                                    lastCloudMismatch = false
                                    stopTimerIfTaskGone(merged.data)
                                    updateData(merged.data, preserveUpdatedAt = true)
                                } else if (merged.direction == "pushed" && merged.data != null) {
                                    lastCloudError = ""
                                    lastCloudMismatch = false
                                    lastSyncedStamp = merged.data.updatedAt
                                    data = merged.data
                                    saveSynced(merged.data)
                                } else if (merged.direction == "unchanged") {
                                    lastSyncedStamp = cur.updatedAt
                                    lastCloudMismatch = merged.contentMismatch
                                    lastCloudError = if (merged.contentMismatch) merged.message else ""
                                }
                            } else if (!merged.ok) {
                                lastCloudMismatch = false
                                lastCloudError = Loc.t(lang, "خطای سینک خودکار: ", "Auto-sync error: ") + merged.message
                            }
                        } else {
                            lastCloudMismatch = false
                            lastCloudError = Loc.t(lang, "خطای ارسال خودکار: ", "Auto-push error: ") + res.message
                        }
                    }
                }
            }

            // Server-First: reload widget disk edits, re-lock on stop, pull on resume & handle midnight rollover
            DisposableEffect(lifecycleOwner, syncUrlSetting, syncTokSetting, syncAutoSetting) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP) {
                        if (!vm.suppressNextLockOnStop && SecurityHelper.isAppLockEnabled(latestData)) {
                            isLocked = true
                        }
                    } else if (event == Lifecycle.Event.ON_RESUME) {
                        vm.suppressNextLockOnStop = false
                        val realToday = Jalali.todayIso()
                        if (realToday != todayIso) {
                            val wasOnToday = (selectedDate == todayIso)
                            todayIso = realToday
                            if (wasOnToday) selectedDate = realToday
                            val cur = latestData
                            val nowIso = Storage.nowIso()
                            var next = PeriodHelper.ensureRecurringTasksForDate(cur, realToday, nowIso)
                            next = PeriodHelper.ensureRecurringTasksForDate(next, Jalali.addDaysIso(realToday, 1), nowIso)
                            if (next.tasks.size != cur.tasks.size) updateData(next, preserveUpdatedAt = true)
                            else scope.launch(Dispatchers.IO) { RooznegarWidgetProvider.refreshAll(appCtx) }
                        } else {
                            scope.launch(Dispatchers.IO) { RooznegarWidgetProvider.scheduleAutoRefresh(appCtx) }
                        }
                        // Reconcile edits written directly to disk by the Home Screen Widget
                        scope.launch {
                            val disk = withContext(Dispatchers.IO) {
                                persistMutex.withLock { Storage.load(appCtx) }
                            }
                            val curLocal = latestData
                            val diskMs = CloudSync.parseIsoUtcMs(disk.updatedAt)
                            val localMs = CloudSync.parseIsoUtcMs(curLocal.updatedAt)
                            if (diskMs > localMs) {
                                stopTimerIfTaskGone(disk)
                                data = disk
                                lastSyncedStamp = disk.updatedAt
                            }
                            if (syncAutoSetting && syncUrlSetting.isNotBlank() && syncTokSetting.isNotBlank()) {
                                val nowMs = System.currentTimeMillis()
                                if (nowMs - lastResumePullMs > 10_000L) {
                                    lastResumePullMs = nowMs
                                    syncMutex.withLock {
                                        val cur = latestData
                                        val res = CloudSync.smartSync(cur, syncUrlSetting, syncTokSetting)
                                        if (res.ok && res.direction == "pulled" && res.data != null && latestData.updatedAt == cur.updatedAt) {
                                            lastCloudEtag = res.etag
                                            lastCloudError = ""
                                            lastCloudMismatch = false
                                            lastCloudRemoteUpdatedAt = res.remoteUpdatedAt ?: res.data.updatedAt
                                            lastCloudRemoteTaskCount = res.remoteTaskCount ?: res.data.tasks.size
                                            stopTimerIfTaskGone(res.data)
                                            updateData(res.data, preserveUpdatedAt = true)
                                        } else if (res.ok && res.direction == "pushed" && res.data != null && latestData.updatedAt == cur.updatedAt) {
                                            lastCloudEtag = res.etag
                                            lastCloudError = ""
                                            lastCloudMismatch = false
                                            lastCloudRemoteUpdatedAt = res.remoteUpdatedAt ?: res.data.updatedAt
                                            lastCloudRemoteTaskCount = res.remoteTaskCount ?: res.data.tasks.size
                                            lastSyncedStamp = res.data.updatedAt
                                            data = res.data
                                            saveSynced(res.data)
                                        } else if (res.ok) {
                                            lastCloudEtag = res.etag
                                            lastSyncedStamp = cur.updatedAt
                                            lastCloudRemoteUpdatedAt = res.remoteUpdatedAt ?: ""
                                            lastCloudRemoteTaskCount = res.remoteTaskCount
                                            lastCloudMismatch = res.contentMismatch
                                            lastCloudError = if (res.contentMismatch) res.message else ""
                                        } else {
                                            lastCloudMismatch = false
                                            lastCloudError = Loc.t(lang, "خطای سینک خودکار: ", "Auto-sync error: ") + res.message
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            // Auto cloud sync every 1 minute (uses latestData + Mutex — never stale!)
            LaunchedEffect(syncUrlSetting, syncTokSetting, syncAutoSetting) {
                if (syncAutoSetting && syncUrlSetting.isNotBlank() && syncTokSetting.isNotBlank()) {
                    while (true) {
                        delay(60_000L)
                        syncMutex.withLock {
                            val cur = latestData
                            val res = CloudSync.smartSync(cur, syncUrlSetting, syncTokSetting)
                            if (res.ok && res.direction == "pulled" && res.data != null && latestData.updatedAt == cur.updatedAt) {
                                lastCloudEtag = res.etag
                                lastCloudError = ""
                                lastCloudMismatch = false
                                lastCloudRemoteUpdatedAt = res.remoteUpdatedAt ?: res.data.updatedAt
                                lastCloudRemoteTaskCount = res.remoteTaskCount ?: res.data.tasks.size
                                stopTimerIfTaskGone(res.data)
                                updateData(res.data, preserveUpdatedAt = true)
                            } else if (res.ok && res.direction == "pushed" && res.data != null && latestData.updatedAt == cur.updatedAt) {
                                lastCloudEtag = res.etag
                                lastCloudError = ""
                                lastCloudMismatch = false
                                lastCloudRemoteUpdatedAt = res.remoteUpdatedAt ?: res.data.updatedAt
                                lastCloudRemoteTaskCount = res.remoteTaskCount ?: res.data.tasks.size
                                lastSyncedStamp = res.data.updatedAt
                                data = res.data
                                saveSynced(res.data)
                            } else if (res.ok) {
                                lastCloudEtag = res.etag
                                lastSyncedStamp = cur.updatedAt
                                lastCloudRemoteUpdatedAt = res.remoteUpdatedAt ?: ""
                                lastCloudRemoteTaskCount = res.remoteTaskCount
                                lastCloudMismatch = res.contentMismatch
                                lastCloudError = if (res.contentMismatch) res.message else ""
                            } else {
                                lastCloudMismatch = false
                                lastCloudError = Loc.t(lang, "خطای سینک خودکار: ", "Auto-sync error: ") + res.message
                            }
                        }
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
            LaunchedEffect(isLocked) {
                if (!isLocked && Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    vm.suppressNextLockOnStop = true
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
            LaunchedEffect(widgetOpenSettingsSignal.value) {
                if (widgetOpenSettingsSignal.value) {
                    activeTab = "settings"
                    widgetOpenSettingsSignal.value = false
                }
            }

            // Timer ticker (monotonic clock anchor + latestData — immune to stale closures & screen-off drift)
            LaunchedEffect(focusRunning, focusedTaskId, focusMode) {
                if (focusRunning && focusedTaskId != null) {
                    if (vm.focusAnchorRealtimeMs <= 0L) anchorFocusClock()
                    while (focusRunning && focusedTaskId != null) {
                        val deltaSec = ((SystemClock.elapsedRealtime() - vm.focusAnchorRealtimeMs) / 1000L).toInt().coerceAtLeast(0)
                        if (focusMode == "stopwatch") {
                            focusElapsed = vm.focusAnchorElapsed + deltaSec
                        } else {
                            val rem = (vm.focusAnchorRemaining - deltaSec).coerceAtLeast(0)
                            val advanced = (vm.focusAnchorRemaining - rem).coerceAtLeast(0)
                            focusRemaining = rem
                            if (focusMode == "pomodoro") {
                                focusElapsed = vm.focusAnchorElapsed + advanced
                            }
                            if (rem <= 0) {
                                focusRunning = false
                                val isBreak = focusMode == "short_break" || focusMode == "long_break"
                                val cur = latestData
                                val msg = if (isBreak) Loc.t(lang, "استراحت تمام شد! آماده شروع تمرکز هستی؟", "Break finished! Ready to focus?")
                                else Loc.t(lang, "پومودورو تمام شد! زمان روی کار ذخیره شد.", "Pomodoro complete! Time saved.")
                                if (!isBreak && focusElapsed > 0) {
                                    val fid = focusedTaskId
                                    val sec = focusElapsed
                                    updateData(cur.copy(tasks = cur.tasks.map {
                                        if (it.id == fid) it.copy(actualSeconds = it.actualSeconds + sec, updatedAt = Storage.nowIso()) else it
                                    }))
                                    focusElapsed = 0
                                    vm.focusAnchorElapsed = 0
                                }
                                vm.focusAnchorRealtimeMs = 0L
                                toast(msg)
                                if (cur.getSetting("reminders_enabled", "1") == "1") {
                                    ReminderScheduler.showImmediate(ctx, Loc.t(lang, "روزنگار", "Rooznegar"), msg)
                                }
                                break
                            }
                        }
                        delay(500L)
                    }
                } else {
                    vm.focusAnchorRealtimeMs = 0L
                }
            }

            // Export file launcher (off main thread)
            val createDocLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("*/*")
            ) { uri ->
                val payload = pendingExportPayload
                pendingExportPayload = null
                if (uri != null && payload != null) {
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            try {
                                val stream = appCtx.contentResolver.openOutputStream(uri) ?: return@withContext false
                                stream.use { out ->
                                    out.write(payload.first.toByteArray(Charsets.UTF_8))
                                }
                                true
                            } catch (_: Exception) {
                                false
                            }
                        }
                        toast(
                            if (ok) Loc.t(lang, "فایل با موفقیت ذخیره شد", "File exported successfully")
                            else Loc.t(lang, "خطا در ذخیره‌سازی فایل", "Export failed")
                        )
                    }
                }
            }

            // Import JSON launcher (off main thread + 10 MiB cap + strict schema + safety backup)
            val importLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        val readRes = withContext(Dispatchers.IO) {
                            try {
                                appCtx.contentResolver.openInputStream(uri)?.use { ins ->
                                    val maxBytes = 10 * 1024 * 1024
                                    val bos = java.io.ByteArrayOutputStream()
                                    val buf = ByteArray(8192)
                                    var total = 0
                                    while (true) {
                                        val n = ins.read(buf)
                                        if (n <= 0) break
                                        total += n
                                        if (total > maxBytes) throw IllegalArgumentException("File too large")
                                        bos.write(buf, 0, n)
                                    }
                                    bos.toByteArray().toString(Charsets.UTF_8)
                                }
                            } catch (_: Exception) {
                                null
                            }
                        }
                        if (readRes == null) {
                            toast(Loc.t(lang, "فایل پشتیبان معتبر نیست یا بیش از حد بزرگ است", "Invalid or oversized backup file"))
                            return@launch
                        }
                        if (SecurityHelper.isEncryptedEnvelope(readRes)) {
                            pendingEncryptedImportRaw = readRes
                        } else {
                            val imported = withContext(Dispatchers.Default) {
                                try {
                                    Storage.preserveLocalOnlySettings(latestData, Storage.deserialize(readRes, strictSchema = true))
                                } catch (_: Exception) {
                                    null
                                }
                            }
                            if (imported == null) {
                                toast(Loc.t(lang, "فایل پشتیبان معتبر نیست", "Invalid backup file"))
                            } else {
                                withContext(Dispatchers.IO) { Storage.createSafetyBackup(appCtx, "pre-import") }
                                updateData(imported)
                                toast(Loc.t(lang, "اطلاعات با موفقیت بازیابی شد", "Backup imported"))
                            }
                        }
                    }
                }
            }

            RooznegarTheme(palette = palette, lang = lang) {
                if (isLocked) {
                    AppLockScreen(
                        lang = lang,
                        onUnlockAttempt = { candidate, done ->
                            scope.launch {
                                val ok = withContext(Dispatchers.Default) {
                                    SecurityHelper.verifyAppLock(latestData, candidate)
                                }
                                if (ok) isLocked = false
                                done(ok)
                            }
                        }
                    )
                } else {
                    Scaffold(
                        containerColor = palette.bg,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                                    onSyncNow = { runSyncNow() },
                                    onOpenCalendar = { showCalendar = true },
                                    onOpenSearch = { showSearch = true },
                                    onOpenTemplates = { showTemplates = true },
                                    onOpenExport = { showExportForDate = selectedDate },
                                    onOpenYesterdayReview = { list, yIso -> yesterdayReview = list to yIso },
                                    onAddTask = { creatingTaskType = it },
                                    onEditTask = { editingTask = it },
                                    onToggleTask = { task ->
                                        val nextDone = !task.isDone
                                        if (nextDone && focusedTaskId == task.id) {
                                            flushFocusElapsed(stopTimer = true, clearTask = true)
                                        }
                                        val cur = latestData
                                        updateData(cur.copy(tasks = cur.tasks.map {
                                            if (it.id == task.id) it.copy(isDone = nextDone, updatedAt = Storage.nowIso()) else it
                                        }))
                                    },
                                    onMoveTaskOrder = { task, delta ->
                                        val ordered = data.tasks.filter { it.date == task.date && it.type != "hourly" }.sortedBy { it.sortOrder }.toMutableList()
                                        val idx = ordered.indexOfFirst { it.id == task.id }
                                        val swapIdx = idx + delta
                                        if (idx >= 0 && swapIdx in ordered.indices) {
                                            val tmp = ordered[idx]
                                            ordered[idx] = ordered[swapIdx]
                                            ordered[swapIdx] = tmp
                                            val newOrders = ordered.mapIndexed { i, t -> t.id to i }.toMap()
                                            updateData(data.copy(tasks = data.tasks.map { t ->
                                                newOrders[t.id]?.let { t.copy(sortOrder = it, updatedAt = Storage.nowIso()) } ?: t
                                            }))
                                        }
                                    },
                                    onCarryOrMove = { task, targetDate, keepCopy ->
                                        val prevDate = task.date
                                        if (prevDate == targetDate) return@DailyScreen
                                        val nowIso = Storage.nowIso()
                                        if (!keepCopy) {
                                            // Move in-place (single item across Categories)
                                            val prevRecId = task.recurrenceId
                                            val prevStarred = task.isStarred
                                            val prevCarriedDate = task.carriedToDate
                                            val prevCarriedId = task.carriedToTaskId
                                            val nextRules = if (!prevRecId.isNullOrBlank()) {
                                                data.recurrenceRules.map { r ->
                                                    if (r.id == prevRecId) r.copy(excludedDates = (r.excludedDates + prevDate).distinct()) else r
                                                }
                                            } else data.recurrenceRules
                                            val targetStarredCount = data.tasks.count { it.date == targetDate && it.isStarred && it.id != task.id }
                                            val keepStar = prevStarred && targetStarredCount < 3
                                            updateData(data.copy(
                                                tasks = data.tasks.map {
                                                    if (it.id == task.id) it.copy(
                                                        date = targetDate,
                                                        recurrenceId = null,
                                                        isStarred = keepStar,
                                                        carriedToDate = null,
                                                        carriedToTaskId = null,
                                                        updatedAt = nowIso
                                                    ) else it
                                                },
                                                recurrenceRules = nextRules
                                            ))
                                            showDeltaUndo(
                                                Loc.t(lang, "به ${Jalali.formatShort(targetDate, Loc.isRtl(lang))} منتقل شد", "Moved to ${Jalali.formatShort(targetDate, Loc.isRtl(lang))}")
                                            ) { cur ->
                                                val revertedRules = if (!prevRecId.isNullOrBlank()) {
                                                    cur.recurrenceRules.map { r ->
                                                        if (r.id == prevRecId) r.copy(excludedDates = r.excludedDates.filterNot { it == prevDate }) else r
                                                    }
                                                } else cur.recurrenceRules
                                                cur.copy(
                                                    tasks = cur.tasks.map {
                                                        if (it.id == task.id) it.copy(
                                                            date = prevDate,
                                                            recurrenceId = prevRecId,
                                                            isStarred = prevStarred,
                                                            carriedToDate = prevCarriedDate,
                                                            carriedToTaskId = prevCarriedId,
                                                            updatedAt = Storage.nowIso()
                                                        ) else it
                                                    },
                                                    recurrenceRules = revertedRules
                                                )
                                            }
                                        } else {
                                            // Copy & link (Option 3: keep history on old day, hide old copy in Categories by default)
                                            val newTaskId = ir.rooznegar.planner.model.newId("task")
                                            val nextOrder = (data.tasks.filter { it.date == targetDate && it.type == task.type }.maxOfOrNull { it.sortOrder } ?: -1) + 1
                                            val copiedSubs = task.subtasks.map { s ->
                                                s.copy(id = ir.rooznegar.planner.model.newId("sub"), isDone = false)
                                            }
                                            val newTask = ir.rooznegar.planner.model.TaskItem(
                                                id = newTaskId,
                                                date = targetDate,
                                                type = task.type,
                                                startTime = if (task.type == "hourly") task.startTime else null,
                                                endTime = if (task.type == "hourly") task.endTime else null,
                                                title = task.title,
                                                isDone = false,
                                                categoryId = task.categoryId,
                                                goalId = task.goalId,
                                                resultNote = "",
                                                priority = task.priority,
                                                isStarred = false,
                                                estimatedMinutes = task.estimatedMinutes,
                                                actualSeconds = 0,
                                                subtasks = copiedSubs,
                                                sortOrder = nextOrder,
                                                createdAt = nowIso,
                                                updatedAt = nowIso
                                            )
                                            val prevCarriedDate = task.carriedToDate
                                            val prevCarriedId = task.carriedToTaskId
                                            updateData(data.copy(
                                                tasks = data.tasks.map {
                                                    if (it.id == task.id) it.copy(
                                                        carriedToDate = targetDate,
                                                        carriedToTaskId = newTaskId,
                                                        updatedAt = nowIso
                                                    ) else it
                                                } + newTask
                                            ))
                                            showDeltaUndo(
                                                Loc.t(lang, "کپی لینک‌شده در ${Jalali.formatShort(targetDate, Loc.isRtl(lang))} ثبت شد", "Linked copy created for ${Jalali.formatShort(targetDate, Loc.isRtl(lang))}")
                                            ) { cur ->
                                                cur.copy(
                                                    tasks = cur.tasks.filterNot { it.id == newTaskId }.map {
                                                        if (it.id == task.id) it.copy(
                                                            carriedToDate = prevCarriedDate,
                                                            carriedToTaskId = prevCarriedId,
                                                            updatedAt = Storage.nowIso()
                                                        ) else it
                                                    }
                                                )
                                            }
                                        }
                                    },
                                    onStartFocus = { task ->
                                        if (focusedTaskId == task.id) {
                                            if (focusRunning) {
                                                focusRunning = false
                                                vm.focusAnchorRealtimeMs = 0L
                                            } else {
                                                if (focusMode != "stopwatch" && focusRemaining <= 0) {
                                                    focusRemaining = configuredDurationForMode(focusMode)
                                                }
                                                anchorFocusClock()
                                                focusRunning = true
                                            }
                                        } else {
                                            flushFocusElapsed(stopTimer = true, clearTask = false)
                                            focusedTaskId = task.id
                                            focusMode = "stopwatch"
                                            focusElapsed = 0
                                            anchorFocusClock()
                                            focusRunning = true
                                        }
                                    },
                                    onChangeFocusMode = { mode ->
                                        if (focusMode != mode) {
                                            flushFocusElapsed(stopTimer = true, clearTask = false)
                                            focusMode = mode
                                            focusElapsed = 0
                                            focusRemaining = configuredDurationForMode(mode)
                                            vm.focusAnchorElapsed = 0
                                            vm.focusAnchorRemaining = focusRemaining
                                            vm.focusAnchorRealtimeMs = 0L
                                        }
                                    },
                                    onPauseResumeFocus = {
                                        if (focusRunning) {
                                            focusRunning = false
                                            vm.focusAnchorRealtimeMs = 0L
                                        } else if (focusedTaskId != null) {
                                            if (focusMode != "stopwatch" && focusRemaining <= 0) {
                                                focusRemaining = configuredDurationForMode(focusMode)
                                            }
                                            anchorFocusClock()
                                            focusRunning = true
                                        }
                                    },
                                    onStopFocus = {
                                        val hadTime = focusElapsed > 0 && (focusMode == "stopwatch" || focusMode == "pomodoro")
                                        flushFocusElapsed(stopTimer = true, clearTask = true)
                                        if (hadTime) toast(Loc.t(lang, "زمان تمرکز ذخیره شد", "Focus time saved"))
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
                                    categories = data.categories,
                                    onAdd = { title, note ->
                                        val nowTs = Storage.nowIso()
                                        updateData(data.copy(inboxItems = data.inboxItems + InboxItem(id = newId("inb"), title = title, note = note, createdAt = nowTs, updatedAt = nowTs)))
                                    },
                                    onEdit = { editingInbox = it },
                                    onMoveToDate = { item, targetDate ->
                                        val nowTs = Storage.nowIso()
                                        val task = TaskItem(
                                            id = newId("task"), date = targetDate, type = "free",
                                            title = item.title, categoryId = item.categoryId, priority = item.priority,
                                            resultNote = item.note, subtasks = item.subtasks, createdAt = nowTs, updatedAt = nowTs
                                        )
                                        updateData(data.copy(inboxItems = data.inboxItems.filterNot { it.id == item.id }, tasks = data.tasks + task))
                                        showDeltaUndo(Loc.t(lang, "منتقل شد به ${Jalali.formatShort(targetDate, true)}", "Moved to ${Jalali.formatShort(targetDate, false)}")) { cur ->
                                            cur.copy(
                                                inboxItems = if (cur.inboxItems.any { it.id == item.id }) cur.inboxItems else cur.inboxItems + item,
                                                tasks = cur.tasks.filterNot { it.id == task.id }
                                            )
                                        }
                                    },
                                    onDelete = { item ->
                                        updateData(data.copy(inboxItems = data.inboxItems.filterNot { it.id == item.id }))
                                        showDeltaUndo(Loc.t(lang, "از صندوق حذف شد", "Removed from inbox")) { cur ->
                                            if (cur.inboxItems.any { it.id == item.id }) cur else cur.copy(inboxItems = cur.inboxItems + item)
                                        }
                                    }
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
                                    onDeleteGoal = { g ->
                                        val linkedTaskIds = data.tasks.filter { it.goalId == g.id }.map { it.id }.toSet()
                                        val linkedRuleIds = data.recurrenceRules.filter { it.goalId == g.id }.map { it.id }.toSet()
                                        updateData(data.copy(
                                            goals = data.goals.filterNot { it.id == g.id },
                                            tasks = data.tasks.map { if (it.goalId == g.id) it.copy(goalId = null) else it },
                                            recurrenceRules = data.recurrenceRules.map { if (it.goalId == g.id) it.copy(goalId = null) else it }
                                        ))
                                        showDeltaUndo(Loc.t(lang, "هدف حذف شد", "Goal deleted")) { cur ->
                                            cur.copy(
                                                goals = if (cur.goals.any { it.id == g.id }) cur.goals else cur.goals + g,
                                                tasks = cur.tasks.map { if (it.id in linkedTaskIds) it.copy(goalId = g.id) else it },
                                                recurrenceRules = cur.recurrenceRules.map { if (it.id in linkedRuleIds) it.copy(goalId = g.id) else it }
                                            )
                                        }
                                    },
                                    onAddHabit = { title, color ->
                                        updateData(data.copy(habits = data.habits + HabitItem(id = newId("hab"), title = title, color = color, sortOrder = data.habits.size, createdAt = Storage.nowIso())))
                                    },
                                    onToggleHabitDate = { hid, iso ->
                                        updateData(data.copy(habitLogs = HabitHelper.toggle(data.habitLogs, hid, iso)))
                                    },
                                    onDeleteHabit = { h ->
                                        val removedDates = data.habitLogs.filterValues { h.id in it }.keys.toSet()
                                        val cleanLogs = data.habitLogs.mapValues { (_, list) -> list.filterNot { it == h.id } }.filterValues { it.isNotEmpty() }
                                        updateData(data.copy(habits = data.habits.filterNot { it.id == h.id }, habitLogs = cleanLogs))
                                        showDeltaUndo(Loc.t(lang, "عادت حذف شد", "Habit deleted")) { cur ->
                                            val restoredLogs = cur.habitLogs.toMutableMap()
                                            removedDates.forEach { d ->
                                                val list = (restoredLogs[d].orEmpty() + h.id).distinct()
                                                restoredLogs[d] = list
                                            }
                                            cur.copy(
                                                habits = if (cur.habits.any { it.id == h.id }) cur.habits else cur.habits + h,
                                                habitLogs = restoredLogs
                                            )
                                        }
                                    },
                                    onAddRecurrence = { title, type, startTime, endTime, days ->
                                        val rule = RecurrenceRule(
                                            id = newId("rec"), title = title, type = type,
                                            startTime = startTime, endTime = endTime, daysOfWeek = days,
                                            startDate = Jalali.todayIso(), isActive = true, createdAt = Storage.nowIso()
                                        )
                                        var next = data.copy(recurrenceRules = data.recurrenceRules + rule)
                                        val nowRec = Storage.nowIso()
                                        val todayRec = Jalali.todayIso()
                                        next = PeriodHelper.ensureRecurringTasksForDate(next, selectedDate, nowRec)
                                        next = PeriodHelper.ensureRecurringTasksForDate(next, todayRec, nowRec)
                                        next = PeriodHelper.ensureRecurringTasksForDate(next, Jalali.addDaysIso(todayRec, 1), nowRec)
                                        updateData(next)
                                        toast(Loc.t(lang, "قانون تکرار ثبت شد", "Recurring rule added"))
                                    },
                                    onEditRecurrence = { editingRecurrence = it },
                                    onToggleRecurrenceActive = { rule ->
                                        updateData(data.copy(recurrenceRules = data.recurrenceRules.map {
                                            if (it.id == rule.id) it.copy(isActive = !it.isActive) else it
                                        }))
                                    },
                                    onDeleteRecurrence = { rule ->
                                        val linkedTaskIds = data.tasks.filter { it.recurrenceId == rule.id }.map { it.id }.toSet()
                                        updateData(data.copy(
                                            recurrenceRules = data.recurrenceRules.filterNot { it.id == rule.id },
                                            tasks = data.tasks.map { if (it.recurrenceId == rule.id) it.copy(recurrenceId = null) else it }
                                        ))
                                        showDeltaUndo(Loc.t(lang, "قانون تکرار حذف شد", "Rule deleted")) { cur ->
                                            cur.copy(
                                                recurrenceRules = if (cur.recurrenceRules.any { it.id == rule.id }) cur.recurrenceRules else cur.recurrenceRules + rule,
                                                tasks = cur.tasks.map { if (it.id in linkedTaskIds) it.copy(recurrenceId = rule.id) else it }
                                            )
                                        }
                                    },
                                    onJumpToTaskDate = { d ->
                                        changeDate(d)
                                        activeTab = "daily"
                                    },
                                    onAddCategory = { name, color ->
                                        updateData(data.copy(categories = data.categories + CategoryItem(id = newId("cat"), name = name, color = color, sortOrder = data.categories.size, createdAt = Storage.nowIso())))
                                    },
                                    onDeleteCategory = { cid ->
                                        val removedCat = data.categories.firstOrNull { it.id == cid }
                                        val linkedTasks = data.tasks.filter { it.categoryId == cid }.map { it.id }.toSet()
                                        val linkedInbox = data.inboxItems.filter { it.categoryId == cid }.map { it.id }.toSet()
                                        val linkedRules = data.recurrenceRules.filter { it.categoryId == cid }.map { it.id }.toSet()
                                        val linkedTplItems = data.dayTemplates.flatMap { it.items }.filter { it.categoryId == cid }.map { it.id }.toSet()
                                        updateData(cleanDeleteCategory(data, cid))
                                        if (removedCat != null) {
                                            showDeltaUndo(Loc.t(lang, "دسته‌بندی حذف شد", "Category deleted")) { cur ->
                                                cur.copy(
                                                    categories = if (cur.categories.any { it.id == cid }) cur.categories else cur.categories + removedCat,
                                                    tasks = cur.tasks.map { if (it.id in linkedTasks) it.copy(categoryId = cid) else it },
                                                    inboxItems = cur.inboxItems.map { if (it.id in linkedInbox) it.copy(categoryId = cid) else it },
                                                    recurrenceRules = cur.recurrenceRules.map { if (it.id in linkedRules) it.copy(categoryId = cid) else it },
                                                    dayTemplates = cur.dayTemplates.map { tpl ->
                                                        tpl.copy(items = tpl.items.map { if (it.id in linkedTplItems) it.copy(categoryId = cid) else it })
                                                    }
                                                )
                                            }
                                        }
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
                                    onUpdateSettings = { pairs ->
                                        val onlyLocal = pairs.keys.isNotEmpty() && pairs.keys.all { Storage.isLocalOnlySettingKey(it) }
                                        updateData(data.withSettings(pairs), preserveUpdatedAt = onlyLocal)
                                        if (pairs.keys.any { it == "widget_auto_refresh_minutes" }) {
                                            scope.launch(Dispatchers.IO) {
                                                RooznegarWidgetProvider.scheduleAutoRefresh(appCtx)
                                            }
                                        }
                                    },
                                    onAddCategory = { name, color ->
                                        updateData(data.copy(categories = data.categories + CategoryItem(id = newId("cat"), name = name, color = color, sortOrder = data.categories.size, createdAt = Storage.nowIso())))
                                    },
                                    onDeleteCategory = { cid -> updateData(cleanDeleteCategory(data, cid)) },
                                    onSetPinClick = {
                                        if (SecurityHelper.isAppLockEnabled(data)) {
                                            pendingPinVerifyAction = "change"
                                        } else {
                                            showSetPinDialog = true
                                        }
                                    },
                                    onClearPinClick = {
                                        if (SecurityHelper.isAppLockEnabled(data)) {
                                            pendingPinVerifyAction = "clear"
                                        } else {
                                            updateData(SecurityHelper.clearAppLock(data))
                                            toast(Loc.t(lang, "قفل برنامه حذف شد", "App lock disabled"))
                                        }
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
                                        scope.launch {
                                            val (next, f, list) = withContext(Dispatchers.IO) {
                                                val pair = Storage.runAutoBackup(appCtx, latestData, forceNow = true)
                                                Triple(pair.first, pair.second, Storage.listAutoBackups(appCtx))
                                            }
                                            val abDate = next.getSetting("last_auto_backup_date", "")
                                            val abAt = next.getSetting("last_auto_backup_at", "")
                                            if (abDate.isNotBlank() || abAt.isNotBlank()) {
                                                updateData(
                                                    latestData.withSettings(mapOf("last_auto_backup_date" to abDate, "last_auto_backup_at" to abAt)),
                                                    preserveUpdatedAt = true
                                                )
                                            }
                                            autoBackupFiles = list
                                            autoBackupCount = list.size
                                            if (f != null) toast(Loc.t(lang, "پشتیبان خودکار ذخیره شد", "Auto-backup saved"))
                                        }
                                    },
                                    autoBackupFiles = autoBackupFiles,
                                    onRestoreAutoBackup = { file ->
                                        scope.launch {
                                            val prevSnap = latestData
                                            val restored = withContext(Dispatchers.IO) {
                                                try {
                                                    val parsed = Storage.deserialize(file.readText(Charsets.UTF_8), strictSchema = true)
                                                    Storage.createSafetyBackup(appCtx, "pre-restore")
                                                    Storage.preserveLocalOnlySettings(prevSnap, parsed)
                                                } catch (_: Exception) {
                                                    null
                                                }
                                            }
                                            if (restored == null) {
                                                toast(Loc.t(lang, "خطا در بازیابی بکاپ", "Restore failed"))
                                            } else {
                                                stopTimerIfTaskGone(restored)
                                                updateData(restored)
                                                showDeltaUndo(Loc.t(lang, "نسخه پشتیبان بازیابی شد", "Snapshot restored")) { prevSnap }
                                            }
                                        }
                                    },
                                    lastCloudError = lastCloudError,
                                    lastCloudMismatch = lastCloudMismatch,
                                    lastCloudRemoteUpdatedAt = lastCloudRemoteUpdatedAt,
                                    lastCloudRemoteTaskCount = lastCloudRemoteTaskCount,
                                    onCloudSyncAction = { mode, url, token ->
                                        val cleanUrl = CloudSync.normalizeBaseUrl(url)
                                        val cleanTok = CloudSync.cleanToken(token)
                                        if (cleanUrl.isBlank() || cleanTok.isBlank()) {
                                            val msg = if (url.isNotBlank() && cleanUrl.isBlank())
                                                Loc.t(lang, "آدرس سرور نامعتبر است (فقط HTTPS مجاز است)", "Invalid server URL (HTTPS required)")
                                            else Loc.t(lang, "آدرس سرور و SYNC_TOKEN را وارد کن", "Enter Server URL & SYNC_TOKEN")
                                            toast(msg)
                                        } else {
                                            val prevSyncedStamp = lastSyncedStamp
                                            val prevNormUrl = CloudSync.normalizeBaseUrl(latestData.getSetting("cloud_sync_url", ""))
                                            val urlChanged = !prevNormUrl.equals(cleanUrl, ignoreCase = true)
                                            val credUpdates = mutableMapOf("cloud_sync_url" to cleanUrl, "cloud_sync_token" to cleanTok)
                                            if (urlChanged) {
                                                lastCloudEtag = null
                                                lastCloudRemoteUpdatedAt = ""
                                                lastCloudRemoteTaskCount = null
                                                lastCloudError = ""
                                                lastCloudMismatch = false
                                                credUpdates["cloud_sync_etag"] = ""
                                                credUpdates["cloud_sync_last"] = ""
                                            }
                                            val savedCreds = latestData.withSettings(credUpdates)
                                            updateData(savedCreds, preserveUpdatedAt = true)
                                            lastSyncedStamp = prevSyncedStamp
                                            scope.launch {
                                                syncMutex.withLock {
                                                    val cur = latestData
                                                    val res = when (mode) {
                                                        "push" -> CloudSync.push(cur, cleanUrl, cleanTok, lastCloudEtag)
                                                        "pull" -> CloudSync.pull(cur, cleanUrl, cleanTok)
                                                        else -> CloudSync.smartSync(cur, cleanUrl, cleanTok)
                                                    }
                                                    if (res.ok && res.data != null) {
                                                        lastCloudEtag = res.etag
                                                        lastCloudError = ""
                                                        lastCloudMismatch = false
                                                        lastCloudRemoteUpdatedAt = res.remoteUpdatedAt ?: res.data.updatedAt
                                                        lastCloudRemoteTaskCount = res.remoteTaskCount ?: res.data.tasks.size
                                                        if (mode == "pull" || latestData.updatedAt == cur.updatedAt) {
                                                            if (res.direction == "pulled") {
                                                                stopTimerIfTaskGone(res.data)
                                                                updateData(res.data, preserveUpdatedAt = true)
                                                            } else {
                                                                lastSyncedStamp = res.data.updatedAt
                                                                data = res.data
                                                                saveSynced(res.data)
                                                            }
                                                        }
                                                        toast(res.message)
                                                    } else if (res.ok) {
                                                        lastCloudEtag = res.etag
                                                        lastSyncedStamp = cur.updatedAt
                                                        lastCloudRemoteUpdatedAt = res.remoteUpdatedAt ?: ""
                                                        lastCloudRemoteTaskCount = res.remoteTaskCount
                                                        lastCloudMismatch = res.contentMismatch
                                                        lastCloudError = if (res.contentMismatch) res.message else ""
                                                        val stampedMeta = latestData.withSettings(
                                                            mapOf(
                                                                "cloud_sync_etag" to (res.etag ?: ""),
                                                                "cloud_sync_last" to Storage.nowIso()
                                                            )
                                                        )
                                                        data = stampedMeta
                                                        saveSynced(stampedMeta)
                                                        toast(res.message)
                                                    } else {
                                                        lastCloudMismatch = false
                                                        lastCloudError = Loc.t(lang, "خطای سینک: ", "Sync error: ") + res.message
                                                        toast(lastCloudError)
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    onOpenExportDialog = { showExportForDate = selectedDate },
                                    onImportJson = {
                                        vm.suppressNextLockOnStop = true
                                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    }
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
                            onCreateEmptyTemplate = { creatingEmptyTemplate = true },
                            onEditTemplate = { editingTemplate = it },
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
                                val addedIds = added.map { it.id }.toSet()
                                updateData(data.copy(tasks = data.tasks + added))
                                showDeltaUndo(Loc.t(lang, "قالب روی امروز اعمال شد", "Template applied")) { cur ->
                                    cur.copy(tasks = cur.tasks.filterNot { it.id in addedIds })
                                }
                            },
                            onDeleteTemplate = { tpl ->
                                updateData(data.copy(dayTemplates = data.dayTemplates.filterNot { it.id == tpl.id }))
                                showDeltaUndo(Loc.t(lang, "قالب حذف شد", "Template deleted")) { cur ->
                                    if (cur.dayTemplates.any { it.id == tpl.id }) cur else cur.copy(dayTemplates = cur.dayTemplates + tpl)
                                }
                            },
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
                                var todayStarredCount = latestData.tasks.count { it.date == tIso && it.isStarred }
                                val moved = selected.map { orig ->
                                    val keepStar = if (removeOld && orig.isStarred && todayStarredCount < 3) {
                                        todayStarredCount++
                                        true
                                    } else false
                                    val nextSubtasks = if (removeOld) {
                                        orig.subtasks
                                    } else {
                                        orig.subtasks.map { s -> s.copy(id = newId("sub"), isDone = false) }
                                    }
                                    orig.copy(
                                        id = newId("task"),
                                        date = tIso,
                                        isDone = false,
                                        resultNote = if (removeOld) orig.resultNote else "",
                                        actualSeconds = if (removeOld) orig.actualSeconds else 0,
                                        isStarred = keepStar,
                                        recurrenceId = null,
                                        carriedToDate = null,
                                        carriedToTaskId = null,
                                        subtasks = nextSubtasks,
                                        createdAt = nowTs,
                                        updatedAt = nowTs
                                    )
                                }
                                val selIds = selected.map { it.id }.toSet()
                                val movedIds = moved.map { it.id }.toSet()
                                val movedRecIds = selected.mapNotNull { it.recurrenceId }.toSet()
                                if (removeOld && focusedTaskId != null && focusedTaskId in selIds) {
                                    flushFocusElapsed(stopTimer = true, clearTask = true)
                                }
                                val cur = latestData
                                val prevLinks = selected.associate { it.id to (it.carriedToDate to it.carriedToTaskId) }
                                val nextRules = if (removeOld && movedRecIds.isNotEmpty()) {
                                    cur.recurrenceRules.map { r ->
                                        if (r.id in movedRecIds) r.copy(excludedDates = (r.excludedDates + yIso).distinct()) else r
                                    }
                                } else cur.recurrenceRules
                                val base = if (removeOld) {
                                    cur.tasks.filterNot { selIds.contains(it.id) }
                                } else {
                                    val linkMap = selected.indices.associate { idx -> selected[idx].id to moved[idx].id }
                                    cur.tasks.map { t ->
                                        val targetId = linkMap[t.id]
                                        if (targetId != null) t.copy(
                                            carriedToDate = tIso,
                                            carriedToTaskId = targetId,
                                            updatedAt = nowTs
                                        ) else t
                                    }
                                }
                                updateData(cur.copy(tasks = base + moved, recurrenceRules = nextRules))
                                val msg = if (removeOld) {
                                    Loc.t(lang, "${Loc.digits(lang, moved.size)} کار به امروز منتقل شد", "${moved.size} task(s) moved to Today")
                                } else {
                                    Loc.t(lang, "${Loc.digits(lang, moved.size)} کار به امروز کپی شد", "${moved.size} task(s) copied to Today")
                                }
                                showDeltaUndo(msg) { latest ->
                                    val withoutCreated = latest.tasks.filterNot { it.id in movedIds }
                                    if (removeOld) {
                                        val existingIds = withoutCreated.map { it.id }.toSet()
                                        var restoredStarCount = withoutCreated.count { it.date == yIso && it.isStarred }
                                        val restoredOrigs = selected.filter { it.id !in existingIds }.map { orig ->
                                            val star = orig.isStarred && restoredStarCount < 3
                                            if (star) restoredStarCount++
                                            orig.copy(isStarred = star)
                                        }
                                        val revertedRules = if (movedRecIds.isNotEmpty()) {
                                            latest.recurrenceRules.map { r ->
                                                if (r.id in movedRecIds) r.copy(excludedDates = r.excludedDates.filterNot { it == yIso }) else r
                                            }
                                        } else latest.recurrenceRules
                                        latest.copy(tasks = withoutCreated + restoredOrigs, recurrenceRules = revertedRules)
                                    } else {
                                        val revertedTasks = withoutCreated.map { t ->
                                            val prev = prevLinks[t.id]
                                            if (prev != null) t.copy(
                                                carriedToDate = prev.first,
                                                carriedToTaskId = prev.second,
                                                updatedAt = Storage.nowIso()
                                            ) else t
                                        }
                                        latest.copy(tasks = revertedTasks)
                                    }
                                }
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
                                vm.suppressNextLockOnStop = true
                                createDocLauncher.launch("rooznegar-$s.md")
                            },
                            onExportIcs = { s, e ->
                                pendingExportPayload = Exporter.buildIcs(data, s, e) to "text/calendar"
                                vm.suppressNextLockOnStop = true
                                createDocLauncher.launch("rooznegar-$s.ics")
                            },
                            onPrintPdf = { s, e, t ->
                                val html = Exporter.buildHtml(lang, data, s, e, t)
                                vm.suppressNextLockOnStop = true
                                Exporter.printHtml(ctx, t, html)
                            },
                            onExportPlainJson = {
                                pendingExportPayload = Storage.serialize(data, stripLocalSecrets = true) to "application/json"
                                vm.suppressNextLockOnStop = true
                                createDocLauncher.launch(Jalali.buildBackupFileName())
                            },
                            onExportEncryptedJson = {
                                pendingEncryptExport = Storage.serialize(data, stripLocalSecrets = true)
                            },
                            onDismiss = { showExportForDate = null }
                        )
                    }
                    pendingPinVerifyAction?.let { action ->
                        PassphraseDialog(
                            lang = lang,
                            title = if (action == "clear") Loc.t(lang, "تأیید حذف قفل برنامه", "Verify Current PIN")
                                    else Loc.t(lang, "تأیید رمز فعلی", "Verify Current PIN"),
                            subtitle = Loc.t(lang, "برای تغییر یا حذف قفل، ابتدا رمز فعلی را وارد کن.", "Enter your current PIN/passphrase to continue."),
                            requireConfirm = false,
                            onConfirm = { candidate ->
                                scope.launch {
                                    val ok = withContext(Dispatchers.Default) {
                                        SecurityHelper.verifyAppLock(latestData, candidate)
                                    }
                                    if (ok) {
                                        if (action == "clear") {
                                            updateData(SecurityHelper.clearAppLock(latestData), preserveUpdatedAt = true)
                                            toast(Loc.t(lang, "قفل برنامه حذف شد", "App lock disabled"))
                                        } else {
                                            showSetPinDialog = true
                                        }
                                    } else {
                                        toast(Loc.t(lang, "رمز فعلی نادرست است", "Incorrect current PIN"))
                                    }
                                }
                            },
                            onDismiss = { pendingPinVerifyAction = null }
                        )
                    }
                    if (showSetPinDialog) {
                        PassphraseDialog(
                            lang = lang,
                            title = Loc.t(lang, "تنظیم قفل برنامه", "Set App PIN / Passphrase"),
                            subtitle = Loc.t(lang, "با این رمز هنگام باز کردن برنامه از اطلاعات محافظت می‌شود.", "Protects access when opening Rooznegar."),
                            requireConfirm = true,
                            onConfirm = { pin ->
                                scope.launch {
                                    val locked = withContext(Dispatchers.Default) {
                                        try { SecurityHelper.setAppLock(latestData, pin) } catch (_: Exception) { null }
                                    }
                                    if (locked != null) {
                                        updateData(locked, preserveUpdatedAt = true)
                                        toast(Loc.t(lang, "قفل برنامه فعال شد", "App lock enabled"))
                                    } else {
                                        toast(Loc.t(lang, "رمز نامعتبر است (حداقل ۴ نویسه).", "Invalid PIN (minimum 4 characters)."))
                                    }
                                }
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
                                scope.launch {
                                    val enc = withContext(Dispatchers.Default) {
                                        SecurityHelper.encryptBackupPayload(plainJson, pass)
                                    }
                                    pendingExportPayload = enc to "application/json"
                                    vm.suppressNextLockOnStop = true
                                    createDocLauncher.launch(Jalali.buildBackupFileName().replace(".json", ".enc.json"))
                                }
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
                                scope.launch {
                                    val imported = withContext(Dispatchers.Default) {
                                        try {
                                            val plain = SecurityHelper.decryptBackupPayload(encRaw, pass)
                                            Storage.preserveLocalOnlySettings(latestData, Storage.deserialize(plain, strictSchema = true))
                                        } catch (_: Exception) {
                                            null
                                        }
                                    }
                                    if (imported == null) {
                                        toast(Loc.t(lang, "گذرواژه نادرست است یا فایل خراب است", "Wrong passphrase or corrupted file"))
                                    } else {
                                        withContext(Dispatchers.IO) { Storage.createSafetyBackup(appCtx, "pre-import") }
                                        updateData(imported)
                                        toast(Loc.t(lang, "پشتیبان رمزگذاری‌شده بازیابی شد", "Encrypted backup restored"))
                                    }
                                }
                            },
                            onDismiss = { pendingEncryptedImportRaw = null }
                        )
                    }

                    val createType = creatingTaskType
                    if (createType != null) {
                        val dayTasks = data.tasks.filter { it.date == selectedDate }
                        TaskEditorDialog(
                            lang = lang, initial = null, defaultDate = selectedDate, defaultType = createType,
                            dayTasks = dayTasks, categories = data.categories, goals = data.goals,
                            onSave = { created ->
                                val nowTs = Storage.nowIso()
                                updateData(data.copy(tasks = data.tasks + created.copy(createdAt = nowTs, updatedAt = nowTs, sortOrder = data.tasks.size)))
                            },
                            onDismiss = { creatingTaskType = null }
                        )
                    }
                    val editTask = editingTask
                    if (editTask != null) {
                        val dayTasks = data.tasks.filter { it.date == editTask.date }
                        TaskEditorDialog(
                            lang = lang, initial = editTask, defaultDate = editTask.date,
                            dayTasks = dayTasks, categories = data.categories, goals = data.goals,
                            onSave = { updatedTask ->
                                updateData(data.copy(tasks = data.tasks.map {
                                    if (it.id == updatedTask.id) updatedTask.copy(updatedAt = Storage.nowIso()) else it
                                }))
                            },
                            onDuplicate = { src ->
                                val nowTs = Storage.nowIso()
                                val dup = src.copy(id = newId("task"), isDone = false, isStarred = false, actualSeconds = 0, sortOrder = data.tasks.size, createdAt = nowTs, updatedAt = nowTs)
                                updateData(data.copy(tasks = data.tasks + dup))
                                toast(Loc.t(lang, "کپی کار ساخته شد", "Task duplicated"))
                            },
                            onDelete = { toDelete ->
                                if (!toDelete.recurrenceId.isNullOrBlank()) {
                                    pendingRecurringDelete = toDelete
                                } else {
                                    if (focusedTaskId == toDelete.id) flushFocusElapsed(stopTimer = true, clearTask = true)
                                    val cur = latestData
                                    updateData(cur.copy(tasks = cur.tasks.filterNot { it.id == toDelete.id }))
                                    showDeltaUndo(Loc.t(lang, "کار حذف شد", "Task deleted")) { c ->
                                        if (c.tasks.any { it.id == toDelete.id }) c else c.copy(tasks = c.tasks + toDelete)
                                    }
                                }
                            },
                            onDismiss = { editingTask = null }
                        )
                    }
                    pendingRecurringDelete?.let { recTask ->
                        RecurringDeleteChoiceDialog(
                            lang = lang,
                            taskTitle = recTask.title,
                            onDeleteOnlyThisDay = {
                                if (focusedTaskId == recTask.id) flushFocusElapsed(stopTimer = true, clearTask = true)
                                val cur = latestData
                                val nextRules = cur.recurrenceRules.map { r ->
                                    if (r.id == recTask.recurrenceId) r.copy(excludedDates = (r.excludedDates + recTask.date).distinct()) else r
                                }
                                updateData(cur.copy(tasks = cur.tasks.filterNot { it.id == recTask.id }, recurrenceRules = nextRules))
                                showDeltaUndo(Loc.t(lang, "فقط برای امروز حذف شد", "Skipped for today")) { c ->
                                    c.copy(
                                        tasks = if (c.tasks.any { it.id == recTask.id }) c.tasks else c.tasks + recTask,
                                        recurrenceRules = c.recurrenceRules.map { r ->
                                            if (r.id == recTask.recurrenceId) r.copy(excludedDates = r.excludedDates.filterNot { it == recTask.date }) else r
                                        }
                                    )
                                }
                            },
                            onDeleteEntireRule = {
                                val rid = recTask.recurrenceId
                                val removedRule = data.recurrenceRules.firstOrNull { it.id == rid }
                                val linkedIds = data.tasks.filter { it.recurrenceId == rid && it.id != recTask.id }.map { it.id }.toSet()
                                if (focusedTaskId == recTask.id) flushFocusElapsed(stopTimer = true, clearTask = true)
                                val cur = latestData
                                updateData(
                                    cur.copy(
                                        tasks = cur.tasks
                                            .filterNot { it.id == recTask.id }
                                            .map { if (it.recurrenceId == rid) it.copy(recurrenceId = null) else it },
                                        recurrenceRules = cur.recurrenceRules.filterNot { it.id == rid }
                                    )
                                )
                                showDeltaUndo(Loc.t(lang, "قانون تکرار حذف شد", "Recurring rule deleted")) { c ->
                                    c.copy(
                                        tasks = (if (c.tasks.any { it.id == recTask.id }) c.tasks else c.tasks + recTask)
                                            .map { if (it.id in linkedIds) it.copy(recurrenceId = rid) else it },
                                        recurrenceRules = if (removedRule != null && c.recurrenceRules.none { it.id == removedRule.id }) c.recurrenceRules + removedRule else c.recurrenceRules
                                    )
                                }
                            },
                            onDismiss = { pendingRecurringDelete = null }
                        )
                    }
                    editingInbox?.let { inb ->
                        InboxEditorDialog(
                            lang = lang, initial = inb, categories = data.categories,
                            onSave = { upd ->
                                updateData(data.copy(inboxItems = data.inboxItems.map { if (it.id == upd.id) upd.copy(updatedAt = Storage.nowIso()) else it }))
                            },
                            onDelete = { del ->
                                updateData(data.copy(inboxItems = data.inboxItems.filterNot { it.id == del.id }))
                                showDeltaUndo(Loc.t(lang, "از صندوق حذف شد", "Removed from inbox")) { c ->
                                    if (c.inboxItems.any { it.id == del.id }) c else c.copy(inboxItems = c.inboxItems + del)
                                }
                            },
                            onDismiss = { editingInbox = null }
                        )
                    }
                    editingRecurrence?.let { r ->
                        RecurrenceEditorDialog(
                            lang = lang, initial = r, categories = data.categories, goals = data.goals,
                            onSave = { upd ->
                                var next = data.copy(recurrenceRules = data.recurrenceRules.map { if (it.id == upd.id) upd else it })
                                val nowRec = Storage.nowIso()
                                val todayRec = Jalali.todayIso()
                                next = PeriodHelper.ensureRecurringTasksForDate(next, selectedDate, nowRec)
                                next = PeriodHelper.ensureRecurringTasksForDate(next, todayRec, nowRec)
                                next = PeriodHelper.ensureRecurringTasksForDate(next, Jalali.addDaysIso(todayRec, 1), nowRec)
                                updateData(next)
                                toast(Loc.t(lang, "قانون تکرار ذخیره شد", "Rule updated"))
                            },
                            onDelete = { del ->
                                val linkedIds = data.tasks.filter { it.recurrenceId == del.id }.map { it.id }.toSet()
                                updateData(data.copy(
                                    recurrenceRules = data.recurrenceRules.filterNot { it.id == del.id },
                                    tasks = data.tasks.map { if (it.recurrenceId == del.id) it.copy(recurrenceId = null) else it }
                                ))
                                showDeltaUndo(Loc.t(lang, "قانون تکرار حذف شد", "Rule deleted")) { c ->
                                    c.copy(
                                        recurrenceRules = if (c.recurrenceRules.any { it.id == del.id }) c.recurrenceRules else c.recurrenceRules + del,
                                        tasks = c.tasks.map { if (it.id in linkedIds) it.copy(recurrenceId = del.id) else it }
                                    )
                                }
                            },
                            onDismiss = { editingRecurrence = null }
                        )
                    }
                    if (creatingEmptyTemplate) {
                        FullDayTemplateEditorDialog(
                            lang = lang, initial = null, categories = data.categories,
                            onSave = { tpl ->
                                updateData(data.copy(dayTemplates = data.dayTemplates + tpl))
                                toast(Loc.t(lang, "قالب جدید ساخته شد", "Template created"))
                            },
                            onDismiss = { creatingEmptyTemplate = false }
                        )
                    }
                    editingTemplate?.let { tpl ->
                        FullDayTemplateEditorDialog(
                            lang = lang, initial = tpl, categories = data.categories,
                            onSave = { upd ->
                                updateData(data.copy(dayTemplates = data.dayTemplates.map { if (it.id == upd.id) upd else it }))
                                toast(Loc.t(lang, "قالب ذخیره شد", "Template updated"))
                            },
                            onDismiss = { editingTemplate = null }
                        )
                    }
                }
            }
        }
    }
}

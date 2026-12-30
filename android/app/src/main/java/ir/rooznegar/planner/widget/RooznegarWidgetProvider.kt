package ir.rooznegar.planner.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.view.View
import android.widget.RemoteViews
import ir.rooznegar.planner.MainActivity
import ir.rooznegar.planner.R
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import ir.rooznegar.planner.data.CloudSync
import ir.rooznegar.planner.data.Storage
import ir.rooznegar.planner.notifications.ReminderScheduler
import java.security.MessageDigest
import java.security.SecureRandom

class RooznegarWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduleAutoRefresh(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelAutoRefresh(context)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (widgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, widgetId)
        }
        scheduleAutoRefresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action != ACTION_REFRESH &&
            action != ACTION_AUTO_REFRESH &&
            action != ACTION_TOGGLE_TASK &&
            action != ACTION_OPEN_TASK
        ) return
        if (!hasValidInternalToken(context, intent)) return
        when (action) {
            ACTION_REFRESH, ACTION_AUTO_REFRESH -> refreshAll(context)
            ACTION_TOGGLE_TASK -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                val appCtx = context.applicationContext
                val pending = goAsync()
                Thread {
                    val startMs = android.os.SystemClock.elapsedRealtime()
                    try {
                        val data = Storage.load(appCtx)
                        val prevTask = data.tasks.firstOrNull { it.id == taskId } ?: return@Thread
                        val desiredDone = !prevTask.isDone
                        val now = Storage.nowIso()
                        val updated = data.copy(
                            updatedAt = now,
                            tasks = data.tasks.map {
                                if (it.id == taskId) it.copy(isDone = desiredDone, updatedAt = now) else it
                            }
                        )
                        Storage.save(appCtx, updated, preserveUpdatedAt = true)
                        refreshAll(appCtx)
                        ReminderScheduler.rescheduleAll(appCtx, updated)
                        val syncUrl = updated.getSetting("cloud_sync_url", "")
                        val syncTok = updated.getSetting("cloud_sync_token", "")
                        val syncAuto = updated.getSetting("cloud_sync_auto", "1") == "1"
                        val base = CloudSync.normalizeBaseUrl(syncUrl)
                        if (syncAuto && base.isNotEmpty() && syncTok.isNotBlank()) {
                            kotlinx.coroutines.runBlocking {
                                val res = CloudSync.smartSync(updated, base, syncTok, timeoutMs = 2500)
                                val elapsed = android.os.SystemClock.elapsedRealtime() - startMs
                                if (res.ok && res.direction == "pulled" && res.data != null) {
                                    // Re-read local disk to avoid clobbering concurrent toggles made in-flight
                                    val latestLocal = Storage.load(appCtx)
                                    val localT = latestLocal.tasks.firstOrNull { it.id == taskId }
                                    val finalDone = if (latestLocal.updatedAt != now && localT != null) localT.isDone else desiredDone
                                    val target = res.data.tasks.firstOrNull { it.id == taskId }
                                    val needsPush = target != null && target.isDone != finalDone
                                    val toggled = if (needsPush) {
                                        val now2 = Storage.nowIso()
                                        res.data.copy(
                                            updatedAt = now2,
                                            tasks = res.data.tasks.map {
                                                if (it.id == taskId) it.copy(isDone = finalDone, updatedAt = now2) else it
                                            }
                                        )
                                    } else {
                                        res.data
                                    }
                                    Storage.save(appCtx, toggled, preserveUpdatedAt = true)
                                    refreshAll(appCtx)
                                    ReminderScheduler.rescheduleAll(appCtx, toggled)
                                    if (needsPush && elapsed < 5000L) {
                                        val pRes = CloudSync.push(toggled, base, syncTok, res.etag, timeoutMs = 2500)
                                        if (pRes.ok && pRes.data != null) {
                                            Storage.save(appCtx, pRes.data, preserveUpdatedAt = true)
                                        }
                                    }
                                } else if (res.ok && res.direction == "pushed" && res.data != null) {
                                    Storage.save(appCtx, res.data, preserveUpdatedAt = true)
                                }
                            }
                        }
                    } catch (_: Exception) {
                    } finally {
                        pending.finish()
                    }
                }.start()
            }
            ACTION_OPEN_TASK -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID)
                val launch = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    if (!taskId.isNullOrBlank()) putExtra(EXTRA_OPEN_TASK_ID, taskId)
                }
                context.startActivity(launch)
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "ir.rooznegar.planner.WIDGET_REFRESH"
        const val ACTION_AUTO_REFRESH = "ir.rooznegar.planner.WIDGET_AUTO_REFRESH"
        const val ACTION_TOGGLE_TASK = "ir.rooznegar.planner.WIDGET_TOGGLE_TASK"
        const val ACTION_OPEN_TASK = "ir.rooznegar.planner.WIDGET_OPEN_TASK"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_NEW_TASK = "extra_new_task"
        const val EXTRA_OPEN_TASK_ID = "extra_open_task_id"
        const val EXTRA_OPEN_SETTINGS = "extra_open_settings"
        private const val EXTRA_INTERNAL_TOKEN = "extra_internal_token"
        private const val SEC_PREFS = "rz_widget_sec"
        private const val SEC_TOKEN_KEY = "internal_token"
        private const val AUTO_REFRESH_REQ_CODE = 7709

        private fun getOrCreateInternalToken(context: Context): String {
            val prefs = context.getSharedPreferences(SEC_PREFS, Context.MODE_PRIVATE)
            val existing = prefs.getString(SEC_TOKEN_KEY, null)
            if (!existing.isNullOrBlank()) return existing
            val bytes = ByteArray(24).also { SecureRandom().nextBytes(it) }
            val created = Base64.encodeToString(bytes, Base64.NO_WRAP)
            prefs.edit().putString(SEC_TOKEN_KEY, created).apply()
            return created
        }

        private fun hasValidInternalToken(context: Context, intent: Intent): Boolean {
            val provided = intent.getStringExtra(EXTRA_INTERNAL_TOKEN) ?: return false
            val expected = context.getSharedPreferences(SEC_PREFS, Context.MODE_PRIVATE)
                .getString(SEC_TOKEN_KEY, null) ?: return false
            return MessageDigest.isEqual(
                provided.toByteArray(Charsets.UTF_8),
                expected.toByteArray(Charsets.UTF_8)
            )
        }

        fun scheduleAutoRefresh(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, RooznegarWidgetProvider::class.java))
            if (ids.isEmpty()) {
                cancelAutoRefresh(context)
                return
            }
            val data = Storage.load(context)
            val mins = data.getIntSetting("widget_auto_refresh_minutes", 30, 0, 240)
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = buildAutoRefreshPendingIntent(context)
            alarm.cancel(pi)
            if (mins <= 0) return
            val intervalMs = mins * 60_000L
            alarm.setInexactRepeating(
                AlarmManager.RTC,
                System.currentTimeMillis() + intervalMs,
                intervalMs,
                pi
            )
        }

        fun cancelAutoRefresh(context: Context) {
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            alarm.cancel(buildAutoRefreshPendingIntent(context))
        }

        private fun buildAutoRefreshPendingIntent(context: Context): PendingIntent {
            val token = getOrCreateInternalToken(context)
            val intent = Intent(context, RooznegarWidgetProvider::class.java).apply {
                action = ACTION_AUTO_REFRESH
                putExtra(EXTRA_INTERNAL_TOKEN, token)
            }
            return PendingIntent.getBroadcast(
                context,
                AUTO_REFRESH_REQ_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, RooznegarWidgetProvider::class.java))
            if (ids.isEmpty()) return
            for (id in ids) {
                updateWidget(context, mgr, id)
            }
            mgr.notifyAppWidgetViewDataChanged(ids, R.id.widget_list)
        }

        fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val data = Storage.load(context)
            val lang = data.getSetting("language", "fa")
            val isRtl = Loc.isRtl(lang)
            val themeId = data.getSetting("theme", "paper")
            val wgMode = data.getSetting("widget_theme_mode", "match")
            val isDark = when (wgMode) {
                "dark" -> true
                "light" -> false
                else -> themeId == "dark"
            }
            val filter = data.getSetting("widget_filter", "today_overdue")
            val opacity = (data.getSetting("widget_opacity", "0.92").toFloatOrNull() ?: 0.92f)
                .coerceIn(0.35f, 1.0f)
            val alpha = (opacity * 255f).toInt().coerceIn(89, 255)
            val showCompleted = data.getSetting("widget_show_completed", "1") == "1"
            val showFilterBar = data.getSetting("widget_show_filter_bar", "1") == "1"
            val today = Jalali.todayIso()

            val todayTasks = data.tasks.filter { it.date == today && it.carriedToDate.isNullOrBlank() }
            val doneToday = todayTasks.count { it.isDone }

            val filteredCount = RooznegarWidgetFactory.filterTasks(data, filter, today, showCompleted).size

            val views = RemoteViews(context.packageName, R.layout.widget_rooznegar)
            views.setImageViewResource(
                R.id.widget_bg_img,
                if (isDark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light
            )
            views.setInt(R.id.widget_bg_img, "setImageAlpha", alpha)

            val titleColor = if (isDark) Color.parseColor("#E6ECF4") else Color.parseColor("#2C231A")
            val subColor = if (isDark) Color.parseColor("#7E8DA4") else Color.parseColor("#847460")
            val accentColor = if (isDark) Color.parseColor("#6EA8FE") else Color.parseColor("#B45A3C")

            views.setTextViewText(R.id.widget_title, Loc.t(lang, "روزنگار", "Rooznegar"))
            views.setTextColor(R.id.widget_title, titleColor)
            views.setTextViewText(R.id.widget_subtitle, Jalali.formatFull(today, isRtl))
            views.setTextColor(R.id.widget_subtitle, subColor)

            val countBadgeText = if (filter == "today" || filter == "today_overdue") {
                "${Loc.digits(lang, doneToday)}/${Loc.digits(lang, todayTasks.size)}"
            } else {
                Loc.digits(lang, filteredCount)
            }
            views.setTextViewText(R.id.widget_count, countBadgeText)
            views.setTextColor(R.id.widget_count, accentColor)
            views.setTextColor(R.id.widget_settings_btn, subColor)
            views.setTextColor(R.id.widget_refresh_btn, subColor)
            views.setTextColor(R.id.widget_add_btn, accentColor)

            val filterLabel = when (filter) {
                "today" -> Loc.t(lang, "فیلتر: فقط امروز", "Filter: Today only")
                "scheduled" -> Loc.t(lang, "فیلتر: برنامه‌ریزی‌شده (ساعتی)", "Filter: Scheduled")
                "important" -> Loc.t(lang, "فیلتر: مهم و حیاتی", "Filter: Important")
                "all" -> Loc.t(lang, "فیلتر: همه کارهای باز", "Filter: All open tasks")
                else -> Loc.t(lang, "فیلتر: امروز و عقب‌افتاده", "Filter: Today & Overdue")
            }
            views.setTextViewText(R.id.widget_filter_badge, filterLabel)
            views.setTextColor(R.id.widget_filter_badge, subColor)
            views.setViewVisibility(R.id.widget_filter_badge, if (showFilterBar) View.VISIBLE else View.GONE)

            views.setTextViewText(
                R.id.widget_empty,
                Loc.t(lang, "همه کارها انجام شده‌اند ✨", "All caught up ✨")
            )
            views.setTextColor(R.id.widget_empty, subColor)
            views.setViewVisibility(R.id.widget_empty, if (filteredCount == 0) View.VISIBLE else View.GONE)

            // Header opens main app
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPi = PendingIntent.getActivity(
                context, widgetId * 10 + 1, openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_title_wrap, openAppPi)

            // + button opens main app straight to New Task
            val newTaskIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_NEW_TASK, true)
            }
            val newTaskPi = PendingIntent.getActivity(
                context, widgetId * 10 + 2, newTaskIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_add_btn, newTaskPi)

            // Settings button opens main app straight to Settings (Widget section)
            val settingsIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_SETTINGS, true)
            }
            val settingsPi = PendingIntent.getActivity(
                context, widgetId * 10 + 5, settingsIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_settings_btn, settingsPi)

            // Refresh button
            val internalToken = getOrCreateInternalToken(context)
            val refreshIntent = Intent(context, RooznegarWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
                putExtra(EXTRA_INTERNAL_TOKEN, internalToken)
            }
            val refreshPi = PendingIntent.getBroadcast(
                context, widgetId * 10 + 3, refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPi)

            // List adapter
            val svcIntent = Intent(context, RooznegarWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                setData(Uri.parse(toUri(Intent.URI_INTENT_SCHEME)))
            }
            views.setRemoteAdapter(R.id.widget_list, svcIntent)
            views.setEmptyView(R.id.widget_list, R.id.widget_empty)

            // Row click template (broadcast toggle / open)
            val rowActionIntent = Intent(context, RooznegarWidgetProvider::class.java).apply {
                putExtra(EXTRA_INTERNAL_TOKEN, internalToken)
            }
            val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val rowPi = PendingIntent.getBroadcast(
                context, widgetId * 10 + 4, rowActionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag
            )
            views.setPendingIntentTemplate(R.id.widget_list, rowPi)

            mgr.updateAppWidget(widgetId, views)
        }
    }
}

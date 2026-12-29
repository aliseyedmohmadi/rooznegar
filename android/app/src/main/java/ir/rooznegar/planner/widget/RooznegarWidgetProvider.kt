package ir.rooznegar.planner.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import ir.rooznegar.planner.MainActivity
import ir.rooznegar.planner.R
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import ir.rooznegar.planner.data.Storage

class RooznegarWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (widgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH -> refreshAll(context)
            ACTION_TOGGLE_TASK -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                val data = Storage.load(context)
                val now = Storage.nowIso()
                val updated = data.copy(
                    updatedAt = now,
                    tasks = data.tasks.map {
                        if (it.id == taskId) it.copy(isDone = !it.isDone, updatedAt = now) else it
                    }
                )
                Storage.save(context, updated, preserveUpdatedAt = true)
                refreshAll(context)
                val syncUrl = updated.getSetting("cloud_sync_url", "")
                val syncTok = updated.getSetting("cloud_sync_token", "")
                val syncAuto = updated.getSetting("cloud_sync_auto", "1") == "1"
                if (syncAuto && syncUrl.isNotBlank() && syncTok.isNotBlank()) {
                    val pending = goAsync()
                    Thread {
                        try {
                            val base = syncUrl.trim().trimEnd('/').removeSuffix("/mcp").removeSuffix("/api/sync").trimEnd('/')
                            val conn = (java.net.URL("$base/api/sync").openConnection() as java.net.HttpURLConnection).apply {
                                requestMethod = "PUT"
                                doOutput = true
                                connectTimeout = 10000
                                readTimeout = 10000
                                setRequestProperty("Authorization", "Bearer ${syncTok.trim()}")
                                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                            }
                            val bytes = Storage.serialize(updated).toByteArray(Charsets.UTF_8)
                            conn.outputStream.use { it.write(bytes) }
                            conn.responseCode
                            conn.disconnect()
                        } catch (_: Exception) {
                        } finally {
                            pending.finish()
                        }
                    }.start()
                }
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
        const val ACTION_TOGGLE_TASK = "ir.rooznegar.planner.WIDGET_TOGGLE_TASK"
        const val ACTION_OPEN_TASK = "ir.rooznegar.planner.WIDGET_OPEN_TASK"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_NEW_TASK = "extra_new_task"
        const val EXTRA_OPEN_TASK_ID = "extra_open_task_id"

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
            val today = Jalali.todayIso()

            val todayTasks = data.tasks.filter { it.date == today }
            val doneToday = todayTasks.count { it.isDone }

            val filteredCount = RooznegarWidgetFactory.filterTasks(data, filter, today).size

            val views = RemoteViews(context.packageName, R.layout.widget_rooznegar)
            views.setInt(R.id.widget_root, "setBackgroundResource", if (isDark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light)

            val titleColor = if (isDark) Color.parseColor("#E6ECF4") else Color.parseColor("#2C231A")
            val subColor = if (isDark) Color.parseColor("#7E8DA4") else Color.parseColor("#847460")
            val accentColor = if (isDark) Color.parseColor("#6EA8FE") else Color.parseColor("#B45A3C")

            views.setTextViewText(R.id.widget_title, Loc.t(lang, "روزنگار", "Rooznegar"))
            views.setTextColor(R.id.widget_title, titleColor)
            views.setTextViewText(R.id.widget_subtitle, Jalali.formatFull(today, isRtl))
            views.setTextColor(R.id.widget_subtitle, subColor)

            views.setTextViewText(
                R.id.widget_count,
                "${Loc.digits(lang, doneToday)}/${Loc.digits(lang, todayTasks.size)}"
            )
            views.setTextColor(R.id.widget_count, accentColor)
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

            // Refresh button
            val refreshIntent = Intent(context, RooznegarWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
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
            val rowActionIntent = Intent(context, RooznegarWidgetProvider::class.java)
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

package ir.rooznegar.planner.widget

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import ir.rooznegar.planner.R
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import ir.rooznegar.planner.data.Storage
import ir.rooznegar.planner.model.AppData
import ir.rooznegar.planner.model.TaskItem

class RooznegarWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        RooznegarWidgetFactory(applicationContext)
}

class RooznegarWidgetFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {
    private data class WidgetSnapshot(
        val items: List<TaskItem> = emptyList(),
        val lang: String = "fa",
        val isDark: Boolean = false,
        val showMeta: Boolean = true,
        val data: AppData = AppData(),
        val today: String = Jalali.todayIso()
    )

    @Volatile
    private var snapshot = WidgetSnapshot()

    override fun onCreate() {
        loadItems()
    }

    override fun onDataSetChanged() {
        loadItems()
    }

    private fun loadItems() {
        val loaded = Storage.load(context)
        val lang = loaded.getSetting("language", "fa")
        val themeId = loaded.getSetting("theme", "paper")
        val wgMode = loaded.getSetting("widget_theme_mode", "match")
        val isDark = when (wgMode) {
            "dark" -> true
            "light" -> false
            else -> themeId == "dark"
        }
        val filter = loaded.getSetting("widget_filter", "today_overdue")
        val showCompleted = loaded.getSetting("widget_show_completed", "1") == "1"
        val showMeta = loaded.getSetting("widget_show_meta", "1") == "1"
        val today = Jalali.todayIso()
        snapshot = WidgetSnapshot(
            items = filterTasks(loaded, filter, today, showCompleted),
            lang = lang,
            isDark = isDark,
            showMeta = showMeta,
            data = loaded,
            today = today
        )
    }

    override fun onDestroy() {}
    override fun getCount(): Int = snapshot.items.size

    override fun getViewAt(position: Int): RemoteViews {
        val snap = snapshot
        val task = snap.items.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.widget_task_item)
        val rv = RemoteViews(context.packageName, R.layout.widget_task_item)

        val today = snap.today
        val isDark = snap.isDark
        val lang = snap.lang
        val isOverdue = !task.isDone && task.date < today
        val titleColor = when {
            task.isDone -> if (isDark) Color.parseColor("#7E8DA4") else Color.parseColor("#9C8E7A")
            isDark -> Color.parseColor("#E6ECF4")
            else -> Color.parseColor("#2C231A")
        }
        val metaColor = when {
            isOverdue -> if (isDark) Color.parseColor("#F06E6E") else Color.parseColor("#B83B3B")
            isDark -> Color.parseColor("#94A3B8")
            else -> Color.parseColor("#847460")
        }
        val checkColor = when {
            task.isDone -> if (isDark) Color.parseColor("#4CC38A") else Color.parseColor("#3F7D58")
            task.priority == "high" -> if (isDark) Color.parseColor("#F06E6E") else Color.parseColor("#B83B3B")
            task.priority == "low" -> if (isDark) Color.parseColor("#4CC38A") else Color.parseColor("#3F7D58")
            else -> if (isDark) Color.parseColor("#6EA8FE") else Color.parseColor("#B45A3C")
        }

        val prefix = if (task.isStarred) "★ " else ""
        rv.setTextViewText(R.id.widget_item_title, prefix + task.title)
        rv.setTextColor(R.id.widget_item_title, titleColor)
        rv.setInt(
            R.id.widget_item_title,
            "setPaintFlags",
            if (task.isDone) (Paint.STRIKE_THRU_TEXT_FLAG or Paint.ANTI_ALIAS_FLAG) else Paint.ANTI_ALIAS_FLAG
        )

        rv.setTextViewText(R.id.widget_item_check, if (task.isDone) "✓" else "○")
        rv.setTextColor(R.id.widget_item_check, checkColor)

        if (snap.showMeta) {
            val metaParts = mutableListOf<String>()
            if (isOverdue) metaParts.add(Loc.t(lang, "عقب‌افتاده", "Overdue"))
            else if (task.date != today) metaParts.add(Jalali.formatShort(task.date, Loc.isRtl(lang)))
            if (task.type == "hourly" && !task.startTime.isNullOrBlank()) {
                val start = task.startTime.orEmpty()
                val end = task.endTime.orEmpty()
                val range = if (end.isNotBlank()) "\u200E$start–$end\u200E" else "\u200E$start\u200E"
                metaParts.add(Loc.digits(lang, range))
            }
            task.categoryId?.let { cid ->
                snap.data.categories.firstOrNull { it.id == cid }?.let { metaParts.add("#${it.name}") }
            }
            if (metaParts.isNotEmpty()) {
                rv.setTextViewText(R.id.widget_item_meta, metaParts.joinToString(" • "))
                rv.setTextColor(R.id.widget_item_meta, metaColor)
                rv.setViewVisibility(R.id.widget_item_meta, View.VISIBLE)
            } else {
                rv.setViewVisibility(R.id.widget_item_meta, View.GONE)
            }
        } else {
            rv.setViewVisibility(R.id.widget_item_meta, View.GONE)
        }

        val toggleFill = Intent().apply {
            action = RooznegarWidgetProvider.ACTION_TOGGLE_TASK
            putExtra(RooznegarWidgetProvider.EXTRA_TASK_ID, task.id)
        }
        rv.setOnClickFillInIntent(R.id.widget_item_check, toggleFill)

        val openFill = Intent().apply {
            action = RooznegarWidgetProvider.ACTION_OPEN_TASK
            putExtra(RooznegarWidgetProvider.EXTRA_TASK_ID, task.id)
        }
        rv.setOnClickFillInIntent(R.id.widget_item_text_wrap, openFill)

        return rv
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = false

    companion object {
        fun filterTasks(
            data: AppData,
            filter: String,
            today: String,
            showCompleted: Boolean = true
        ): List<TaskItem> {
            val active = data.tasks.filter { it.carriedToDate.isNullOrBlank() }
            val list = when (filter) {
                "today" -> active.filter { it.date == today && (showCompleted || !it.isDone) }
                "scheduled" -> active.filter { !it.isDone && it.type == "hourly" && it.date >= today }
                "important" -> active.filter { !it.isDone && (it.isStarred || it.priority == "high") }
                "all" -> active.filter { !it.isDone }
                else -> active.filter {
                    (it.date == today && (showCompleted || !it.isDone)) || (!it.isDone && it.date < today)
                }
            }
            return list.sortedWith(
                compareBy<TaskItem> { it.isDone }
                    .thenBy { if (it.date < today) 0 else 1 }
                    .thenByDescending { it.isStarred }
                    .thenBy { if (it.type == "hourly") 0 else 1 }
                    .thenBy { it.startTime ?: "99:99" }
                    .thenBy { when (it.priority) { "high" -> 0; "medium" -> 1; else -> 2 } }
            ).take(40)
        }
    }
}

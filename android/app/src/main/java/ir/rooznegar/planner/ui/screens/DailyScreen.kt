package ir.rooznegar.planner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import ir.rooznegar.planner.model.AppData
import ir.rooznegar.planner.model.CategoryItem
import ir.rooznegar.planner.model.FormatHelper
import ir.rooznegar.planner.model.GoalItem
import ir.rooznegar.planner.model.TaskItem
import ir.rooznegar.planner.ui.theme.LocalRoozPalette
import ir.rooznegar.planner.ui.theme.parseHexColor

@Composable
fun DailyScreen(
    lang: String,
    selectedDate: String,
    data: AppData,
    focusedTaskId: String?,
    focusMode: String, // "stopwatch" | "pomodoro" | "short_break" | "long_break"
    focusRunning: Boolean,
    focusDisplaySeconds: Int,
    onChangeDate: (String) -> Unit,
    onSyncNow: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenYesterdayReview: (List<TaskItem>, String) -> Unit,
    onAddTask: (type: String) -> Unit,
    onEditTask: (TaskItem) -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onMoveTaskOrder: (TaskItem, delta: Int) -> Unit,
    onCarryOrMove: (task: TaskItem, targetDateIso: String, keepCopy: Boolean) -> Unit,
    onStartFocus: (TaskItem) -> Unit,
    onChangeFocusMode: (String) -> Unit,
    onPauseResumeFocus: () -> Unit,
    onStopFocus: () -> Unit,
    onSaveReport: (String) -> Unit
) {
    val palette = LocalRoozPalette.current
    val isRtl = Loc.isRtl(lang)
    val today = Jalali.todayIso()
    val tomorrow = remember(today) { Jalali.addDaysIso(today, 1) }
    val yesterday = remember(today) { Jalali.addDaysIso(today, -1) }

    val dayTasks = remember(data.tasks, selectedDate) { data.tasks.filter { it.date == selectedDate } }
    val yesterdayUndone = remember(data.tasks, yesterday) {
        data.tasks.filter { it.date == yesterday && !it.isDone && it.carriedToDate.isNullOrBlank() }
    }
    val starredTasks = remember(dayTasks) { dayTasks.filter { it.isStarred && !it.isDone } }
    val hourlyTasks = remember(dayTasks) {
        dayTasks.filter { it.type == "hourly" }.sortedBy { it.startTime ?: "99:99" }
    }
    val freeTasks = remember(dayTasks) {
        dayTasks.filter { it.type != "hourly" }.sortedBy { it.sortOrder }
    }

    val doneCount = dayTasks.count { it.isDone }
    val totalCount = dayTasks.size
    val progress = if (totalCount == 0) 0f else doneCount.toFloat() / totalCount.toFloat()
    val pct = kotlin.math.round(progress * 100f).toInt()

    val plannedMin = remember(dayTasks) { dayTasks.sumOf { FormatHelper.effectiveMinutes(it) } }
    val actualSec = remember(dayTasks) { dayTasks.sumOf { it.actualSeconds } }
    val capMin = data.getIntSetting("daily_capacity_minutes", 480, 30, 1440)
    val overloaded = plannedMin > capMin

    val catMap = remember(data.categories) { data.categories.associateBy { it.id } }
    val goalMap = remember(data.goals) { data.goals.associateBy { it.id } }

    var reportDraft by remember(selectedDate) {
        mutableStateOf(data.dailyReports[selectedDate]?.content ?: "")
    }
    var reportDirty by remember(selectedDate) { mutableStateOf(false) }
    LaunchedEffect(data.dailyReports[selectedDate]?.content, selectedDate) {
        val saved = data.dailyReports[selectedDate]?.content ?: ""
        if (!reportDirty && saved != reportDraft) reportDraft = saved
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(palette.bg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header (NO theme switcher button on main page)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val rel = Jalali.getRelativeLabel(selectedDate, isRtl)
                        Text(
                            text = rel ?: Jalali.formatShort(selectedDate, isRtl),
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.text
                        )
                        Text(
                            text = Jalali.formatFull(selectedDate, isRtl),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        TopIconBtn(Icons.Rounded.Sync, Loc.t(lang, "بروزرسانی از سرور", "Sync Now"), palette.accent, onSyncNow)
                        TopIconBtn(Icons.Rounded.Search, Loc.t(lang, "جستجو", "Search"), palette.textSecondary, onOpenSearch)
                        TopIconBtn(Icons.Rounded.BookmarkBorder, Loc.t(lang, "قالب‌ها", "Templates"), palette.textSecondary, onOpenTemplates)
                        TopIconBtn(Icons.Rounded.FileUpload, Loc.t(lang, "خروجی / چاپ", "Export"), palette.textSecondary, onOpenExport)
                        TopIconBtn(Icons.Rounded.CalendarMonth, Loc.t(lang, "تقویم شمسی", "Calendar"), palette.accent, onOpenCalendar)
                    }
                }

                // Today / Tomorrow / Prev / Next strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { onChangeDate(Jalali.addDaysIso(selectedDate, -1)) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = palette.textSecondary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val isTodaySel = selectedDate == today
                        val isTomSel = selectedDate == tomorrow
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isTodaySel) palette.accentSoft else Color.Transparent)
                                .clickable { onChangeDate(today) }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                Loc.t(lang, "امروز", "Today"),
                                fontWeight = if (isTodaySel) FontWeight.Bold else FontWeight.Medium,
                                color = if (isTodaySel) palette.accent else palette.textSecondary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isTomSel) palette.accentSoft else Color.Transparent)
                                .clickable { onChangeDate(tomorrow) }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                Loc.t(lang, "فردا", "Tomorrow"),
                                fontWeight = if (isTomSel) FontWeight.Bold else FontWeight.Medium,
                                color = if (isTomSel) palette.accent else palette.textSecondary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                    IconButton(onClick = { onChangeDate(Jalali.addDaysIso(selectedDate, 1)) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = palette.textSecondary)
                    }
                }
            }
        }

        // Yesterday unfinished banner
        if (selectedDate == today && yesterdayUndone.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.warning.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.warning.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .clickable { onOpenYesterdayReview(yesterdayUndone, yesterday) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.History, null, tint = palette.warning, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            Loc.t(
                                lang,
                                "${Jalali.toPersianDigits(yesterdayUndone.size)} کار ناتمام از دیروز — لمس برای مرور و انتقال",
                                "${yesterdayUndone.size} unfinished tasks from yesterday — tap to review"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.text
                        )
                    }
                }
            }
        }

        // Progress + Capacity Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(Loc.t(lang, "پیشرفت روزانه", "Daily Progress"), style = MaterialTheme.typography.titleMedium, color = palette.text)
                        Text(
                            "${Loc.digits(lang, doneCount)}/${Loc.digits(lang, totalCount)} • ${Loc.percent(lang, pct)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (pct == 100 && totalCount > 0) palette.success else palette.accent
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(99.dp)),
                        color = if (pct == 100 && totalCount > 0) palette.success else palette.accent,
                        trackColor = palette.surfaceSubtle
                    )
                    if (plannedMin > 0 || actualSec > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                Loc.t(
                                    lang,
                                    "ظرفیت: ${FormatHelper.formatMinutes(lang, plannedMin)} / ${FormatHelper.formatMinutes(lang, capMin)}" + if (overloaded) " ⚠️" else "",
                                    "Capacity: ${FormatHelper.formatMinutes(lang, plannedMin)} / ${FormatHelper.formatMinutes(lang, capMin)}" + if (overloaded) " ⚠️" else ""
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (overloaded) palette.danger else palette.textMuted
                            )
                            Text(
                                Loc.t(lang, "واقعی: ${FormatHelper.formatActualShort(lang, actualSec)}", "Actual: ${FormatHelper.formatActualShort(lang, actualSec)}"),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                    }
                }
            }
        }

        // Active Focus / Pomodoro Banner
        if (focusedTaskId != null) {
            val fTask = data.tasks.firstOrNull { it.id == focusedTaskId }
            if (fTask != null) {
                item {
                    val isBreak = focusMode == "short_break" || focusMode == "long_break"
                    val accentCol = if (isBreak) palette.success else palette.accent
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = accentCol.copy(alpha = 0.13f),
                        modifier = Modifier.fillMaxWidth().border(1.dp, accentCol.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Timer, null, tint = accentCol)
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        if (isBreak) Loc.t(lang, "زمان استراحت (روی زمان کار حساب نمی‌شود)", "Break time (not counted)") else fTask.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.text
                                    )
                                    Text(
                                        Loc.digits(lang, FormatHelper.formatClock(focusDisplaySeconds)),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = accentCol
                                    )
                                }
                                IconButton(onClick = onPauseResumeFocus) {
                                    Icon(if (focusRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = accentCol)
                                }
                                IconButton(onClick = onStopFocus) {
                                    Icon(Icons.Rounded.Stop, null, tint = palette.danger)
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val fMin = data.getIntSetting("pomodoro_focus_minutes", 25, 5, 120)
                                val sbMin = data.getIntSetting("pomodoro_short_break_minutes", 5, 1, 30)
                                val lbMin = data.getIntSetting("pomodoro_long_break_minutes", 15, 5, 60)
                                listOf(
                                    "stopwatch" to Loc.t(lang, "کرنومتر", "Stopwatch"),
                                    "pomodoro" to Loc.t(lang, "تمرکز ${Jalali.toPersianDigits(fMin)}د", "Focus ${fMin}m"),
                                    "short_break" to Loc.t(lang, "کوتاه ${Jalali.toPersianDigits(sbMin)}د", "Short ${sbMin}m"),
                                    "long_break" to Loc.t(lang, "بلند ${Jalali.toPersianDigits(lbMin)}د", "Long ${lbMin}m")
                                ).forEach { (id, lbl) ->
                                    val sel = focusMode == id
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(if (sel) accentCol else palette.surface)
                                            .clickable { onChangeFocusMode(id) }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (sel) Color.White else palette.textSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top 3 Starred Focus strip
        if (starredTasks.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFD97706).copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFFD97706).copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            Loc.t(lang, "⭐ اولویت‌های کلیدی امروز", "⭐ Top Priorities"),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFB45309)
                        )
                        starredTasks.take(3).forEach { st ->
                            Text("• ${st.title}", style = MaterialTheme.typography.bodySmall, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Hourly section
        item {
            SectionHeaderRow(Loc.t(lang, "برنامه ساعتی", "Scheduled"), hourlyTasks.size, palette.hourlyAccent, lang) {
                onAddTask("hourly")
            }
        }
        if (hourlyTasks.isEmpty()) {
            item { EmptyHintCard(Loc.t(lang, "کار ساعتی ثبت نشده است", "No scheduled tasks for this day")) }
        } else {
            items(hourlyTasks, key = { it.id }) { task ->
                TaskCardRow(
                    lang = lang,
                    task = task,
                    category = task.categoryId?.let { catMap[it] },
                    goal = task.goalId?.let { goalMap[it] },
                    isFocused = focusedTaskId == task.id,
                    onToggle = { onToggleTask(task) },
                    onEdit = { onEditTask(task) },
                    onFocus = { onStartFocus(task) },
                    todayIso = today,
                    onJumpToDate = onChangeDate,
                    onCarryOrMove = { target, keepCopy -> onCarryOrMove(task, target, keepCopy) }
                )
            }
        }

        // Free tasks section
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeaderRow(Loc.t(lang, "کارهای آزاد", "Open Tasks"), freeTasks.size, palette.freeAccent, lang) {
                onAddTask("free")
            }
        }
        if (freeTasks.isEmpty()) {
            item { EmptyHintCard(Loc.t(lang, "هنوز کاری اضافه نکرده‌ای", "No tasks yet — tap + to add one")) }
        } else {
            items(freeTasks, key = { it.id }) { task ->
                val idx = freeTasks.indexOf(task)
                TaskCardRow(
                    lang = lang,
                    task = task,
                    category = task.categoryId?.let { catMap[it] },
                    goal = task.goalId?.let { goalMap[it] },
                    isFocused = focusedTaskId == task.id,
                    canMoveUp = idx > 0,
                    canMoveDown = idx < freeTasks.lastIndex,
                    onMoveUp = { onMoveTaskOrder(task, -1) },
                    onMoveDown = { onMoveTaskOrder(task, 1) },
                    onToggle = { onToggleTask(task) },
                    onEdit = { onEditTask(task) },
                    onFocus = { onStartFocus(task) },
                    todayIso = today,
                    onJumpToDate = onChangeDate,
                    onCarryOrMove = { target, keepCopy -> onCarryOrMove(task, target, keepCopy) }
                )
            }
        }

        // Daily Reflection Report
        item {
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(Loc.t(lang, "گزارش آزاد پایان روز", "Daily Reflection"), style = MaterialTheme.typography.titleMedium, color = palette.reportAccent)
                        TextButton(onClick = { onSaveReport(reportDraft); reportDirty = false }) {
                            Text(Loc.t(lang, "ذخیره", "Save"), color = palette.accent, fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedTextField(
                        value = reportDraft,
                        onValueChange = { reportDraft = it; reportDirty = true },
                        placeholder = { Text(Loc.t(lang, "امروز چطور گذشت؟ نکته مهم یا درس امروز را بنویس…", "How did today go? Write a quick reflection…")) },
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }

        item { Spacer(Modifier.height(76.dp)) }
    }
}

@Composable
private fun TopIconBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, tint: Color, onClick: () -> Unit) {
    val palette = LocalRoozPalette.current
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SectionHeaderRow(title: String, count: Int, accent: Color, lang: String, onAdd: () -> Unit) {
    val palette = LocalRoozPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(accent))
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.text)
            Text(
                Loc.digits(lang, count),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(palette.surfaceSubtle).padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        IconButton(onClick = onAdd, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.Add, null, tint = accent)
        }
    }
}

@Composable
private fun EmptyHintCard(text: String) {
    val palette = LocalRoozPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceSubtle)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .padding(vertical = 16.dp, horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
    }
}

@Composable
private fun TaskCardRow(
    lang: String,
    task: TaskItem,
    category: CategoryItem?,
    goal: GoalItem?,
    isFocused: Boolean,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onFocus: () -> Unit,
    todayIso: String = Jalali.todayIso(),
    onJumpToDate: (String) -> Unit = {},
    onCarryOrMove: (targetDateIso: String, keepCopy: Boolean) -> Unit
) {
    val palette = LocalRoozPalette.current
    val isRtl = Loc.isRtl(lang)
    val isPastTask = task.date < todayIso && !task.isDone
    val isCarried = !task.carriedToDate.isNullOrBlank()
    var showCarryMenu by remember { mutableStateOf(false) }
    val priorityColor = when (task.priority) {
        "high" -> palette.danger
        "low" -> palette.success
        else -> palette.warning
    }
    val subDone = task.subtasks.count { it.isDone }

    Surface(
        shape = RoundedCornerShape(15.dp),
        color = if (isFocused) palette.accentSoft else palette.surface,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isCarried && !task.isDone) 0.72f else 1f)
            .border(1.dp, if (isFocused) palette.accent else palette.border, RoundedCornerShape(15.dp))
            .clickable { onEdit() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top
        ) {
            IconButton(onClick = onToggle, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = if (task.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (task.isDone) palette.success else priorityColor
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (task.isStarred) {
                        Icon(Icons.Rounded.Star, null, tint = Color(0xFFD97706), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                    }
                    if (!task.recurrenceId.isNullOrBlank()) {
                        Icon(Icons.Rounded.Repeat, null, tint = palette.textMuted, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(3.dp))
                    }
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = if (task.isDone) palette.textMuted else palette.text,
                        textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (task.type == "hourly" && !task.startTime.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, null, tint = palette.hourlyAccent, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(2.dp))
                            val start = task.startTime.orEmpty()
                            val end = task.endTime.orEmpty()
                            val range = if (end.isNotBlank()) "\u200E$start–$end\u200E" else "\u200E$start\u200E"
                            Text(Loc.digits(lang, range), style = MaterialTheme.typography.labelSmall, color = palette.hourlyAccent)
                        }
                    }
                    if (category != null) {
                        val c = parseHexColor(category.color, palette.accent)
                        Row(
                            modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(c.copy(alpha = 0.14f)).padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(c))
                            Spacer(Modifier.width(4.dp))
                            Text(category.name, style = MaterialTheme.typography.labelSmall, color = c)
                        }
                    }
                    if (goal != null) {
                        val gc = parseHexColor(goal.color, palette.accent)
                        Row(
                            modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(gc.copy(alpha = 0.12f)).padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Flag, null, tint = gc, modifier = Modifier.size(10.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(goal.title, style = MaterialTheme.typography.labelSmall, color = gc, maxLines = 1)
                        }
                    }
                    if (task.estimatedMinutes != null && task.estimatedMinutes > 0) {
                        Text(FormatHelper.formatMinutes(lang, task.estimatedMinutes), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    }
                    if (task.actualSeconds > 0) {
                        Text("⏱ ${FormatHelper.formatActualShort(lang, task.actualSeconds)}", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                    }
                    if (task.subtasks.isNotEmpty()) {
                        Text("${Loc.digits(lang, subDone)}/${Loc.digits(lang, task.subtasks.size)}", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    }
                    if (!task.carriedToDate.isNullOrBlank()) {
                        val cDate = task.carriedToDate
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(palette.surfaceSubtle)
                                .border(1.dp, palette.border, RoundedCornerShape(99.dp))
                                .clickable { onJumpToDate(cDate) }
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = palette.textMuted, modifier = Modifier.size(10.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(
                                Loc.t(lang, "منتقل‌شده به ${Jalali.formatShort(cDate, isRtl)}", "Carried to ${Jalali.formatShort(cDate, isRtl)}"),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                    }
                }
                if (task.resultNote.isNotBlank()) {
                    Text(task.resultNote, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (onMoveUp != null || onMoveDown != null) {
                Column(verticalArrangement = Arrangement.Center) {
                    if (canMoveUp && onMoveUp != null) {
                        IconButton(onClick = onMoveUp, modifier = Modifier.size(22.dp)) {
                            Icon(Icons.Rounded.KeyboardArrowUp, null, tint = palette.textMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (canMoveDown && onMoveDown != null) {
                        IconButton(onClick = onMoveDown, modifier = Modifier.size(22.dp)) {
                            Icon(Icons.Rounded.KeyboardArrowDown, null, tint = palette.textMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            if (!task.isDone) {
                Box {
                    IconButton(onClick = { showCarryMenu = true }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            Loc.t(lang, if (isPastTask) "انتقال به امروز یا فردا" else "انتقال یا کپی به روز بعد", if (isPastTask) "Move to Today or Tomorrow" else "Move or Copy Next"),
                            tint = if (isPastTask) palette.accent else palette.textMuted,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showCarryMenu,
                        onDismissRequest = { showCarryMenu = false }
                    ) {
                        val tomorrowIso = Jalali.addDaysIso(todayIso, 1)
                        if (isPastTask) {
                            DropdownMenuItem(
                                text = { Text(Loc.t(lang, "انتقال به امروز (${Jalali.formatShort(todayIso, isRtl)})", "Move to Today (${Jalali.formatShort(todayIso, isRtl)})")) },
                                onClick = { showCarryMenu = false; onCarryOrMove(todayIso, false) }
                            )
                            DropdownMenuItem(
                                text = { Text(Loc.t(lang, "انتقال به فردا (${Jalali.formatShort(tomorrowIso, isRtl)})", "Move to Tomorrow (${Jalali.formatShort(tomorrowIso, isRtl)})")) },
                                onClick = { showCarryMenu = false; onCarryOrMove(tomorrowIso, false) }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(Loc.t(lang, "کپی به امروز (حفظ سابقه)", "Copy to Today (keep history)")) },
                                onClick = { showCarryMenu = false; onCarryOrMove(todayIso, true) }
                            )
                            DropdownMenuItem(
                                text = { Text(Loc.t(lang, "کپی به فردا (حفظ سابقه)", "Copy to Tomorrow (keep history)")) },
                                onClick = { showCarryMenu = false; onCarryOrMove(tomorrowIso, true) }
                            )
                        } else {
                            val nextIso = Jalali.addDaysIso(task.date, 1)
                            DropdownMenuItem(
                                text = { Text(Loc.t(lang, "انتقال به ${Jalali.formatShort(nextIso, isRtl)}", "Move to ${Jalali.formatShort(nextIso, isRtl)}")) },
                                onClick = { showCarryMenu = false; onCarryOrMove(nextIso, false) }
                            )
                            DropdownMenuItem(
                                text = { Text(Loc.t(lang, "کپی به ${Jalali.formatShort(nextIso, isRtl)} (حفظ سابقه)", "Copy to ${Jalali.formatShort(nextIso, isRtl)} (keep history)")) },
                                onClick = { showCarryMenu = false; onCarryOrMove(nextIso, true) }
                            )
                        }
                    }
                }
                IconButton(onClick = onFocus, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Timer, Loc.t(lang, "تایمر", "Focus"), tint = if (isFocused) palette.accent else palette.textMuted, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

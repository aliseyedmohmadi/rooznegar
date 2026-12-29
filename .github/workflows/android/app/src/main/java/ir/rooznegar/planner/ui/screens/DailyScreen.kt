package ir.rooznegar.planner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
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
import ir.rooznegar.planner.model.TaskItem
import ir.rooznegar.planner.ui.theme.LocalRoozPalette
import ir.rooznegar.planner.ui.theme.parseHexColor

@Composable
fun DailyScreen(
    lang: String,
    selectedDate: String,
    data: AppData,
    focusedTaskId: String?,
    focusRunning: Boolean,
    focusElapsedSeconds: Int,
    onChangeDate: (String) -> Unit,
    onOpenCalendar: () -> Unit,
    onAddTask: (type: String) -> Unit,
    onEditTask: (TaskItem) -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onStartFocus: (TaskItem) -> Unit,
    onPauseResumeFocus: () -> Unit,
    onStopFocus: () -> Unit,
    onSaveReport: (String) -> Unit
) {
    val palette = LocalRoozPalette.current
    val isRtl = Loc.isRtl(lang)
    val dayTasks = remember(data.tasks, selectedDate) {
        data.tasks.filter { it.date == selectedDate }
    }
    val hourlyTasks = remember(dayTasks) {
        dayTasks.filter { it.type == "hourly" }.sortedBy { it.startTime ?: "99:99" }
    }
    val freeTasks = remember(dayTasks) {
        dayTasks.filter { it.type != "hourly" }.sortedWith(
            compareByDescending<TaskItem> { it.isStarred }
                .thenBy { when (it.priority) { "high" -> 0; "medium" -> 1; else -> 2 } }
                .thenBy { it.sortOrder }
        )
    }
    val doneCount = dayTasks.count { it.isDone }
    val totalCount = dayTasks.size
    val progress = if (totalCount == 0) 0f else doneCount.toFloat() / totalCount.toFloat()
    val pct = (progress * 100).toInt()
    val catMap = remember(data.categories) { data.categories.associateBy { it.id } }

    var reportDraft by remember(selectedDate) {
        mutableStateOf(data.dailyReports[selectedDate]?.content ?: "")
    }
    LaunchedEffect(data.dailyReports[selectedDate]?.content, selectedDate) {
        val saved = data.dailyReports[selectedDate]?.content ?: ""
        if (saved != reportDraft && reportDraft.isBlank()) reportDraft = saved
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg),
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
                    IconButton(
                        onClick = onOpenCalendar,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surface)
                            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                    ) {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            contentDescription = Loc.t(lang, "تقویم شمسی", "Jalali Calendar"),
                            tint = palette.accent
                        )
                    }
                }

                // Date stepper strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { onChangeDate(Jalali.addDaysIso(selectedDate, -1)) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = palette.textSecondary)
                    }
                    TextButton(onClick = { onChangeDate(Jalali.todayIso()) }) {
                        Text(
                            Loc.t(lang, "امروز", "Today"),
                            fontWeight = FontWeight.Bold,
                            color = palette.accent
                        )
                    }
                    IconButton(onClick = { onChangeDate(Jalali.addDaysIso(selectedDate, 1)) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = palette.textSecondary)
                    }
                }
            }
        }

        // Progress Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            Loc.t(lang, "پیشرفت روزانه", "Daily Progress"),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text
                        )
                        Text(
                            "${Loc.digits(lang, doneCount)}/${Loc.digits(lang, totalCount)} • ${Loc.percent(lang, pct)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (pct == 100 && totalCount > 0) palette.success else palette.accent
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = if (pct == 100 && totalCount > 0) palette.success else palette.accent,
                        trackColor = palette.surfaceSubtle
                    )
                }
            }
        }

        // Active Focus Timer Banner
        if (focusedTaskId != null) {
            val fTask = data.tasks.firstOrNull { it.id == focusedTaskId }
            if (fTask != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.accentSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Timer, null, tint = palette.accent)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    fTask.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.text
                                )
                                Text(
                                    Loc.digits(lang, FormatHelper.formatClock(focusElapsedSeconds)),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent
                                )
                            }
                            IconButton(onClick = onPauseResumeFocus) {
                                Icon(
                                    if (focusRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    null,
                                    tint = palette.accent
                                )
                            }
                            IconButton(onClick = onStopFocus) {
                                Icon(Icons.Rounded.Stop, null, tint = palette.danger)
                            }
                        }
                    }
                }
            }
        }

        // Hourly section header
        item {
            SectionHeaderRow(
                title = Loc.t(lang, "برنامه ساعتی", "Scheduled"),
                count = hourlyTasks.size,
                accent = palette.hourlyAccent,
                lang = lang,
                onAdd = { onAddTask("hourly") }
            )
        }
        if (hourlyTasks.isEmpty()) {
            item {
                EmptyHintCard(Loc.t(lang, "کار ساعتی ثبت نشده است", "No scheduled tasks for this day"))
            }
        } else {
            items(hourlyTasks, key = { it.id }) { task ->
                TaskCardRow(
                    lang = lang,
                    task = task,
                    category = task.categoryId?.let { catMap[it] },
                    isFocused = focusedTaskId == task.id,
                    onToggle = { onToggleTask(task) },
                    onEdit = { onEditTask(task) },
                    onFocus = { onStartFocus(task) }
                )
            }
        }

        // Free tasks header
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeaderRow(
                title = Loc.t(lang, "کارهای روزانه", "Tasks"),
                count = freeTasks.size,
                accent = palette.freeAccent,
                lang = lang,
                onAdd = { onAddTask("free") }
            )
        }
        if (freeTasks.isEmpty()) {
            item {
                EmptyHintCard(Loc.t(lang, "هنوز کاری اضافه نکرده‌ای", "No tasks yet — tap + to add one"))
            }
        } else {
            items(freeTasks, key = { it.id }) { task ->
                TaskCardRow(
                    lang = lang,
                    task = task,
                    category = task.categoryId?.let { catMap[it] },
                    isFocused = focusedTaskId == task.id,
                    onToggle = { onToggleTask(task) },
                    onEdit = { onEditTask(task) },
                    onFocus = { onStartFocus(task) }
                )
            }
        }

        // Daily Report Card
        item {
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            Loc.t(lang, "گزارش و جمع‌بندی روز", "Daily Reflection"),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.reportAccent
                        )
                        TextButton(onClick = { onSaveReport(reportDraft) }) {
                            Text(Loc.t(lang, "ذخیره گزارش", "Save"), color = palette.accent, fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedTextField(
                        value = reportDraft,
                        onValueChange = { reportDraft = it },
                        placeholder = {
                            Text(Loc.t(lang, "امروز چطور گذشت؟ نکته مهم یا درس امروز را بنویس…", "How did today go? Write a quick reflection…"))
                        },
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
private fun SectionHeaderRow(
    title: String,
    count: Int,
    accent: Color,
    lang: String,
    onAdd: () -> Unit
) {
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
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(palette.surfaceSubtle)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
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
            .padding(vertical = 18.dp, horizontal = 14.dp),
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
    isFocused: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onFocus: () -> Unit
) {
    val palette = LocalRoozPalette.current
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
            .border(
                1.dp,
                if (isFocused) palette.accent else palette.border,
                RoundedCornerShape(15.dp)
            )
            .clickable { onEdit() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            IconButton(onClick = onToggle, modifier = Modifier.size(34.dp)) {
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
                        Icon(
                            Icons.Rounded.Star,
                            null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (task.type == "hourly" && !task.startTime.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, null, tint = palette.hourlyAccent, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            val range = if (!task.endTime.isNullOrBlank()) "${task.startTime}–${task.endTime}" else task.startTime
                            Text(
                                Loc.digits(lang, range),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.hourlyAccent
                            )
                        }
                    }
                    if (category != null) {
                        val c = parseHexColor(category.color, palette.accent)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(c.copy(alpha = 0.14f))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(c))
                            Spacer(Modifier.width(4.dp))
                            Text(category.name, style = MaterialTheme.typography.labelSmall, color = c)
                        }
                    }
                    if (task.estimatedMinutes != null && task.estimatedMinutes > 0) {
                        Text(
                            FormatHelper.formatMinutes(lang, task.estimatedMinutes),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                    if (task.subtasks.isNotEmpty()) {
                        Text(
                            "${Loc.digits(lang, subDone)}/${Loc.digits(lang, task.subtasks.size)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                if (task.resultNote.isNotBlank()) {
                    Text(
                        text = task.resultNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!task.isDone) {
                IconButton(onClick = onFocus, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Rounded.Timer,
                        contentDescription = Loc.t(lang, "شروع تایمر", "Start focus"),
                        tint = if (isFocused) palette.accent else palette.textMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

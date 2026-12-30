package ir.rooznegar.planner.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import ir.rooznegar.planner.model.CategoryItem
import ir.rooznegar.planner.model.DayTemplate
import ir.rooznegar.planner.model.FormatHelper
import ir.rooznegar.planner.model.GoalItem
import ir.rooznegar.planner.model.InboxItem
import ir.rooznegar.planner.model.RecurrenceRule
import ir.rooznegar.planner.model.SubtaskItem
import ir.rooznegar.planner.model.TemplateTaskItem
import ir.rooznegar.planner.model.newId
import ir.rooznegar.planner.ui.theme.LocalRoozPalette
import ir.rooznegar.planner.ui.theme.parseHexColor

@Composable
fun InboxEditorDialog(
    lang: String,
    initial: InboxItem,
    categories: List<CategoryItem>,
    onSave: (InboxItem) -> Unit,
    onDelete: (InboxItem) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalRoozPalette.current
    val formKey = initial.id
    var title by remember(formKey) { mutableStateOf(initial.title) }
    var note by remember(formKey) { mutableStateOf(initial.note) }
    var priority by remember(formKey) { mutableStateOf(initial.priority) }
    var categoryId by remember(formKey) { mutableStateOf(initial.categoryId) }
    var newSub by remember(formKey) { mutableStateOf("") }
    val subs = remember(formKey) { mutableStateListOf<SubtaskItem>().apply { addAll(initial.subtasks) } }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .border(1.dp, palette.border, RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            color = palette.surfaceElevated
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(Loc.t(lang, "ویرایش آیتم صندوق", "Edit Inbox Item"), style = MaterialTheme.typography.titleLarge, color = palette.text)
                    IconButton(onClick = { onDelete(initial); onDismiss() }) {
                        Icon(Icons.Rounded.DeleteOutline, null, tint = palette.danger)
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(Loc.t(lang, "عنوان", "Title")) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("high", "medium", "low").forEach { p ->
                        val sel = priority == p
                        val dot = when (p) { "high" -> palette.danger; "low" -> palette.success; else -> palette.warning }
                        Row(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (sel) dot.copy(alpha = 0.14f) else palette.surfaceSubtle)
                                .border(1.dp, if (sel) dot else palette.border, RoundedCornerShape(10.dp))
                                .clickable { priority = p }.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
                            Spacer(Modifier.width(5.dp))
                            Text(FormatHelper.priorityLabel(lang, p), style = MaterialTheme.typography.labelMedium, color = if (sel) dot else palette.textSecondary)
                        }
                    }
                }
                if (categories.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(99.dp))
                                .background(if (categoryId == null) palette.accentSoft else palette.surfaceSubtle)
                                .border(1.dp, if (categoryId == null) palette.accent else palette.border, RoundedCornerShape(99.dp))
                                .clickable { categoryId = null }.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) { Text(Loc.t(lang, "بدون دسته", "None"), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary) }
                        categories.forEach { cat ->
                            val c = parseHexColor(cat.color, palette.accent)
                            val sel = categoryId == cat.id
                            Row(
                                modifier = Modifier.clip(RoundedCornerShape(99.dp))
                                    .background(if (sel) c.copy(alpha = 0.16f) else palette.surfaceSubtle)
                                    .border(1.dp, if (sel) c else palette.border, RoundedCornerShape(99.dp))
                                    .clickable { categoryId = cat.id }.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(c))
                                Spacer(Modifier.width(5.dp))
                                Text(cat.name, style = MaterialTheme.typography.labelSmall, color = palette.text)
                            }
                        }
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(Loc.t(lang, "توضیحات", "Note")) }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                Text(Loc.t(lang, "زیرکارها", "Subtasks"), style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                subs.forEachIndexed { idx, s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = s.isDone, onCheckedChange = { subs[idx] = s.copy(isDone = it) }, colors = CheckboxDefaults.colors(checkedColor = palette.success))
                        Text(s.title, modifier = Modifier.weight(1f), color = palette.text, style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { subs.removeAt(idx) }) { Icon(Icons.Rounded.Close, null, tint = palette.textMuted, modifier = Modifier.size(18.dp)) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newSub, onValueChange = { newSub = it }, placeholder = { Text(Loc.t(lang, "افزودن زیرکار…", "Add subtask…")) }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp))
                    IconButton(onClick = {
                        val t = newSub.trim()
                        if (t.isNotEmpty()) { subs.add(SubtaskItem(title = t)); newSub = "" }
                    }) { Icon(Icons.Rounded.Add, null, tint = palette.accent) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(Loc.t(lang, "انصراف", "Cancel"), color = palette.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val t = title.trim()
                            if (t.isNotEmpty()) {
                                onSave(initial.copy(title = t, note = note.trim(), priority = priority, categoryId = categoryId, subtasks = subs.toList()))
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(Loc.t(lang, "ذخیره", "Save")) }
                }
            }
        }
    }
}

@Composable
fun RecurrenceEditorDialog(
    lang: String,
    initial: RecurrenceRule,
    categories: List<CategoryItem>,
    goals: List<GoalItem>,
    onSave: (RecurrenceRule) -> Unit,
    onDelete: (RecurrenceRule) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalRoozPalette.current
    val isRtl = Loc.isRtl(lang)
    val formKey = initial.id
    var title by remember(formKey) { mutableStateOf(initial.title) }
    var type by remember(formKey) { mutableStateOf(initial.type) }
    var start by remember(formKey) { mutableStateOf(initial.startTime ?: "08:00") }
    var end by remember(formKey) { mutableStateOf(initial.endTime ?: "09:00") }
    var priority by remember(formKey) { mutableStateOf(initial.priority) }
    var categoryId by remember(formKey) { mutableStateOf(initial.categoryId) }
    var goalId by remember(formKey) { mutableStateOf(initial.goalId) }
    var estText by remember(formKey) { mutableStateOf(initial.estimatedMinutes?.toString() ?: "") }
    var timeErr by remember(formKey) { mutableStateOf("") }
    val days = remember(formKey) { mutableStateListOf<Int>().apply { addAll(initial.daysOfWeek) } }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .border(1.dp, palette.border, RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            color = palette.surfaceElevated
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(Loc.t(lang, "ویرایش قانون تکرار", "Edit Recurring Rule"), style = MaterialTheme.typography.titleLarge, color = palette.text)
                    IconButton(onClick = { onDelete(initial); onDismiss() }) { Icon(Icons.Rounded.DeleteOutline, null, tint = palette.danger) }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(Loc.t(lang, "عنوان", "Title")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("free" to Loc.t(lang, "آزاد", "Free"), "hourly" to Loc.t(lang, "ساعتی", "Hourly")).forEach { (id, lbl) ->
                        val sel = type == id
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (sel) palette.accentSoft else palette.surfaceSubtle)
                                .border(1.dp, if (sel) palette.accent else palette.border, RoundedCornerShape(10.dp))
                                .clickable { type = id; timeErr = "" }.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(lbl, color = if (sel) palette.accent else palette.textSecondary, fontWeight = FontWeight.SemiBold) }
                    }
                }
                if (type == "hourly") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = start, onValueChange = { start = it; timeErr = "" }, label = { Text(Loc.t(lang, "شروع", "Start")) }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = end, onValueChange = { end = it; timeErr = "" }, label = { Text(Loc.t(lang, "پایان", "End")) }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    if (timeErr.isNotBlank()) {
                        Text(timeErr, style = MaterialTheme.typography.labelSmall, color = palette.danger)
                    }
                }
                OutlinedTextField(value = estText, onValueChange = { estText = it }, label = { Text(Loc.t(lang, "تخمین زمان (دقیقه)", "Estimate (min)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(Loc.t(lang, "روزهای تکرار (خالی = هر روز)", "Days (empty = every day)"), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val labels = if (isRtl) Jalali.weekdayShort else Jalali.weekdayShortEn
                    for (i in 0..6) {
                        val sel = days.contains(i)
                        Box(
                            modifier = Modifier.size(36.dp).clip(CircleShape)
                                .background(if (sel) palette.accent else palette.surfaceSubtle)
                                .clickable { if (sel) days.remove(i) else days.add(i) },
                            contentAlignment = Alignment.Center
                        ) { Text(labels[i], color = if (sel) palette.accentText else palette.textSecondary, style = MaterialTheme.typography.labelSmall) }
                    }
                }
                if (categories.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(99.dp))
                                .background(if (categoryId == null) palette.accentSoft else palette.surfaceSubtle)
                                .clickable { categoryId = null }.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) { Text(Loc.t(lang, "بدون دسته", "None"), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary) }
                        categories.forEach { cat ->
                            val c = parseHexColor(cat.color, palette.accent)
                            val sel = categoryId == cat.id
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(99.dp))
                                    .background(if (sel) c.copy(alpha = 0.16f) else palette.surfaceSubtle)
                                    .border(1.dp, if (sel) c else palette.border, RoundedCornerShape(99.dp))
                                    .clickable { categoryId = cat.id }.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) { Text(cat.name, style = MaterialTheme.typography.labelSmall, color = palette.text) }
                        }
                    }
                }
                val activeGoals = goals.filter { !it.isArchived || it.id == initial.goalId }
                if (activeGoals.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(99.dp))
                                .background(if (goalId == null) palette.accentSoft else palette.surfaceSubtle)
                                .clickable { goalId = null }.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) { Text(Loc.t(lang, "بدون هدف", "No goal"), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary) }
                        activeGoals.forEach { g ->
                            val gc = parseHexColor(g.color, palette.accent)
                            val sel = goalId == g.id
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(99.dp))
                                    .background(if (sel) gc.copy(alpha = 0.16f) else palette.surfaceSubtle)
                                    .border(1.dp, if (sel) gc else palette.border, RoundedCornerShape(99.dp))
                                    .clickable { goalId = g.id }.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) { Text(g.title, style = MaterialTheme.typography.labelSmall, color = palette.text) }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(Loc.t(lang, "انصراف", "Cancel"), color = palette.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val t = title.trim()
                            if (t.isNotEmpty()) {
                                var normStart: String? = null
                                var normEnd: String? = null
                                if (type == "hourly") {
                                    normStart = FormatHelper.normalizeTimeHHmm(start)
                                    normEnd = FormatHelper.normalizeTimeHHmm(end)
                                    val sm = FormatHelper.parseTimeMinutes(normStart)
                                    val em = FormatHelper.parseTimeMinutes(normEnd)
                                    if (normStart == null || normEnd == null || sm == null || em == null) {
                                        timeErr = Loc.t(lang, "فرمت ساعت نامعتبر است (مثال: 09:30).", "Invalid time format (e.g. 09:30).")
                                        return@Button
                                    }
                                    if (em <= sm) {
                                        timeErr = Loc.t(lang, "ساعت پایان باید بعد از شروع باشد.", "End time must be after start time.")
                                        return@Button
                                    }
                                }
                                val est = Jalali.normalizeDigits(estText).trim().toIntOrNull()?.takeIf { it in 1..1440 }
                                onSave(
                                    initial.copy(
                                        title = t,
                                        type = type,
                                        startTime = if (type == "hourly") normStart else null,
                                        endTime = if (type == "hourly") normEnd else null,
                                        priority = priority,
                                        categoryId = categoryId,
                                        goalId = goalId,
                                        estimatedMinutes = est,
                                        daysOfWeek = days.toList()
                                    )
                                )
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(Loc.t(lang, "ذخیره", "Save")) }
                }
            }
        }
    }
}

@Composable
fun RecurringDeleteChoiceDialog(
    lang: String,
    taskTitle: String,
    onDeleteOnlyThisDay: () -> Unit,
    onDeleteEntireRule: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalRoozPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.surfaceElevated,
            modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(Loc.t(lang, "حذف کار تکرارشونده", "Delete Recurring Task"), style = MaterialTheme.typography.titleMedium, color = palette.text)
                Text(
                    Loc.t(lang, "«$taskTitle» یک کار تکرارشونده است. چطور حذف شود؟", "\"$taskTitle\" is recurring. How should it be deleted?"),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Button(
                    onClick = { onDeleteOnlyThisDay(); onDismiss() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                    shape = RoundedCornerShape(12.dp)
                ) { Text(Loc.t(lang, "فقط این روز حذف شود", "Skip only this day")) }
                OutlinedButton(
                    onClick = { onDeleteEntireRule(); onDismiss() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) { Text(Loc.t(lang, "حذف کامل قانون تکرار", "Delete entire recurring rule"), color = palette.danger) }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(Loc.t(lang, "انصراف", "Cancel"), color = palette.textSecondary) }
                }
            }
        }
    }
}

@Composable
fun FullDayTemplateEditorDialog(
    lang: String,
    initial: DayTemplate?,
    categories: List<CategoryItem>,
    onSave: (DayTemplate) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalRoozPalette.current
    val formKey = initial?.id ?: "__new__"
    var name by remember(formKey) { mutableStateOf(initial?.name ?: "") }
    val items = remember(formKey) { mutableStateListOf<TemplateTaskItem>().apply { addAll(initial?.items ?: emptyList()) } }
    var newTitle by remember(formKey) { mutableStateOf("") }
    var newType by remember(formKey) { mutableStateOf("free") }
    var newStart by remember(formKey) { mutableStateOf("09:00") }
    var newEnd by remember(formKey) { mutableStateOf("10:00") }
    var newPriority by remember(formKey) { mutableStateOf("medium") }
    var itemErr by remember(formKey) { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .border(1.dp, palette.border, RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            color = palette.surfaceElevated
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (initial == null) Loc.t(lang, "ساخت قالب خالی جدید", "New Day Template")
                    else Loc.t(lang, "ویرایش قالب روزانه", "Edit Day Template"),
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.text
                )
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(Loc.t(lang, "نام قالب (مثلاً روز کاری)", "Template name")) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))

                // Add item bar
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(palette.surfaceSubtle).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, placeholder = { Text(Loc.t(lang, "عنوان کار داخل قالب…", "Task title…")) }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp))
                        IconButton(onClick = {
                            val t = newTitle.trim()
                            if (t.isNotEmpty()) {
                                var normStart: String? = null
                                var normEnd: String? = null
                                if (newType == "hourly") {
                                    normStart = FormatHelper.normalizeTimeHHmm(newStart)
                                    normEnd = FormatHelper.normalizeTimeHHmm(newEnd)
                                    val sm = FormatHelper.parseTimeMinutes(normStart)
                                    val em = FormatHelper.parseTimeMinutes(normEnd)
                                    if (normStart == null || normEnd == null || sm == null || em == null) {
                                        itemErr = Loc.t(lang, "فرمت ساعت نامعتبر است (مثال: 09:30).", "Invalid time format (e.g. 09:30).")
                                        return@IconButton
                                    }
                                    if (em <= sm) {
                                        itemErr = Loc.t(lang, "ساعت پایان باید بعد از شروع باشد.", "End time must be after start time.")
                                        return@IconButton
                                    }
                                }
                                itemErr = ""
                                items.add(
                                    TemplateTaskItem(
                                        id = newId("tt"),
                                        title = t,
                                        type = newType,
                                        startTime = if (newType == "hourly") normStart else null,
                                        endTime = if (newType == "hourly") normEnd else null,
                                        priority = newPriority
                                    )
                                )
                                newTitle = ""
                            }
                        }) { Icon(Icons.Rounded.Add, null, tint = palette.accent) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf("free" to Loc.t(lang, "آزاد", "Free"), "hourly" to Loc.t(lang, "ساعتی", "Hourly")).forEach { (id, lbl) ->
                            val sel = newType == id
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) palette.accentSoft else palette.surface)
                                    .clickable { newType = id; itemErr = "" }.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (sel) palette.accent else palette.textSecondary) }
                        }
                        Spacer(Modifier.width(4.dp))
                        listOf("high", "medium", "low").forEach { p ->
                            val sel = newPriority == p
                            val dot = when (p) { "high" -> palette.danger; "low" -> palette.success; else -> palette.warning }
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) dot.copy(alpha = 0.16f) else palette.surface)
                                    .border(1.dp, if (sel) dot else palette.border, RoundedCornerShape(8.dp))
                                    .clickable { newPriority = p }.padding(horizontal = 7.dp, vertical = 4.dp)
                            ) { Text(FormatHelper.priorityLabel(lang, p), style = MaterialTheme.typography.labelSmall, color = if (sel) dot else palette.textSecondary) }
                        }
                    }
                    if (newType == "hourly") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newStart,
                                onValueChange = { newStart = it; itemErr = "" },
                                label = { Text(Loc.t(lang, "شروع", "Start")) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            OutlinedTextField(
                                value = newEnd,
                                onValueChange = { newEnd = it; itemErr = "" },
                                label = { Text(Loc.t(lang, "پایان", "End")) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                        if (itemErr.isNotBlank()) {
                            Text(itemErr, style = MaterialTheme.typography.labelSmall, color = palette.danger)
                        }
                    }
                }

                LazyColumn(modifier = Modifier.heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(items, key = { it.id }) { ti ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(palette.surfaceSubtle).padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ti.title, style = MaterialTheme.typography.bodyMedium, color = palette.text)
                                if (ti.type == "hourly" && !ti.startTime.isNullOrBlank()) {
                                    Text(Loc.digits(lang, "\u200E${ti.startTime.orEmpty()}–${ti.endTime.orEmpty()}\u200E"), style = MaterialTheme.typography.labelSmall, color = palette.hourlyAccent)
                                }
                            }
                            IconButton(onClick = { items.removeAll { it.id == ti.id } }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, null, tint = palette.danger, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(Loc.t(lang, "انصراف", "Cancel"), color = palette.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val n = name.trim()
                            if (n.isNotEmpty()) {
                                onSave(
                                    (initial ?: DayTemplate(id = newId("tpl"), name = n, createdAt = ir.rooznegar.planner.data.Storage.nowIso())).copy(
                                        name = n,
                                        items = items.toList()
                                    )
                                )
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(Loc.t(lang, "ذخیره قالب", "Save Template")) }
                }
            }
        }
    }
}

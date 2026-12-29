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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import ir.rooznegar.planner.model.CategoryItem
import ir.rooznegar.planner.model.FormatHelper
import ir.rooznegar.planner.model.GoalItem
import ir.rooznegar.planner.model.SubtaskItem
import ir.rooznegar.planner.model.TaskItem
import ir.rooznegar.planner.model.newId
import ir.rooznegar.planner.ui.theme.LocalRoozPalette
import ir.rooznegar.planner.ui.theme.parseHexColor

@Composable
fun TaskEditorDialog(
    lang: String,
    initial: TaskItem?,
    defaultDate: String,
    defaultType: String = "free",
    categories: List<CategoryItem>,
    goals: List<GoalItem>,
    onSave: (TaskItem) -> Unit,
    onDelete: ((TaskItem) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalRoozPalette.current
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: defaultType) }
    var startTime by remember { mutableStateOf(initial?.startTime ?: "09:00") }
    var endTime by remember { mutableStateOf(initial?.endTime ?: "10:00") }
    var priority by remember { mutableStateOf(initial?.priority ?: "medium") }
    var isStarred by remember { mutableStateOf(initial?.isStarred ?: false) }
    var categoryId by remember { mutableStateOf(initial?.categoryId) }
    var goalId by remember { mutableStateOf(initial?.goalId) }
    var estText by remember { mutableStateOf(initial?.estimatedMinutes?.toString() ?: "") }
    var resultNote by remember { mutableStateOf(initial?.resultNote ?: "") }
    var newSubtask by remember { mutableStateOf("") }
    val subtasks = remember {
        mutableStateListOf<SubtaskItem>().apply {
            addAll(initial?.subtasks ?: emptyList())
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .border(1.dp, palette.border, RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            color = palette.surfaceElevated
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (initial == null) Loc.t(lang, "کار جدید", "New Task")
                        else Loc.t(lang, "ویرایش کار", "Edit Task"),
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.text
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { isStarred = !isStarred }) {
                            Icon(
                                imageVector = if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = null,
                                tint = if (isStarred) Color(0xFFD97706) else palette.textMuted
                            )
                        }
                        if (initial != null && onDelete != null) {
                            IconButton(onClick = {
                                onDelete(initial)
                                onDismiss()
                            }) {
                                Icon(Icons.Rounded.DeleteOutline, null, tint = palette.danger)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(Loc.t(lang, "عنوان کار", "Task title")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                // Type toggle
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("free" to Loc.t(lang, "آزاد", "Free"), "hourly" to Loc.t(lang, "ساعتی", "Hourly"))
                        .forEach { (id, label) ->
                            val selected = type == id
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) palette.accentSoft else palette.surfaceSubtle)
                                    .border(
                                        1.dp,
                                        if (selected) palette.accent else palette.border,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { type = id }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) palette.accent else palette.textSecondary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                }

                if (type == "hourly") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = startTime,
                            onValueChange = { startTime = it },
                            label = { Text(Loc.t(lang, "شروع (HH:mm)", "Start")) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = endTime,
                            onValueChange = { endTime = it },
                            label = { Text(Loc.t(lang, "پایان (HH:mm)", "End")) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                // Priority
                Text(
                    Loc.t(lang, "اولویت", "Priority"),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("high", "medium", "low").forEach { p ->
                        val selected = priority == p
                        val dot = when (p) {
                            "high" -> palette.danger
                            "low" -> palette.success
                            else -> palette.warning
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) dot.copy(alpha = 0.14f) else palette.surfaceSubtle)
                                .border(1.dp, if (selected) dot else palette.border, RoundedCornerShape(10.dp))
                                .clickable { priority = p }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                FormatHelper.priorityLabel(lang, p),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) dot else palette.textSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // Categories
                if (categories.isNotEmpty()) {
                    Text(
                        Loc.t(lang, "دسته‌بندی", "Category"),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val noneSel = categoryId == null
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(if (noneSel) palette.accentSoft else palette.surfaceSubtle)
                                .border(1.dp, if (noneSel) palette.accent else palette.border, RoundedCornerShape(99.dp))
                                .clickable { categoryId = null }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                Loc.t(lang, "بدون دسته", "None"),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (noneSel) palette.accent else palette.textSecondary
                            )
                        }
                        categories.forEach { cat ->
                            val c = parseHexColor(cat.color, palette.accent)
                            val sel = categoryId == cat.id
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (sel) c.copy(alpha = 0.16f) else palette.surfaceSubtle)
                                    .border(1.dp, if (sel) c else palette.border, RoundedCornerShape(99.dp))
                                    .clickable { categoryId = cat.id }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(c))
                                Spacer(Modifier.width(6.dp))
                                Text(cat.name, style = MaterialTheme.typography.labelMedium, color = palette.text)
                            }
                        }
                    }
                }

                // Estimate
                OutlinedTextField(
                    value = estText,
                    onValueChange = { estText = it },
                    label = { Text(Loc.t(lang, "زمان تخمینی (دقیقه - اختیاری)", "Estimate (min - optional)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                // Active goals selector
                val activeGoals = goals.filter { !it.isArchived }
                if (activeGoals.isNotEmpty()) {
                    Text(
                        Loc.t(lang, "اتصال به هدف", "Link to goal"),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(if (goalId == null) palette.accentSoft else palette.surfaceSubtle)
                                .border(1.dp, if (goalId == null) palette.accent else palette.border, RoundedCornerShape(99.dp))
                                .clickable { goalId = null }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(Loc.t(lang, "هیچ‌کدام", "None"), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        activeGoals.forEach { g ->
                            val sel = goalId == g.id
                            val gc = parseHexColor(g.color, palette.accent)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (sel) gc.copy(alpha = 0.16f) else palette.surfaceSubtle)
                                    .border(1.dp, if (sel) gc else palette.border, RoundedCornerShape(99.dp))
                                    .clickable { goalId = g.id }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(g.title, style = MaterialTheme.typography.labelSmall, color = palette.text)
                            }
                        }
                    }
                }

                // Result note
                OutlinedTextField(
                    value = resultNote,
                    onValueChange = { resultNote = it },
                    label = { Text(Loc.t(lang, "نتیجه / یادداشت", "Result / Note")) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                // Subtasks
                Text(
                    Loc.t(lang, "زیرکارها", "Subtasks"),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                subtasks.forEachIndexed { idx, sub ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = sub.isDone,
                            onCheckedChange = { subtasks[idx] = sub.copy(isDone = it) },
                            colors = CheckboxDefaults.colors(checkedColor = palette.success)
                        )
                        Text(sub.title, modifier = Modifier.weight(1f), color = palette.text, style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { subtasks.removeAt(idx) }) {
                            Icon(Icons.Rounded.Close, null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newSubtask,
                        onValueChange = { newSubtask = it },
                        placeholder = { Text(Loc.t(lang, "افزودن زیرکار…", "Add subtask…")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    IconButton(onClick = {
                        val trimmed = newSubtask.trim()
                        if (trimmed.isNotEmpty()) {
                            subtasks.add(SubtaskItem(title = trimmed))
                            newSubtask = ""
                        }
                    }) {
                        Icon(Icons.Rounded.Add, null, tint = palette.accent)
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(Loc.t(lang, "انصراف", "Cancel"), color = palette.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val trimmed = title.trim()
                            if (trimmed.isEmpty()) return@Button
                            val est = Jalali.normalizeDigits(estText).trim().toIntOrNull()?.takeIf { it in 1..1440 }
                            val result = (initial ?: TaskItem(id = newId("task"), date = defaultDate)).copy(
                                title = trimmed,
                                type = type,
                                startTime = if (type == "hourly") startTime.trim().ifEmpty { null } else null,
                                endTime = if (type == "hourly") endTime.trim().ifEmpty { null } else null,
                                priority = priority,
                                isStarred = isStarred,
                                categoryId = categoryId,
                                goalId = goalId,
                                estimatedMinutes = est,
                                resultNote = resultNote.trim(),
                                subtasks = subtasks.toList()
                            )
                            onSave(result)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(Loc.t(lang, "ذخیره", "Save"))
                    }
                }
            }
        }
    }
}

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import ir.rooznegar.planner.data.SecurityHelper
import ir.rooznegar.planner.model.AppData
import ir.rooznegar.planner.model.CategoryPaletteColors
import ir.rooznegar.planner.model.GoalItem
import ir.rooznegar.planner.model.HabitHelper
import ir.rooznegar.planner.model.HabitItem
import ir.rooznegar.planner.model.InboxItem
import ir.rooznegar.planner.model.PeriodHelper
import ir.rooznegar.planner.model.RecurrenceRule
import ir.rooznegar.planner.ui.theme.AllPalettes
import ir.rooznegar.planner.ui.theme.LocalRoozPalette
import ir.rooznegar.planner.ui.theme.parseHexColor

@Composable
fun InboxScreen(
    lang: String,
    items: List<InboxItem>,
    onAdd: (title: String, note: String) -> Unit,
    onMoveToDate: (InboxItem, String) -> Unit,
    onDelete: (InboxItem) -> Unit
) {
    val palette = LocalRoozPalette.current
    var draft by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val today = remember { Jalali.todayIso() }
    val tomorrow = remember(today) { Jalali.addDaysIso(today, 1) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(palette.bg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(Loc.t(lang, "صندوق ورودی", "Inbox"), style = MaterialTheme.typography.headlineSmall, color = palette.text)
            Text(
                Loc.t(lang, "کارهای بدون تاریخ را ثبت کن و به امروز یا فردا منتقل کن", "Capture ideas and move them to Today or Tomorrow"),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        }
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = { Text(Loc.t(lang, "عنوان کار یا ایده…", "Quick capture…")) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = {
                                val t = draft.trim()
                                if (t.isNotEmpty()) {
                                    onAdd(t, note.trim())
                                    draft = ""
                                    note = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                        ) { Icon(Icons.Rounded.Add, null) }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = { Text(Loc.t(lang, "توضیح کوتاه (اختیاری)…", "Optional note…")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }
        if (items.isEmpty()) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palette.surfaceSubtle).border(1.dp, palette.border, RoundedCornerShape(14.dp)).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) { Text(Loc.t(lang, "صندوق ورودی خالی است ✨", "Your inbox is empty ✨"), color = palette.textMuted) }
            }
        } else {
            items(items, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = palette.surface,
                    modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(15.dp))
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.bodyLarge, color = palette.text)
                            if (item.note.isNotBlank()) Text(item.note, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                        }
                        IconButton(onClick = { onMoveToDate(item, today) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Today, Loc.t(lang, "به امروز", "To Today"), tint = palette.accent, modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = { onMoveToDate(item, tomorrow) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.WbSunny, Loc.t(lang, "به فردا", "To Tomorrow"), tint = palette.warning, modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = { onDelete(item) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = palette.danger, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(76.dp)) }
    }
}

@Composable
fun GoalsHabitsHubScreen(
    lang: String,
    data: AppData,
    onAddGoal: (title: String, scope: String, color: String) -> Unit,
    onToggleArchiveGoal: (GoalItem) -> Unit,
    onDeleteGoal: (GoalItem) -> Unit,
    onAddHabit: (title: String, color: String) -> Unit,
    onToggleHabitDate: (String, String) -> Unit,
    onDeleteHabit: (HabitItem) -> Unit,
    onAddRecurrence: (title: String, type: String, startTime: String?, endTime: String?, days: List<Int>) -> Unit,
    onToggleRecurrenceActive: (RecurrenceRule) -> Unit,
    onDeleteRecurrence: (RecurrenceRule) -> Unit
) {
    val palette = LocalRoozPalette.current
    var subTab by remember { mutableStateOf("goals") } // goals | habits | recurring

    Column(modifier = Modifier.fillMaxSize().background(palette.bg)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "goals" to Loc.t(lang, "اهداف", "Goals"),
                "habits" to Loc.t(lang, "عادت‌ها", "Habits"),
                "recurring" to Loc.t(lang, "تکرارشونده", "Recurring")
            ).forEach { (id, lbl) ->
                val sel = subTab == id
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (sel) palette.accent else palette.surface)
                        .border(1.dp, if (sel) palette.accent else palette.border, RoundedCornerShape(12.dp))
                        .clickable { subTab = id }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(lbl, color = if (sel) palette.accentText else palette.textSecondary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        when (subTab) {
            "habits" -> HabitsBody(lang, data.habits, data.habitLogs, onAddHabit, onToggleHabitDate, onDeleteHabit)
            "recurring" -> RecurringBody(lang, data.recurrenceRules, onAddRecurrence, onToggleRecurrenceActive, onDeleteRecurrence)
            else -> GoalsBody(lang, data, onAddGoal, onToggleArchiveGoal, onDeleteGoal)
        }
    }
}

@Composable
private fun GoalsBody(
    lang: String,
    data: AppData,
    onAddGoal: (String, String, String) -> Unit,
    onToggleArchiveGoal: (GoalItem) -> Unit,
    onDeleteGoal: (GoalItem) -> Unit
) {
    val palette = LocalRoozPalette.current
    var draft by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf("week") }
    var showArchived by remember { mutableStateOf(false) }
    val visible = remember(data.goals, showArchived) { data.goals.filter { it.isArchived == showArchived } }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("week" to Loc.t(lang, "هفتگی", "Weekly"), "month" to Loc.t(lang, "ماهانه", "Monthly")).forEach { (id, lbl) ->
                            val sel = scope == id
                            Box(
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) palette.accentSoft else palette.surfaceSubtle)
                                    .border(1.dp, if (sel) palette.accent else palette.border, RoundedCornerShape(10.dp))
                                    .clickable { scope = id }.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(lbl, color = if (sel) palette.accent else palette.textSecondary, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft, onValueChange = { draft = it },
                            placeholder = { Text(Loc.t(lang, "عنوان هدف…", "Goal title…")) },
                            singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = {
                                val t = draft.trim()
                                if (t.isNotEmpty()) {
                                    onAddGoal(t, scope, CategoryPaletteColors[(data.goals.size + 3) % CategoryPaletteColors.size])
                                    draft = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                        ) { Icon(Icons.Rounded.Add, null) }
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { showArchived = !showArchived }) {
                    Text(
                        if (showArchived) Loc.t(lang, "نمایش اهداف فعال", "Show Active")
                        else Loc.t(lang, "نمایش آرشیو", "Show Archived"),
                        color = palette.textSecondary
                    )
                }
            }
        }
        items(visible, key = { it.id }) { goal ->
            val linked = data.tasks.filter { it.goalId == goal.id }
            val done = linked.count { it.isDone }
            val prog = if (linked.isEmpty()) 0f else done.toFloat() / linked.size
            val gc = parseHexColor(goal.color, palette.accent)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(gc))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(goal.title, style = MaterialTheme.typography.titleMedium, color = palette.text)
                            Text(PeriodHelper.formatGoalPeriod(lang, goal), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                        }
                        Text("${Loc.digits(lang, done)}/${Loc.digits(lang, linked.size)}", style = MaterialTheme.typography.labelLarge, color = gc)
                        IconButton(onClick = { onToggleArchiveGoal(goal) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Archive, null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeleteGoal(goal) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = palette.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                    LinearProgressIndicator(progress = { prog }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)), color = gc, trackColor = palette.surfaceSubtle)
                }
            }
        }
        item { Spacer(Modifier.height(76.dp)) }
    }
}

@Composable
private fun HabitsBody(
    lang: String,
    habits: List<HabitItem>,
    logs: Map<String, List<String>>,
    onAddHabit: (String, String) -> Unit,
    onToggleHabitDate: (String, String) -> Unit,
    onDeleteHabit: (HabitItem) -> Unit
) {
    val palette = LocalRoozPalette.current
    var draft by remember { mutableStateOf("") }
    val today = remember { Jalali.todayIso() }
    val last7 = remember(today) { (6 downTo 0).map { Jalali.addDaysIso(today, -it) } }
    val isRtl = Loc.isRtl(lang)

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft, onValueChange = { draft = it },
                    placeholder = { Text(Loc.t(lang, "عادت جدید (مثلاً مطالعه ۲۰ دقیقه)…", "New habit…")) },
                    singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)
                )
                Button(
                    onClick = {
                        val t = draft.trim()
                        if (t.isNotEmpty()) {
                            onAddHabit(t, CategoryPaletteColors[habits.size % CategoryPaletteColors.size])
                            draft = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                ) { Icon(Icons.Rounded.Add, null) }
            }
        }
        items(habits, key = { it.id }) { habit ->
            val hc = parseHexColor(habit.color, palette.success)
            val streak = HabitHelper.currentStreak(logs, habit.id, today)
            val best = HabitHelper.bestStreak(logs, habit.id)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(hc))
                        Spacer(Modifier.width(8.dp))
                        Text(habit.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = palette.text)
                        Row(
                            modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(palette.warning.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.LocalFireDepartment, null, tint = palette.warning, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(Loc.digits(lang, streak), style = MaterialTheme.typography.labelSmall, color = palette.warning, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = { onDeleteHabit(habit) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        last7.forEach { dIso ->
                            val done = HabitHelper.isDoneOnDate(logs, habit.id, dIso)
                            val j = Jalali.isoToJalali(dIso)
                            val wd = if (isRtl) Jalali.weekdayShort[Jalali.getIranianWeekday(dIso)] else Jalali.weekdayShortEn[Jalali.getIranianWeekday(dIso)]
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (done) hc else palette.surfaceSubtle)
                                    .border(1.dp, if (dIso == today && !done) hc else Color.Transparent, RoundedCornerShape(10.dp))
                                    .clickable { onToggleHabitDate(habit.id, dIso) }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                Text(wd, style = MaterialTheme.typography.labelSmall, color = if (done) Color.White else palette.textMuted)
                                Text(Loc.digits(lang, j.day), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (done) Color.White else palette.text)
                            }
                        }
                    }
                    Text(Loc.t(lang, "بهترین رکورد: ${Jalali.toPersianDigits(best)} روز", "Best streak: $best days"), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                }
            }
        }
        item { Spacer(Modifier.height(76.dp)) }
    }
}

@Composable
private fun RecurringBody(
    lang: String,
    rules: List<RecurrenceRule>,
    onAdd: (title: String, type: String, startTime: String?, endTime: String?, days: List<Int>) -> Unit,
    onToggleActive: (RecurrenceRule) -> Unit,
    onDelete: (RecurrenceRule) -> Unit
) {
    val palette = LocalRoozPalette.current
    val isRtl = Loc.isRtl(lang)
    var title by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("free") }
    var start by remember { mutableStateOf("08:00") }
    var end by remember { mutableStateOf("09:00") }
    val days = remember { mutableStateListOf<Int>() }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title, onValueChange = { title = it },
                        placeholder = { Text(Loc.t(lang, "عنوان کار تکرارشونده…", "Recurring task title…")) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("free" to Loc.t(lang, "آزاد", "Free"), "hourly" to Loc.t(lang, "ساعتی", "Hourly")).forEach { (id, lbl) ->
                            val sel = type == id
                            Box(
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) palette.accentSoft else palette.surfaceSubtle)
                                    .border(1.dp, if (sel) palette.accent else palette.border, RoundedCornerShape(10.dp))
                                    .clickable { type = id }.padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(lbl, color = if (sel) palette.accent else palette.textSecondary, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    if (type == "hourly") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = start, onValueChange = { start = it }, label = { Text(Loc.t(lang, "شروع", "Start")) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = end, onValueChange = { end = it }, label = { Text(Loc.t(lang, "پایان", "End")) }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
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
                    Button(
                        onClick = {
                            val t = title.trim()
                            if (t.isNotEmpty()) {
                                onAdd(t, type, if (type == "hourly") start.trim() else null, if (type == "hourly") end.trim() else null, days.toList())
                                title = ""
                                days.clear()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(Loc.t(lang, "افزودن قانون تکرار", "Add Recurring Rule")) }
                }
            }
        }
        items(rules, key = { it.id }) { rule ->
            Surface(
                shape = RoundedCornerShape(15.dp),
                color = palette.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(15.dp))
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = palette.text)
                        Text(
                            PeriodHelper.formatRecurrenceDays(lang, rule) +
                                if (rule.type == "hourly" && !rule.startTime.isNullOrBlank()) " • ${Loc.digits(lang, rule.startTime.orEmpty())}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                    Switch(checked = rule.isActive, onCheckedChange = { onToggleActive(rule) })
                    IconButton(onClick = { onDelete(rule) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, null, tint = palette.danger, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        item { Spacer(Modifier.height(76.dp)) }
    }
}

@Composable
fun SettingsScreen(
    lang: String,
    currentThemeId: String,
    data: AppData,
    autoBackupCount: Int,
    onSelectLanguage: (String) -> Unit,
    onSelectTheme: (String) -> Unit,
    onUpdateSettings: (Map<String, String>) -> Unit,
    onAddCategory: (String, String) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onSetPinClick: () -> Unit,
    onClearPinClick: () -> Unit,
    onLockNowClick: () -> Unit,
    onPinWidgetClick: () -> Unit,
    onRefreshWidgetClick: () -> Unit,
    onRunAutoBackupNow: () -> Unit,
    onCloudSyncAction: (mode: String, url: String, token: String) -> Unit,
    onOpenExportDialog: () -> Unit,
    onImportJson: () -> Unit
) {
    val palette = LocalRoozPalette.current
    var newCatName by remember { mutableStateOf("") }
    var newCatColorIdx by remember { mutableStateOf(0) }

    val focusInit = data.getIntSetting("pomodoro_focus_minutes", 25, 5, 120)
    val shortInit = data.getIntSetting("pomodoro_short_break_minutes", 5, 1, 30)
    val longInit = data.getIntSetting("pomodoro_long_break_minutes", 15, 5, 60)
    var focusText by remember(focusInit) { mutableStateOf(focusInit.toString()) }
    var shortText by remember(shortInit) { mutableStateOf(shortInit.toString()) }
    var longText by remember(longInit) { mutableStateOf(longInit.toString()) }

    val capInit = data.getIntSetting("daily_capacity_minutes", 480, 30, 1440)
    var capText by remember(capInit) { mutableStateOf(capInit.toString()) }

    val remEnabled = data.getSetting("reminders_enabled", "1") == "1"
    val remLead = data.getIntSetting("reminder_lead_minutes", 10, 0, 120)
    val wgThemeMode = data.getSetting("widget_theme_mode", "match")
    var cloudUrl by remember(data.settings["cloud_sync_url"]) { mutableStateOf(data.getSetting("cloud_sync_url", "")) }
    var cloudTok by remember(data.settings["cloud_sync_token"]) { mutableStateOf(data.getSetting("cloud_sync_token", "")) }
    val wgFilter = data.getSetting("widget_filter", "today_overdue")
    val lockOn = SecurityHelper.isAppLockEnabled(data)

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(palette.bg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(Loc.t(lang, "تنظیمات و پشتیبان", "Settings & Backup"), style = MaterialTheme.typography.headlineSmall, color = palette.text)
        }

        // Home Screen Widget Card
        item {
            SettingsCard(Loc.t(lang, "ویجت صفحه اصلی اندروید", "Home Screen Widget")) {
                Text(
                    Loc.t(lang, "ویجت تعاملی با تیک‌زدن مستقیم کارها، فیلتر و تم روشن/تیره", "Interactive widget with one-tap checkoff, filters & light/dark glass"),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onPinWidgetClick,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Widgets, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(Loc.t(lang, "افزودن ویجت به صفحه", "Add Widget"))
                    }
                    OutlinedButton(onClick = onRefreshWidgetClick, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(17.dp), tint = palette.text)
                    }
                }
                Text(Loc.t(lang, "تم ویجت:", "Widget Theme:"), style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "match" to Loc.t(lang, "هم‌رنگ برنامه", "Match"),
                        "light" to Loc.t(lang, "روشن", "Light"),
                        "dark" to Loc.t(lang, "تیره", "Dark")
                    ).forEach { (id, lbl) ->
                        val sel = wgThemeMode == id
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (sel) palette.accentSoft else palette.surfaceSubtle)
                                .border(1.dp, if (sel) palette.accent else palette.border, RoundedCornerShape(10.dp))
                                .clickable { onUpdateSettings(mapOf("widget_theme_mode" to id)); onRefreshWidgetClick() }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(lbl, style = MaterialTheme.typography.labelMedium, color = if (sel) palette.accent else palette.text) }
                    }
                }
                Text(Loc.t(lang, "فیلتر ویجت:", "Widget Filter:"), style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "today_overdue" to Loc.t(lang, "امروز و عقب‌افتاده", "Today & Overdue"),
                        "today" to Loc.t(lang, "فقط امروز", "Today"),
                        "scheduled" to Loc.t(lang, "ساعتی", "Scheduled"),
                        "important" to Loc.t(lang, "مهم", "Important"),
                        "all" to Loc.t(lang, "همه بازها", "All open")
                    ).forEach { (id, lbl) ->
                        val sel = wgFilter == id
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(99.dp))
                                .background(if (sel) palette.accentSoft else palette.surfaceSubtle)
                                .border(1.dp, if (sel) palette.accent else palette.border, RoundedCornerShape(99.dp))
                                .clickable { onUpdateSettings(mapOf("widget_filter" to id)); onRefreshWidgetClick() }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (sel) palette.accent else palette.textSecondary) }
                    }
                }
            }
        }

        // Language
        item {
            SettingsCard(Loc.t(lang, "زبان برنامه", "Language")) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("fa" to "فارسی (RTL)", "en" to "English (LTR)").forEach { (code, lbl) ->
                        val active = lang == code
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                .background(if (active) palette.accentSoft else palette.surfaceSubtle)
                                .border(1.dp, if (active) palette.accent else palette.border, RoundedCornerShape(12.dp))
                                .clickable { onSelectLanguage(code) }.padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(lbl, color = if (active) palette.accent else palette.text, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium) }
                    }
                }
            }
        }

        // Theme gallery (Settings-only!)
        item {
            SettingsCard(Loc.t(lang, "ظاهر و تم برنامه", "Appearance & Themes")) {
                AllPalettes.forEach { tp ->
                    val active = tp.id == currentThemeId
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(if (active) palette.accentSoft else palette.surfaceSubtle)
                            .border(1.dp, if (active) palette.accent else palette.border, RoundedCornerShape(12.dp))
                            .clickable { onSelectTheme(tp.id) }.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                            tp.swatches.forEach { sc ->
                                Box(Modifier.size(16.dp).clip(CircleShape).background(sc).border(1.dp, Color.Gray.copy(alpha = 0.4f), CircleShape))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(Loc.themeName(lang, tp.id), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = palette.text)
                            Text(Loc.themeDesc(lang, tp.id), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                        }
                        if (active) Icon(Icons.Rounded.Check, null, tint = palette.accent)
                    }
                }
            }
        }

        // Pomodoro & Capacity
        item {
            SettingsCard(Loc.t(lang, "پومودورو و ظرفیت روزانه", "Pomodoro & Daily Capacity")) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(Triple(25, 5, 15), Triple(45, 10, 20), Triple(50, 10, 20)).forEach { (f, s, l) ->
                        OutlinedButton(
                            onClick = {
                                focusText = f.toString(); shortText = s.toString(); longText = l.toString()
                                onUpdateSettings(mapOf("pomodoro_focus_minutes" to "$f", "pomodoro_short_break_minutes" to "$s", "pomodoro_long_break_minutes" to "$l"))
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 6.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) { Text("${Loc.digits(lang, f)}/${Loc.digits(lang, s)}/${Loc.digits(lang, l)}", style = MaterialTheme.typography.labelSmall, color = palette.text) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = focusText, onValueChange = { focusText = it }, label = { Text(Loc.t(lang, "تمرکز", "Focus")) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = shortText, onValueChange = { shortText = it }, label = { Text(Loc.t(lang, "کوتاه", "Short")) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = longText, onValueChange = { longText = it }, label = { Text(Loc.t(lang, "بلند", "Long")) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = capText, onValueChange = { capText = it }, label = { Text(Loc.t(lang, "ظرفیت روزانه (دقیقه)", "Daily capacity (min)")) }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(
                        onClick = {
                            val f = Jalali.normalizeDigits(focusText).toIntOrNull()?.coerceIn(5, 120) ?: 25
                            val s = Jalali.normalizeDigits(shortText).toIntOrNull()?.coerceIn(1, 30) ?: 5
                            val l = Jalali.normalizeDigits(longText).toIntOrNull()?.coerceIn(5, 60) ?: 15
                            val c = Jalali.normalizeDigits(capText).toIntOrNull()?.coerceIn(30, 1440) ?: 480
                            onUpdateSettings(mapOf("pomodoro_focus_minutes" to "$f", "pomodoro_short_break_minutes" to "$s", "pomodoro_long_break_minutes" to "$l", "daily_capacity_minutes" to "$c"))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text(Loc.t(lang, "ذخیره", "Save")) }
                }
            }
        }

        // Reminders
        item {
            SettingsCard(Loc.t(lang, "یادآورها و اعلان گوشی", "Notifications & Reminders")) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(Loc.t(lang, "یادآور کارهای ساعتی و پایان پومودورو", "Task & Pomodoro reminders"), style = MaterialTheme.typography.bodyMedium, color = palette.text)
                    Switch(checked = remEnabled, onCheckedChange = { onUpdateSettings(mapOf("reminders_enabled" to if (it) "1" else "0")) })
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 5, 10, 15, 30).forEach { m ->
                        val sel = remLead == m
                        val lbl = if (m == 0) Loc.t(lang, "هم‌زمان", "At start") else Loc.t(lang, "${Jalali.toPersianDigits(m)}د قبل", "${m}m before")
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(99.dp))
                                .background(if (sel) palette.accentSoft else palette.surfaceSubtle)
                                .border(1.dp, if (sel) palette.accent else palette.border, RoundedCornerShape(99.dp))
                                .clickable { onUpdateSettings(mapOf("reminder_lead_minutes" to "$m")) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) { Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (sel) palette.accent else palette.textSecondary) }
                    }
                }
            }
        }

        // Security / App Lock
        item {
            SettingsCard(Loc.t(lang, "قفل برنامه (PIN / رمز)", "App Lock (PIN / Passphrase)")) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onSetPinClick,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (lockOn) Loc.t(lang, "تغییر رمز", "Change PIN") else Loc.t(lang, "فعال‌سازی قفل", "Enable Lock"))
                    }
                    if (lockOn) {
                        OutlinedButton(onClick = onLockNowClick, shape = RoundedCornerShape(10.dp)) { Text(Loc.t(lang, "قفل فوری", "Lock"), color = palette.text) }
                        OutlinedButton(onClick = onClearPinClick, shape = RoundedCornerShape(10.dp)) { Text(Loc.t(lang, "حذف", "Off"), color = palette.danger) }
                    }
                }
            }
        }

        // Categories
        item {
            SettingsCard(Loc.t(lang, "دسته‌بندی‌ها", "Categories")) {
                data.categories.forEach { cat ->
                    val c = parseHexColor(cat.color, palette.accent)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(c))
                        Spacer(Modifier.width(8.dp))
                        Text(cat.name, modifier = Modifier.weight(1f), color = palette.text)
                        Text(Loc.digits(lang, data.tasks.count { it.categoryId == cat.id }), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                        IconButton(onClick = { onDeleteCategory(cat.id) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryPaletteColors.forEachIndexed { idx, hex ->
                        val c = parseHexColor(hex, palette.accent)
                        Box(
                            modifier = Modifier.size(24.dp).clip(CircleShape).background(c)
                                .border(if (newCatColorIdx == idx) 2.5.dp else 0.dp, palette.text, CircleShape)
                                .clickable { newCatColorIdx = idx }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newCatName, onValueChange = { newCatName = it },
                        placeholder = { Text(Loc.t(lang, "نام دسته‌بندی جدید…", "New category…")) },
                        singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)
                    )
                    IconButton(onClick = {
                        val trimmed = newCatName.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddCategory(trimmed, CategoryPaletteColors[newCatColorIdx])
                            newCatName = ""
                        }
                    }) { Icon(Icons.Rounded.Add, null, tint = palette.accent) }
                }
            }
        }

        // Cloud Sync & Gemini MCP Connector
        item {
            SettingsCard(Loc.t(lang, "همگام‌سازی ابری (ویندوز ↔ اندروید ↔ Gemini)", "Cloud Sync (Windows ↔ Android ↔ Gemini)")) {
                Text(
                    Loc.t(
                        lang,
                        "آدرس سرور Cloudflare Worker و رمز SYNC_TOKEN را وارد کن تا با دسکتاپ و جمنای همگام شوی",
                        "Enter your Cloudflare Worker URL and SYNC_TOKEN to sync with Windows & Gemini MCP"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                OutlinedTextField(
                    value = cloudUrl,
                    onValueChange = { cloudUrl = it },
                    label = { Text(Loc.t(lang, "آدرس سرور", "Server URL")) },
                    placeholder = { Text("https://rooznegar-mcp.yourname.workers.dev") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
                OutlinedTextField(
                    value = cloudTok,
                    onValueChange = { cloudTok = it },
                    label = { Text(Loc.t(lang, "رمز دسترسی (SYNC_TOKEN)", "Sync Token")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        Loc.t(lang, "همگام‌سازی خودکار هر ۱ دقیقه", "Auto-sync every 1 minute"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.text
                    )
                    Switch(
                        checked = data.getSetting("cloud_sync_auto", "1") == "1",
                        onCheckedChange = { onUpdateSettings(mapOf("cloud_sync_auto" to if (it) "1" else "0")) }
                    )
                }
                Button(
                    onClick = { onCloudSyncAction("smart", cloudUrl, cloudTok) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(Loc.t(lang, "همگام‌سازی هوشمند الان", "Smart Sync Now"))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onCloudSyncAction("push", cloudUrl, cloudTok) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                        Text(Loc.t(lang, "ارسال (Push)", "Push"), color = palette.text)
                    }
                    OutlinedButton(onClick = { onCloudSyncAction("pull", cloudUrl, cloudTok) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                        Text(Loc.t(lang, "دریافت (Pull)", "Pull"), color = palette.text)
                    }
                }
            }
        }

        // Backup & Export
        item {
            SettingsCard(Loc.t(lang, "پشتیبان‌گیری و خروجی کامل", "Backup & Full Export")) {
                Text(
                    Loc.t(lang, "پشتیبان‌های خودکار ذخیره‌شده: ${Jalali.toPersianDigits(autoBackupCount)} (حداکثر ۱۴ نسخه)", "Auto-backups saved: $autoBackupCount (keeps last 14)"),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onOpenExportDialog,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.FileUpload, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(Loc.t(lang, "خروجی / چاپ", "Export / Print"))
                    }
                    OutlinedButton(onClick = onImportJson, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.FileDownload, null, modifier = Modifier.size(18.dp), tint = palette.text)
                        Spacer(Modifier.width(6.dp))
                        Text(Loc.t(lang, "بازیابی JSON", "Import JSON"), color = palette.text)
                    }
                }
                TextButton(onClick = onRunAutoBackupNow) {
                    Text(Loc.t(lang, "ایجاد نسخه پشتیبان خودکار همین الان", "Run auto-backup snapshot now"), color = palette.accent)
                }
            }
        }

        item {
            Text(Loc.t(lang, "روزنگار ۳.۲ — نسخه کامل اندروید", "Rooznegar 3.2 — Full Android Edition"), style = MaterialTheme.typography.labelSmall, color = palette.textMuted, modifier = Modifier.padding(bottom = 80.dp))
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    val palette = LocalRoozPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.surface,
        modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.text)
            content()
        }
    }
}

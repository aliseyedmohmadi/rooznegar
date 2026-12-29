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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import ir.rooznegar.planner.model.AppData
import ir.rooznegar.planner.model.CategoryPaletteColors
import ir.rooznegar.planner.model.GoalItem
import ir.rooznegar.planner.model.HabitHelper
import ir.rooznegar.planner.model.HabitItem
import ir.rooznegar.planner.model.InboxItem
import ir.rooznegar.planner.ui.theme.AllPalettes
import ir.rooznegar.planner.ui.theme.LocalRoozPalette
import ir.rooznegar.planner.ui.theme.parseHexColor

@Composable
fun InboxScreen(
    lang: String,
    items: List<InboxItem>,
    onAdd: (String) -> Unit,
    onMoveToToday: (InboxItem) -> Unit,
    onDelete: (InboxItem) -> Unit
) {
    val palette = LocalRoozPalette.current
    var draft by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                Loc.t(lang, "صندوق ورودی", "Inbox"),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.text
            )
            Text(
                Loc.t(lang, "کارهای بدون تاریخ را اینجا جمع کن و هر وقت آماده بودی به امروز منتقل کن", "Capture ideas here and schedule them to Today when ready"),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text(Loc.t(lang, "ثبت سریع کار یا ایده…", "Quick capture…")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                Button(
                    onClick = {
                        val t = draft.trim()
                        if (t.isNotEmpty()) {
                            onAdd(t)
                            draft = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Icon(Icons.Rounded.Add, null)
                }
            }
        }
        if (items.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceSubtle)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        Loc.t(lang, "صندوق ورودی خالی است ✨", "Your inbox is empty ✨"),
                        color = palette.textMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(items, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = palette.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.border, RoundedCornerShape(15.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.bodyLarge, color = palette.text)
                            if (item.note.isNotBlank()) {
                                Text(item.note, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                            }
                        }
                        IconButton(onClick = { onMoveToToday(item) }) {
                            Icon(Icons.Rounded.Today, Loc.t(lang, "انتقال به امروز", "Move to Today"), tint = palette.accent)
                        }
                        IconButton(onClick = { onDelete(item) }) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = palette.danger)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(76.dp)) }
    }
}

@Composable
fun HabitsScreen(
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                Loc.t(lang, "ردیاب عادت‌ها", "Habits"),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.text
            )
            Text(
                Loc.t(lang, "زنجیره ۷ روز اخیر خود را حفظ کن", "Keep your 7-day streak going"),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text(Loc.t(lang, "عادت جدید (مثلاً مطالعه ۲۰ دقیقه)…", "New habit…")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                Button(
                    onClick = {
                        val t = draft.trim()
                        if (t.isNotEmpty()) {
                            val color = CategoryPaletteColors[habits.size % CategoryPaletteColors.size]
                            onAddHabit(t, color)
                            draft = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Icon(Icons.Rounded.Add, null)
                }
            }
        }
        if (habits.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceSubtle)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(Loc.t(lang, "هنوز عادتی ثبت نشده است", "No habits yet"), color = palette.textMuted)
                }
            }
        } else {
            items(habits, key = { it.id }) { habit ->
                val hc = parseHexColor(habit.color, palette.success)
                val streak = HabitHelper.currentStreak(logs, habit.id, today)
                val best = HabitHelper.bestStreak(logs, habit.id)

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(hc))
                            Spacer(Modifier.width(8.dp))
                            Text(habit.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = palette.text)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(palette.warning.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, null, tint = palette.warning, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    Loc.digits(lang, streak),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.warning,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(onClick = { onDeleteHabit(habit) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            last7.forEach { dIso ->
                                val done = HabitHelper.isDoneOnDate(logs, habit.id, dIso)
                                val j = Jalali.isoToJalali(dIso)
                                val wd = if (isRtl) Jalali.weekdayShort[Jalali.getIranianWeekday(dIso)]
                                else Jalali.weekdayShortEn[Jalali.getIranianWeekday(dIso)]
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (done) hc else palette.surfaceSubtle)
                                        .border(
                                            1.dp,
                                            if (dIso == today && !done) hc else Color.Transparent,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { onToggleHabitDate(habit.id, dIso) }
                                        .padding(horizontal = 9.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        wd,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (done) Color.White else palette.textMuted
                                    )
                                    Text(
                                        Loc.digits(lang, j.day),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (done) Color.White else palette.text
                                    )
                                }
                            }
                        }
                        Text(
                            Loc.t(lang, "بهترین رکورد: ${Jalali.toPersianDigits(best)} روز", "Best streak: $best days"),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(76.dp)) }
    }
}

@Composable
fun GoalsScreen(
    lang: String,
    data: AppData,
    onAddGoal: (title: String, scope: String, color: String) -> Unit,
    onDeleteGoal: (GoalItem) -> Unit
) {
    val palette = LocalRoozPalette.current
    var draft by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf("week") }
    val activeGoals = remember(data.goals) { data.goals.filter { !it.isArchived } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                Loc.t(lang, "اهداف هفتگی و ماهانه", "Goals"),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.text
            )
            Text(
                Loc.t(lang, "کارهای روزانه را در ویرایش کار به اهداف خود متصل کن", "Link daily tasks to your goals from the task editor"),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        }
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("week" to Loc.t(lang, "هفتگی", "Weekly"), "month" to Loc.t(lang, "ماهانه", "Monthly"))
                            .forEach { (id, label) ->
                                val sel = scope == id
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) palette.accentSoft else palette.surfaceSubtle)
                                        .border(1.dp, if (sel) palette.accent else palette.border, RoundedCornerShape(10.dp))
                                        .clickable { scope = id }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(label, color = if (sel) palette.accent else palette.textSecondary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = { Text(Loc.t(lang, "عنوان هدف…", "Goal title…")) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = {
                                val t = draft.trim()
                                if (t.isNotEmpty()) {
                                    val c = CategoryPaletteColors[(activeGoals.size + 3) % CategoryPaletteColors.size]
                                    onAddGoal(t, scope, c)
                                    draft = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            Icon(Icons.Rounded.Add, null)
                        }
                    }
                }
            }
        }
        if (activeGoals.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceSubtle)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(Loc.t(lang, "هنوز هدفی تعریف نشده است", "No active goals yet"), color = palette.textMuted)
                }
            }
        } else {
            items(activeGoals, key = { it.id }) { goal ->
                val linked = data.tasks.filter { it.goalId == goal.id }
                val done = linked.count { it.isDone }
                val prog = if (linked.isEmpty()) 0f else done.toFloat() / linked.size.toFloat()
                val gc = parseHexColor(goal.color, palette.accent)

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(gc))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(goal.title, style = MaterialTheme.typography.titleMedium, color = palette.text)
                                Text(
                                    if (goal.scope == "month") Loc.t(lang, "هدف ماهانه", "Monthly goal")
                                    else Loc.t(lang, "هدف هفتگی", "Weekly goal"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                            Text(
                                "${Loc.digits(lang, done)}/${Loc.digits(lang, linked.size)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = gc
                            )
                            IconButton(onClick = { onDeleteGoal(goal) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                        LinearProgressIndicator(
                            progress = { prog },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = gc,
                            trackColor = palette.surfaceSubtle
                        )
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
    onSelectLanguage: (String) -> Unit,
    onSelectTheme: (String) -> Unit,
    onAddCategory: (String, String) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit
) {
    val palette = LocalRoozPalette.current
    var newCatName by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                Loc.t(lang, "تنظیمات و پشتیبان", "Settings & Backup"),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.text
            )
        }

        // Language
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(Loc.t(lang, "زبان برنامه", "Language"), style = MaterialTheme.typography.titleMedium, color = palette.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("fa" to "فارسی (RTL)", "en" to "English (LTR)").forEach { (code, label) ->
                            val active = lang == code
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) palette.accentSoft else palette.surfaceSubtle)
                                    .border(1.dp, if (active) palette.accent else palette.border, RoundedCornerShape(12.dp))
                                    .clickable { onSelectLanguage(code) }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    color = if (active) palette.accent else palette.text,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Theme gallery (matches desktop Settings-only theme switching)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        Loc.t(lang, "ظاهر و تم برنامه", "Appearance & Themes"),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text
                    )
                    AllPalettes.forEach { tp ->
                        val active = tp.id == currentThemeId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) palette.accentSoft else palette.surfaceSubtle)
                                .border(1.dp, if (active) palette.accent else palette.border, RoundedCornerShape(12.dp))
                                .clickable { onSelectTheme(tp.id) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                                tp.swatches.forEach { sc ->
                                    Box(
                                        Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(sc)
                                            .border(1.dp, Color.Gray.copy(alpha = 0.4f), CircleShape)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    Loc.themeName(lang, tp.id),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.text
                                )
                                Text(
                                    Loc.themeDesc(lang, tp.id),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                            if (active) {
                                Icon(Icons.Rounded.Check, null, tint = palette.accent)
                            }
                        }
                    }
                }
            }
        }

        // Categories
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(Loc.t(lang, "دسته‌بندی‌ها", "Categories"), style = MaterialTheme.typography.titleMedium, color = palette.text)
                    data.categories.forEach { cat ->
                        val c = parseHexColor(cat.color, palette.accent)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(c))
                            Spacer(Modifier.width(8.dp))
                            Text(cat.name, modifier = Modifier.weight(1f), color = palette.text)
                            IconButton(onClick = { onDeleteCategory(cat.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newCatName,
                            onValueChange = { newCatName = it },
                            placeholder = { Text(Loc.t(lang, "نام دسته‌بندی جدید…", "New category…")) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        IconButton(onClick = {
                            val trimmed = newCatName.trim()
                            if (trimmed.isNotEmpty()) {
                                val c = CategoryPaletteColors[data.categories.size % CategoryPaletteColors.size]
                                onAddCategory(trimmed, c)
                                newCatName = ""
                            }
                        }) {
                            Icon(Icons.Rounded.Add, null, tint = palette.accent)
                        }
                    }
                }
            }
        }

        // Backup Export / Import (100% compatible with desktop planner.json)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        Loc.t(lang, "پشتیبان‌گیری و همگام‌سازی فایل", "Backup & Transfer (JSON)"),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text
                    )
                    Text(
                        Loc.t(
                            lang,
                            "کاملاً سازگار با فایل planner.json نسخه دسکتاپ ویندوز",
                            "Fully compatible with desktop Windows planner.json"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onExportJson,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.FileUpload, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(Loc.t(lang, "خروجی JSON", "Export"))
                        }
                        OutlinedButton(
                            onClick = onImportJson,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.FileDownload, null, modifier = Modifier.size(18.dp), tint = palette.text)
                            Spacer(Modifier.width(6.dp))
                            Text(Loc.t(lang, "بازیابی JSON", "Import"), color = palette.text)
                        }
                    }
                }
            }
        }

        item {
            Text(
                Loc.t(lang, "روزنگار ۳.۲ — کاملاً آفلاین", "Rooznegar 3.2 — 100% Offline"),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                modifier = Modifier.padding(bottom = 80.dp)
            )
        }
    }
}

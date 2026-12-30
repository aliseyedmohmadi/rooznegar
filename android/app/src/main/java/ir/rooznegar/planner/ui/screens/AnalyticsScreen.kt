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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import ir.rooznegar.planner.model.AppData
import ir.rooznegar.planner.model.FormatHelper
import ir.rooznegar.planner.model.HabitHelper
import ir.rooznegar.planner.ui.theme.LocalRoozPalette
import ir.rooznegar.planner.ui.theme.parseHexColor
import kotlin.math.roundToInt

@Composable
fun AnalyticsScreen(
    lang: String,
    data: AppData,
    onJumpToDate: (String) -> Unit,
    onOpenExport: (String) -> Unit
) {
    val palette = LocalRoozPalette.current
    val isRtl = Loc.isRtl(lang)
    var scope by remember { mutableStateOf("week") } // "week" | "month"
    var anchorIso by remember { mutableStateOf(Jalali.todayIso()) }

    val (startIso, endIso, periodTitle) = remember(scope, anchorIso, isRtl) {
        if (scope == "month") {
            val j = Jalali.isoToJalali(anchorIso)
            val s = Jalali.jalaliToIso(j.year, j.month, 1)
            val e = Jalali.jalaliToIso(j.year, j.month, Jalali.monthLength(j.year, j.month))
            Triple(s, e, Jalali.formatMonthTitle(j.year, j.month, isRtl))
        } else {
            val s = Jalali.weekStartIso(anchorIso)
            val e = Jalali.addDaysIso(s, 6)
            Triple(s, e, "${Jalali.formatShort(s, isRtl)} – ${Jalali.formatShort(e, isRtl)}")
        }
    }

    val dates = remember(startIso, endIso) {
        val list = mutableListOf<String>()
        var c = startIso
        while (c <= endIso && list.size < 35) {
            list.add(c)
            c = Jalali.addDaysIso(c, 1)
        }
        list
    }

    val periodTasks = remember(data.tasks, startIso, endIso) {
        data.tasks.filter { it.date >= startIso && it.date <= endIso }
    }
    val totalTasks = periodTasks.size
    val doneTasks = periodTasks.count { it.isDone }
    val compPct = if (totalTasks > 0) (doneTasks * 100.0 / totalTasks).roundToInt() else 0
    val totalEstMin = periodTasks.sumOf { FormatHelper.effectiveMinutes(it) }
    val totalActSec = periodTasks.sumOf { it.actualSeconds }

    val totalHabitSlots = data.habits.size * dates.size
    val totalHabitDone = data.habits.sumOf { h ->
        dates.count { d -> HabitHelper.isDoneOnDate(data.habitLogs, h.id, d) }
    }
    val habitPct = if (totalHabitSlots > 0) (totalHabitDone * 100.0 / totalHabitSlots).roundToInt() else 0
    val maxDayTotal = dates.maxOfOrNull { d -> periodTasks.count { it.date == d } }?.coerceAtLeast(1) ?: 1
    val today = Jalali.todayIso()

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(palette.bg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    Loc.t(lang, "تحلیل و آمار", "Analytics"),
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.text
                )
                IconButton(
                    onClick = { onOpenExport(anchorIso) },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Rounded.FileUpload, Loc.t(lang, "خروجی / چاپ", "Export"), tint = palette.accent)
                }
            }
        }

        // Scope + period nav
        item {
            Surface(
                shape = RoundedCornerShape(15.dp),
                color = palette.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(15.dp))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("week" to Loc.t(lang, "هفتگی", "Weekly"), "month" to Loc.t(lang, "ماهانه", "Monthly"))
                            .forEach { (id, lbl) ->
                                val sel = scope == id
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) palette.accent else palette.surfaceSubtle)
                                        .clickable { scope = id }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        lbl,
                                        color = if (sel) palette.accentText else palette.textSecondary,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = {
                            anchorIso = if (scope == "month") {
                                val j = Jalali.isoToJalali(anchorIso)
                                val (y, m) = Jalali.shiftMonth(j.year, j.month, -1)
                                Jalali.jalaliToIso(y, m, 1)
                            } else Jalali.addDaysIso(anchorIso, -7)
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = palette.textSecondary)
                        }
                        Text(periodTitle, style = MaterialTheme.typography.titleMedium, color = palette.text)
                        IconButton(onClick = {
                            anchorIso = if (scope == "month") {
                                val j = Jalali.isoToJalali(anchorIso)
                                val (y, m) = Jalali.shiftMonth(j.year, j.month, 1)
                                Jalali.jalaliToIso(y, m, 1)
                            } else Jalali.addDaysIso(anchorIso, 7)
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = palette.textSecondary)
                        }
                    }
                }
            }
        }

        // 2x2 KPIs
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiCard(
                        Modifier.weight(1f),
                        Loc.t(lang, "نرخ انجام کارها", "Completion Rate"),
                        Loc.percent(lang, compPct),
                        if (compPct >= 75) palette.success else palette.accent
                    )
                    KpiCard(
                        Modifier.weight(1f),
                        Loc.t(lang, "انجام‌شده", "Tasks Done"),
                        "${Loc.digits(lang, doneTasks)} / ${Loc.digits(lang, totalTasks)}",
                        palette.text
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiCard(
                        Modifier.weight(1f),
                        Loc.t(lang, "تخمینی / واقعی", "Est. vs Actual"),
                        "${FormatHelper.formatMinutes(lang, totalEstMin)} / ${FormatHelper.formatActualShort(lang, totalActSec)}",
                        palette.warning
                    )
                    KpiCard(
                        Modifier.weight(1f),
                        Loc.t(lang, "پایبندی عادت‌ها", "Habit Adherence"),
                        if (totalHabitSlots > 0) Loc.percent(lang, habitPct) else "—",
                        palette.success
                    )
                }
            }
        }

        // Daily bar chart
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        Loc.t(lang, "روند انجام کارها (لمس = رفتن به آن روز)", "Daily Trend (tap bar to open day)"),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().height(136.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(if (dates.size > 14) 2.dp else 6.dp)
                    ) {
                        dates.forEach { d ->
                            val dTotal = periodTasks.count { it.date == d }
                            val dDone = periodTasks.count { it.date == d && it.isDone }
                            val totFrac = if (dTotal > 0) (dTotal.toFloat() / maxDayTotal).coerceAtLeast(0.12f) else 0.04f
                            val doneFrac = if (dDone > 0 && dTotal > 0) (dDone.toFloat() / dTotal).coerceAtLeast(0.12f) else 0f
                            val jd = Jalali.isoToJalali(d)
                            val lbl = if (dates.size <= 7) {
                                val w = Jalali.getIranianWeekday(d)
                                if (isRtl) Jalali.weekdayShort[w] else Jalali.weekdayShortEn[w]
                            } else if (dates.size <= 14) {
                                Loc.digits(lang, jd.day)
                            } else {
                                if (jd.day == 1 || (jd.day % 5 == 0 && jd.day != dates.size - 1) || d == dates.last()) Loc.digits(lang, jd.day) else ""
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable { onJumpToDate(d) },
                                verticalArrangement = Arrangement.Bottom,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (dTotal > 0 && dates.size <= 7) {
                                    Text(
                                        "${Loc.digits(lang, dDone)}/${Loc.digits(lang, dTotal)}",
                                        fontSize = 9.sp,
                                        color = palette.textMuted
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((90f * totFrac).dp)
                                        .clip(RoundedCornerShape(if (dates.size > 14) 2.dp else 5.dp))
                                        .background(if (dTotal > 0) palette.accent.copy(alpha = 0.22f) else palette.surfaceSubtle),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    if (doneFrac > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(doneFrac)
                                                .clip(RoundedCornerShape(if (dates.size > 14) 2.dp else 5.dp))
                                                .background(if (dDone == dTotal) palette.success else palette.accent)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    lbl,
                                    fontSize = if (dates.size > 14) 8.sp else 10.sp,
                                    color = if (d == today) palette.accent else palette.textMuted,
                                    fontWeight = if (d == today) FontWeight.Bold else FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    softWrap = false,
                                    overflow = TextOverflow.Visible,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Category breakdown
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        Loc.t(lang, "تفکیک بر اساس دسته‌بندی", "Category Breakdown"),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text
                    )
                    if (periodTasks.isEmpty()) {
                        Text(Loc.t(lang, "در این بازه کاری ثبت نشده", "No tasks in this period"), style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                    } else {
                        val groups = data.categories.map { c ->
                            Triple(c.name, parseHexColor(c.color, palette.accent), periodTasks.filter { it.categoryId == c.id })
                        } + listOf(
                            Triple(Loc.t(lang, "بدون دسته", "Uncategorized"), palette.textMuted, periodTasks.filter { it.categoryId.isNullOrBlank() })
                        )
                        groups.filter { it.third.isNotEmpty() }.forEach { (name, color, tasks) ->
                            val activeTasks = tasks.filter { it.carriedToDate.isNullOrBlank() }
                            val d = activeTasks.count { it.isDone }
                            val total = activeTasks.size
                            val p = if (total == 0) 0f else d.toFloat() / total
                            val act = tasks.sumOf { it.actualSeconds }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                                    Spacer(Modifier.width(8.dp))
                                    Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = palette.text)
                                    Text(
                                        "${Loc.digits(lang, d)}/${Loc.digits(lang, total)} • ${FormatHelper.formatActualShort(lang, act)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { p },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                                    color = color,
                                    trackColor = palette.surfaceSubtle
                                )
                            }
                        }
                    }
                }
            }
        }

        // Habit breakdown
        if (data.habits.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surface,
                    modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            Loc.t(lang, "پایبندی به عادت‌ها در این بازه", "Habits in this Period"),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text
                        )
                        data.habits.forEach { h ->
                            val hd = dates.count { HabitHelper.isDoneOnDate(data.habitLogs, h.id, it) }
                            val frac = if (dates.isNotEmpty()) hd.toFloat() / dates.size else 0f
                            val pct = (frac * 100).roundToInt()
                            val hc = parseHexColor(h.color, palette.success)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(hc))
                                    Spacer(Modifier.width(8.dp))
                                    Text(h.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = palette.text)
                                    Text(
                                        "${Loc.digits(lang, hd)}/${Loc.digits(lang, dates.size)} (${Loc.percent(lang, pct)})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = hc
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                                    color = hc,
                                    trackColor = palette.surfaceSubtle
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(76.dp)) }
    }
}

@Composable
private fun KpiCard(modifier: Modifier, label: String, value: String, valueColor: Color) {
    val palette = LocalRoozPalette.current
    Surface(
        modifier = modifier.border(1.dp, palette.border, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = palette.surface
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = valueColor)
        }
    }
}

package ir.rooznegar.planner.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import ir.rooznegar.planner.model.AppData
import ir.rooznegar.planner.ui.theme.LocalRoozPalette

@Composable
fun JalaliCalendarDialog(
    lang: String,
    selectedDate: String,
    data: AppData,
    onSelectDate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalRoozPalette.current
    val isRtl = Loc.isRtl(lang)
    val initial = remember(selectedDate) { Jalali.isoToJalali(selectedDate) }
    var viewYear by remember { mutableIntStateOf(initial.year) }
    var viewMonth by remember { mutableIntStateOf(initial.month) }
    val today = remember { Jalali.todayIso() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.surfaceElevated,
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.border, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = {
                        val (y, m) = Jalali.shiftMonth(viewYear, viewMonth, -1)
                        viewYear = y; viewMonth = m
                    }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = null,
                            tint = palette.text
                        )
                    }
                    Text(
                        text = Jalali.formatMonthTitle(viewYear, viewMonth, isRtl),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.text
                    )
                    IconButton(onClick = {
                        val (y, m) = Jalali.shiftMonth(viewYear, viewMonth, 1)
                        viewYear = y; viewMonth = m
                    }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = palette.text
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Weekday headers (Sat .. Fri)
                val headers = if (isRtl) Jalali.weekdayShort else Jalali.weekdayShortEn
                Row(modifier = Modifier.fillMaxWidth()) {
                    headers.forEach { wd ->
                        Text(
                            text = wd,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                val firstIso = Jalali.jalaliToIso(viewYear, viewMonth, 1)
                val startOffset = Jalali.getIranianWeekday(firstIso)
                val daysInMonth = Jalali.monthLength(viewYear, viewMonth)
                val totalCells = startOffset + daysInMonth
                val rows = (totalCells + 6) / 7

                for (r in 0 until rows) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (c in 0 until 7) {
                            val idx = r * 7 + c
                            val dayNum = idx - startOffset + 1
                            if (dayNum in 1..daysInMonth) {
                                val cellIso = Jalali.jalaliToIso(viewYear, viewMonth, dayNum)
                                val isSelected = cellIso == selectedDate
                                val isToday = cellIso == today
                                val dayTasks = data.tasks.filter { it.date == cellIso }
                                val hasReport = !data.dailyReports[cellIso]?.content.isNullOrBlank()
                                val allDone = dayTasks.isNotEmpty() && dayTasks.all { it.isDone }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isSelected -> palette.accent
                                                isToday -> palette.accentSoft
                                                else -> Color.Transparent
                                            }
                                        )
                                        .border(
                                            width = if (isToday && !isSelected) 1.dp else 0.dp,
                                            color = if (isToday && !isSelected) palette.accent else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            onSelectDate(cellIso)
                                            onDismiss()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = Loc.digits(lang, dayNum),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) palette.accentText else palette.text
                                        )
                                        if (dayTasks.isNotEmpty() || hasReport) {
                                            Spacer(Modifier.height(2.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                if (dayTasks.isNotEmpty()) {
                                                    Box(
                                                        Modifier
                                                            .size(4.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                when {
                                                                    isSelected -> palette.accentText
                                                                    allDone -> palette.success
                                                                    else -> palette.accent
                                                                }
                                                            )
                                                    )
                                                }
                                                if (hasReport) {
                                                    Box(
                                                        Modifier
                                                            .size(4.dp)
                                                            .clip(CircleShape)
                                                            .background(if (isSelected) palette.accentText else palette.warning)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Spacer(Modifier.weight(1f).aspectRatio(1f))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = {
                        onSelectDate(today)
                        onDismiss()
                    }) {
                        Text(Loc.t(lang, "برو به امروز", "Go to Today"), color = palette.accent)
                    }
                    TextButton(onClick = onDismiss) {
                        Text(Loc.t(lang, "بستن", "Close"), color = palette.textSecondary)
                    }
                }
            }
        }
    }
}

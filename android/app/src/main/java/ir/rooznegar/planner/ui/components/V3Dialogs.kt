package ir.rooznegar.planner.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import ir.rooznegar.planner.model.AppData
import ir.rooznegar.planner.model.DayTemplate
import ir.rooznegar.planner.model.FormatHelper
import ir.rooznegar.planner.model.TaskItem
import ir.rooznegar.planner.ui.theme.LocalRoozPalette

sealed class SearchResult {
    abstract val title: String
    abstract val subtitle: String
    abstract val badge: String

    data class TaskHit(val task: TaskItem, override val title: String, override val subtitle: String, override val badge: String) : SearchResult()
    data class InboxHit(val id: String, override val title: String, override val subtitle: String, override val badge: String) : SearchResult()
    data class ReportHit(val date: String, override val title: String, override val subtitle: String, override val badge: String) : SearchResult()
    data class HabitHit(override val title: String, override val subtitle: String, override val badge: String) : SearchResult()
    data class GoalHit(override val title: String, override val subtitle: String, override val badge: String) : SearchResult()
}

@Composable
fun GlobalSearchDialog(
    lang: String,
    data: AppData,
    onSelect: (SearchResult) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalRoozPalette.current
    val isRtl = Loc.isRtl(lang)
    var query by remember { mutableStateOf("") }

    val hits = remember(query, data) {
        val q = FormatHelper.normalizePersianSearch(query)
        if (q.isBlank()) emptyList()
        else buildList {
            data.tasks.forEach { t ->
                val hay = FormatHelper.normalizePersianSearch("${t.title} ${t.resultNote}")
                if (hay.contains(q)) {
                    add(SearchResult.TaskHit(t, t.title, Jalali.formatShort(t.date, isRtl), Loc.t(lang, "کار", "Task")))
                }
            }
            data.inboxItems.forEach { i ->
                val hay = FormatHelper.normalizePersianSearch("${i.title} ${i.note}")
                if (hay.contains(q)) {
                    add(SearchResult.InboxHit(i.id, i.title, i.note, Loc.t(lang, "صندوق", "Inbox")))
                }
            }
            data.dailyReports.forEach { (d, rep) ->
                if (FormatHelper.normalizePersianSearch(rep.content).contains(q)) {
                    add(SearchResult.ReportHit(d, rep.content.take(90), Jalali.formatShort(d, isRtl), Loc.t(lang, "گزارش", "Report")))
                }
            }
            data.habits.forEach { h ->
                if (FormatHelper.normalizePersianSearch(h.title).contains(q)) {
                    add(SearchResult.HabitHit(h.title, Loc.t(lang, "عادت روزانه", "Daily habit"), Loc.t(lang, "عادت", "Habit")))
                }
            }
            data.goals.forEach { g ->
                if (FormatHelper.normalizePersianSearch("${g.title} ${g.note}").contains(q)) {
                    add(SearchResult.GoalHit(g.title, g.note, Loc.t(lang, "هدف", "Goal")))
                }
            }
        }.take(40)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 28.dp)
                .border(1.dp, palette.border, RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            color = palette.surfaceElevated
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(Loc.t(lang, "جستجوی سراسری", "Global Search"), style = MaterialTheme.typography.titleLarge, color = palette.text)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(Loc.t(lang, "جستجو در کارها، گزارش‌ها، صندوق، عادت‌ها و اهداف…", "Search tasks, notes, inbox, habits, goals…")) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = palette.accent) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                if (query.isNotBlank() && hits.isEmpty()) {
                    Text(Loc.t(lang, "نتیجه‌ای پیدا نشد.", "No matches found."), color = palette.textMuted, modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(hits) { hit ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.surfaceSubtle)
                                    .clickable {
                                        onSelect(hit)
                                        onDismiss()
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(hit.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = palette.text, maxLines = 1)
                                    if (hit.subtitle.isNotBlank()) {
                                        Text(hit.subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textMuted, maxLines = 1)
                                    }
                                }
                                Text(
                                    hit.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(palette.accentSoft)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(Loc.t(lang, "بستن", "Close"), color = palette.textSecondary) }
                }
            }
        }
    }
}

@Composable
fun YesterdayReviewDialog(
    lang: String,
    undone: List<TaskItem>,
    yesterdayIso: String,
    onConfirm: (selected: List<TaskItem>, removeFromYesterday: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalRoozPalette.current
    val checkedIds = remember { mutableStateListOf<String>().apply { addAll(undone.map { it.id }) } }
    var removeOld by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(16.dp)
                .border(1.dp, palette.border, RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            color = palette.surfaceElevated
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(Loc.t(lang, "مرور کارهای ناتمام دیروز", "Yesterday's Unfinished Tasks"), style = MaterialTheme.typography.titleLarge, color = palette.text)
                Text(
                    Jalali.formatShort(yesterdayIso, Loc.isRtl(lang)),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(undone, key = { it.id }) { t ->
                        val isChk = checkedIds.contains(t.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.surfaceSubtle)
                                .clickable { if (isChk) checkedIds.remove(t.id) else checkedIds.add(t.id) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChk,
                                onCheckedChange = { if (it) checkedIds.add(t.id) else checkedIds.remove(t.id) },
                                colors = CheckboxDefaults.colors(checkedColor = palette.accent)
                            )
                            Text(t.title, style = MaterialTheme.typography.bodyMedium, color = palette.text)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { removeOld = !removeOld },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = removeOld, onCheckedChange = { removeOld = it })
                    Text(Loc.t(lang, "پس از انتقال، از لیست دیروز حذف شوند", "Remove from yesterday after moving"), style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(Loc.t(lang, "انصراف", "Cancel"), color = palette.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = checkedIds.isNotEmpty(),
                        onClick = {
                            onConfirm(undone.filter { checkedIds.contains(it.id) }, removeOld)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(Loc.t(lang, "انتقال به امروز", "Move to Today"))
                    }
                }
            }
        }
    }
}

@Composable
fun DayTemplatesDialog(
    lang: String,
    templates: List<DayTemplate>,
    currentDayTaskCount: Int,
    onCreateEmptyTemplate: () -> Unit,
    onEditTemplate: (DayTemplate) -> Unit,
    onSaveCurrentAsTemplate: (String) -> Unit,
    onApplyTemplate: (DayTemplate) -> Unit,
    onDeleteTemplate: (DayTemplate) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalRoozPalette.current
    var newName by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(16.dp)
                .border(1.dp, palette.border, RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            color = palette.surfaceElevated
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(Loc.t(lang, "قالب‌های روزانه", "Day Templates"), style = MaterialTheme.typography.titleLarge, color = palette.text)
                    OutlinedButton(onClick = onCreateEmptyTemplate, shape = RoundedCornerShape(10.dp)) {
                        Text(Loc.t(lang, "+ قالب جدید", "+ New"), color = palette.accent)
                    }
                }
                if (currentDayTaskCount > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            placeholder = { Text(Loc.t(lang, "نام قالب جدید از کارهای امروز…", "Save today as template…")) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        IconButton(onClick = {
                            val n = newName.trim()
                            if (n.isNotEmpty()) {
                                onSaveCurrentAsTemplate(n)
                                newName = ""
                            }
                        }) {
                            Icon(Icons.Rounded.BookmarkAdd, null, tint = palette.accent)
                        }
                    }
                }
                if (templates.isEmpty()) {
                    Text(Loc.t(lang, "هنوز قالبی ذخیره نکرده‌ای", "No saved templates yet"), color = palette.textMuted, modifier = Modifier.padding(vertical = 8.dp))
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(templates, key = { it.id }) { tpl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.surfaceSubtle)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tpl.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = palette.text)
                                    Text("${Loc.digits(lang, tpl.items.size)} ${Loc.t(lang, "کار", "tasks")}", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                }
                                TextButton(onClick = { onApplyTemplate(tpl); onDismiss() }) {
                                    Text(Loc.t(lang, "اعمال", "Apply"), color = palette.accent, fontWeight = FontWeight.Bold)
                                }
                                IconButton(onClick = { onEditTemplate(tpl) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Edit, null, tint = palette.textSecondary, modifier = Modifier.size(17.dp))
                                }
                                IconButton(onClick = { onDeleteTemplate(tpl) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, null, tint = palette.danger, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(Loc.t(lang, "بستن", "Close"), color = palette.textSecondary) }
                }
            }
        }
    }
}

@Composable
fun ExportDialog(
    lang: String,
    activeDate: String,
    onExportMarkdown: (startIso: String, endIso: String, title: String) -> Unit,
    onExportIcs: (startIso: String, endIso: String) -> Unit,
    onPrintPdf: (startIso: String, endIso: String, title: String) -> Unit,
    onExportPlainJson: () -> Unit,
    onExportEncryptedJson: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalRoozPalette.current
    var range by remember { mutableStateOf("day") } // day | week | month

    val (sIso, eIso, title) = remember(range, activeDate, lang) {
        when (range) {
            "week" -> {
                val s = Jalali.weekStartIso(activeDate)
                val e = Jalali.addDaysIso(s, 6)
                Triple(s, e, Loc.t(lang, "گزارش هفتگی روزنگار", "Rooznegar Weekly Report"))
            }
            "month" -> {
                val j = Jalali.isoToJalali(activeDate)
                val s = Jalali.jalaliToIso(j.year, j.month, 1)
                val e = Jalali.jalaliToIso(j.year, j.month, Jalali.monthLength(j.year, j.month))
                Triple(s, e, Loc.t(lang, "گزارش ماهانه روزنگار", "Rooznegar Monthly Report"))
            }
            else -> Triple(activeDate, activeDate, Loc.t(lang, "برنامه روزانه روزنگار", "Rooznegar Daily Plan"))
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            color = palette.surfaceElevated
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(Loc.t(lang, "خروجی، چاپ و پشتیبان", "Export, Print & Backup"), style = MaterialTheme.typography.titleLarge, color = palette.text)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "day" to Loc.t(lang, "امروز", "Day"),
                        "week" to Loc.t(lang, "هفته", "Week"),
                        "month" to Loc.t(lang, "ماه", "Month")
                    ).forEach { (id, lbl) ->
                        val sel = range == id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) palette.accent else palette.surfaceSubtle)
                                .clickable { range = id }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = if (sel) palette.accentText else palette.textSecondary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Button(
                    onClick = { onPrintPdf(sIso, eIso, title); onDismiss() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Print, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(Loc.t(lang, "چاپ / ذخیره PDF", "Print / Save PDF"))
                }
                OutlinedButton(onClick = { onExportMarkdown(sIso, eIso, title); onDismiss() }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Text(Loc.t(lang, "خروجی Markdown (.md)", "Export Markdown (.md)"), color = palette.text)
                }
                OutlinedButton(onClick = { onExportIcs(sIso, eIso); onDismiss() }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Text(Loc.t(lang, "خروجی تقویم (.ics)", "Export Calendar (.ics)"), color = palette.text)
                }
                OutlinedButton(onClick = { onExportPlainJson(); onDismiss() }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Text(Loc.t(lang, "پشتیبان JSON ساده", "Plain JSON Backup"), color = palette.text)
                }
                OutlinedButton(onClick = { onExportEncryptedJson(); onDismiss() }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(16.dp), tint = palette.accent)
                    Spacer(Modifier.width(6.dp))
                    Text(Loc.t(lang, "پشتیبان رمزگذاری‌شده (AES-256)", "Encrypted Backup (AES-256)"), color = palette.accent)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(Loc.t(lang, "بستن", "Close"), color = palette.textSecondary) }
                }
            }
        }
    }
}

@Composable
fun PassphraseDialog(
    lang: String,
    title: String,
    subtitle: String,
    requireConfirm: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalRoozPalette.current
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().imePadding().border(1.dp, palette.border, RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            color = palette.surfaceElevated
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = palette.text)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                OutlinedTextField(
                    value = p1,
                    onValueChange = { p1 = it; err = "" },
                    label = { Text(Loc.t(lang, "رمز / پین (حداقل ۴ نویسه)", "PIN / Passphrase (min 4)")) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                if (requireConfirm) {
                    OutlinedTextField(
                        value = p2,
                        onValueChange = { p2 = it; err = "" },
                        label = { Text(Loc.t(lang, "تکرار رمز", "Confirm")) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                if (err.isNotBlank()) Text(err, color = palette.danger, style = MaterialTheme.typography.labelSmall)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(Loc.t(lang, "انصراف", "Cancel"), color = palette.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (p1.trim().length < 4) {
                                err = Loc.t(lang, "حداقل ۴ نویسه لازم است.", "Minimum 4 characters required.")
                                return@Button
                            }
                            if (requireConfirm && p1 != p2) {
                                err = Loc.t(lang, "رمزها یکسان نیستند.", "Passphrases do not match.")
                                return@Button
                            }
                            onConfirm(p1)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(Loc.t(lang, "تأیید", "Confirm"))
                    }
                }
            }
        }
    }
}

@Composable
fun AppLockScreen(
    lang: String,
    onUnlockAttempt: (String, (Boolean) -> Unit) -> Unit
) {
    val palette = LocalRoozPalette.current
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize().background(palette.bg).systemBarsPadding().imePadding().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.surfaceElevated,
            modifier = Modifier.fillMaxWidth().border(1.dp, palette.border, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.Lock, null, tint = palette.accent, modifier = Modifier.size(40.dp))
                Text(Loc.t(lang, "روزنگار قفل است", "Rooznegar is Locked"), style = MaterialTheme.typography.titleLarge, color = palette.text)
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it; wrong = false },
                    label = { Text(Loc.t(lang, "پین یا رمز عبور", "PIN / Passphrase")) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    enabled = !checking,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                if (wrong) Text(Loc.t(lang, "رمز نادرست است.", "Incorrect passphrase."), color = palette.danger, style = MaterialTheme.typography.labelSmall)
                Button(
                    onClick = {
                        if (checking) return@Button
                        checking = true
                        wrong = false
                        onUnlockAttempt(pin) { ok ->
                            checking = false
                            if (!ok) wrong = true
                        }
                    },
                    enabled = !checking,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.accentText),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (checking) Loc.t(lang, "در حال بررسی…", "Verifying…") else Loc.t(lang, "باز کردن قفل", "Unlock"))
                }
            }
        }
    }
}

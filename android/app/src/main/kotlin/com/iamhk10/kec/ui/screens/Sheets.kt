package com.iamhk10.kec.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.iamhk10.kec.BuildConfig
import com.iamhk10.kec.ConfirmRequest
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.Sheet
import com.iamhk10.kec.Tab
import com.iamhk10.kec.core.Backup
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.core.ImportResult
import com.iamhk10.kec.core.ItemKind
import com.iamhk10.kec.core.PlanItem
import com.iamhk10.kec.core.Status
import com.iamhk10.kec.core.Subject
import com.iamhk10.kec.core.SubjectKind
import com.iamhk10.kec.ui.adviceText
import com.iamhk10.kec.ui.adviceTone
import com.iamhk10.kec.ui.components.*
import com.iamhk10.kec.ui.dateLong
import com.iamhk10.kec.ui.dateMid
import com.iamhk10.kec.ui.dateShort
import com.iamhk10.kec.ui.parseColor
import com.iamhk10.kec.ui.plural
import com.iamhk10.kec.ui.theme.KecTheme
import java.time.LocalDate

@Composable
fun SheetHost(vm: KecViewModel, today: LocalDate) {
    val shown = vm.sheet
    // a sheet that finishes closing must not wipe out a different sheet opened meanwhile
    val dismiss = { if (vm.sheet == shown) vm.sheet = null }
    when (val sh = shown) {
        null -> {}
        is Sheet.ClassMenu -> ClassMenuSheet(vm, sh, dismiss)
        is Sheet.Swap -> SwapSheet(vm, sh, dismiss)
        is Sheet.Extra -> ExtraSheet(vm, sh.date, dismiss)
        is Sheet.Holiday -> HolidaySheet(vm, sh.date, dismiss)
        is Sheet.SubjectDetail -> SubjectDetailSheet(vm, sh.id, today, dismiss)
        is Sheet.SubjectEdit -> SubjectEditSheet(vm, sh.id, dismiss)
        is Sheet.EntryEdit -> EntryEditSheet(vm, sh.day, sh.id, dismiss)
        is Sheet.CopyDay -> CopyDaySheet(vm, sh.from, dismiss)
        is Sheet.ImportPreview -> ImportPreviewSheet(vm, sh.result, dismiss)
        Sheet.About -> AboutSheet(vm, dismiss)
        Sheet.Profile -> ProfileSheet(vm, dismiss)
        Sheet.Setup -> SetupSheet(vm, dismiss)
        is Sheet.GpaSemester -> GpaSemesterSheet(vm, sh.id, dismiss)
        is Sheet.SemesterStart -> SemesterStartSheet(vm, sh, dismiss)
        is Sheet.Report -> ReportSheet(vm, sh.month, dismiss)
        is Sheet.MonthPrompt -> MonthPromptSheet(vm, sh.month, dismiss)
        Sheet.Paste -> PasteSheet(vm, dismiss)
        is Sheet.Fee -> FeeSheet(vm, sh, today, dismiss)
        is Sheet.MessDay -> MessDaySheet(vm, sh.date, today, dismiss)
        Sheet.MessRange -> MessRangeSheet(vm, today, dismiss)
        Sheet.MessMenu -> MessMenuSheet(vm, today, dismiss)
        Sheet.Hub -> HubSheet(vm, dismiss)
    }
    ConfirmHost(vm)
}

@Composable
fun ConfirmHost(vm: KecViewModel) {
    val req = vm.confirm ?: return
    val c = KecTheme.c
    AlertDialog(
        onDismissRequest = { vm.confirm = null },
        containerColor = c.surface,
        title = { Text(req.title, style = MaterialTheme.typography.titleLarge, color = c.ink) },
        text = { Text(req.message, style = MaterialTheme.typography.bodyMedium, color = c.ink2) },
        confirmButton = {
            KButton(req.okLabel, { vm.confirm = null; req.onOk() }, kind = if (req.danger) BtnKind.DANGER else BtnKind.PRIMARY, small = true)
        },
        dismissButton = { KButton("Cancel", { vm.confirm = null }, kind = BtnKind.GHOST, small = true) },
    )
}

private fun statusName(s: Status) = when (s) { Status.P -> "Present"; Status.A -> "Absent"; Status.C -> "Cancelled"; Status.D -> "Duty leave" }
private fun statusTone(s: Status) = when (s) { Status.P -> Tone.OK; Status.A -> Tone.BAD; Status.C -> Tone.NEUTRAL; Status.D -> Tone.DUTY }

// ====================================================================== class menu / swap / extra

@Composable
private fun ClassMenuSheet(vm: KecViewModel, sh: Sheet.ClassMenu, dismiss: () -> Unit) {
    val item = sh.item
    val s = vm.db.subject(item.sid)
    val h24 = vm.db.settings.h24
    fun mark(st: Status?, close: () -> Unit) { markItem(vm, sh.date, item, st); close() }
    KSheet(s?.name ?: "Class", dismiss) { close ->
        Text(
            dateMid(sh.date) + (item.start?.let { " · " + com.iamhk10.kec.ui.timeRange(it, item.end, h24) } ?: "") + if (item.w > 1) " · ×${item.w}" else "",
            style = MaterialTheme.typography.bodySmall, color = KecTheme.c.ink3,
        )
        MenuItem(KIcons.Check, "Present", "You attended", { mark(Status.P, close) }, Tone.OK, item.st == Status.P)
        MenuItem(KIcons.X, "Absent", "You missed it", { mark(Status.A, close) }, Tone.BAD, item.st == Status.A)
        MenuItem(KIcons.Ban, "Cancelled", "The class didn't happen \u2014 not counted", { mark(Status.C, close) }, Tone.NEUTRAL, item.st == Status.C)
        MenuItem(KIcons.Duty, "Duty / medical leave", if (vm.db.settings.dutyCounts) "Counts as present" else "Not counted", { mark(Status.D, close) }, Tone.DUTY, item.st == Status.D)
        MenuItem(KIcons.Swap, "Different subject (substitute)", "Another subject took this slot", { vm.sheet = Sheet.Swap(sh.date, item) })
        if (item.kind == ItemKind.EXTRA) MenuItem(KIcons.Trash, "Remove extra class", null, { mark(null, close) }, Tone.BAD)
        else if (item.st != null || item.swapped) MenuItem(KIcons.Reset, "Clear mark", "Back to unmarked", { mark(null, close) }, Tone.NEUTRAL)
    }
}

@Composable
private fun SwapSheet(vm: KecViewModel, sh: Sheet.Swap, dismiss: () -> Unit) {
    KSheet("Which subject was it?", dismiss) { close ->
        Text("Scheduled: " + (vm.db.subject(sh.item.origSid)?.name ?: "—"), style = MaterialTheme.typography.bodySmall, color = KecTheme.c.ink3)
        SubjectPicker(vm.db.subjects, sh.item.sid) { id ->
            vm.commit(Core.swapSlot(vm.db, sh.date, sh.item, id))
            vm.toastUndo("Subject changed")
            close()
        }
    }
}

@Composable
private fun ExtraSheet(vm: KecViewModel, date: LocalDate, dismiss: () -> Unit) {
    val db = vm.db
    var sid by remember { mutableStateOf(db.subjects.firstOrNull()?.id) }
    var st by remember { mutableStateOf(Status.P) }
    var w by remember { mutableStateOf(1) }
    var timed by remember { mutableStateOf(false) }
    var start by remember { mutableStateOf(16 * 60) }
    var end by remember { mutableStateOf(17 * 60) }
    KSheet("Extra class \u2014 " + dateShort(date), dismiss, footer = { close ->
        KButton("Cancel", close, Modifier.weight(1f), BtnKind.GHOST)
        KButton("Add", {
            val id = sid
            if (id != null && (!timed || end > start)) {
                vm.guardFirstMark {
                    vm.commit(Core.addExtra(vm.db, date, id, st, w, if (timed) start else null, if (timed) end else null))
                    vm.toastUndo("Extra class added")
                }
                close()
            } else vm.toast("End time must be after the start time")
        }, Modifier.weight(1f), BtnKind.PRIMARY, enabled = sid != null)
    }) {
        Text("A class outside your timetable (makeup or extra). It counts towards attendance.", style = MaterialTheme.typography.bodySmall, color = KecTheme.c.ink3)
        SubjectPicker(db.subjects, sid) { sid = it }
        SegmentedControl(listOf("Present", "Absent"), if (st == Status.P) 0 else 1, { st = if (it == 0) Status.P else Status.A })
        RowField("Classes it counts as", "Lab or double period = 2") { Stepper(w, 1, 6, { w = it }) }
        SwitchRow("Add a time", "Keeps the day in the right order", timed) { timed = it }
        if (timed) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimeField("Starts", start, db.settings.h24, { start = it; if (end <= it) end = minOf(it + 60, 1439) }, Modifier.weight(1f))
            TimeField("Ends", end, db.settings.h24, { end = it }, Modifier.weight(1f))
        }
    }
}

// ====================================================================== holiday

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HolidaySheet(vm: KecViewModel, date: LocalDate, dismiss: () -> Unit) {
    val existing = vm.db.records[date]?.holiday.orEmpty()
    var name by remember { mutableStateOf(existing.ifEmpty { "Holiday" }) }
    var from by remember { mutableStateOf(date) }
    var to by remember { mutableStateOf(date) }
    var onlyWorking by remember { mutableStateOf(true) }
    KSheet("Holiday", dismiss, footer = { close ->
        if (existing.isNotEmpty()) KButton("Remove", {
            vm.edit { Core.setHoliday(it, date, "") }; vm.toastUndo("Holiday removed"); close()
        }, Modifier.weight(1f), BtnKind.DANGER_OUTLINE)
        KButton("Save", {
            if (to.isBefore(from)) vm.toast("The end date can't be before the start date") else {
                val (next, n) = Core.holidayRange(vm.db, from, to, name, onlyWorking)
                vm.commit(next)
                vm.toastUndo(if (n == 0) "No college days in that range" else plural(n, "day") + " marked as holiday")
                close()
            }
        }, Modifier.weight(1f), BtnKind.PRIMARY)
    }) {
        Text("Classes on a holiday aren't counted and the timetable is hidden. Sundays are always holidays.", style = MaterialTheme.typography.bodySmall, color = KecTheme.c.ink3)
        KTextField(name, { name = it.take(60) }, "Name")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Diwali", "Chhath", "Holi", "Eid", "Dussehra", "Exam", "Strike").forEach { p -> PickPill(p, name == p, { name = p }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateField("From", from, { v -> if (v != null) { from = v; if (to.isBefore(v)) to = v } }, Modifier.weight(1f))
            DateField("To", to, { v -> if (v != null) to = v }, Modifier.weight(1f), min = from)
        }
        SwitchRow("College days only", "Days that are already off are skipped", onlyWorking) { onlyWorking = it }
    }
}

// ====================================================================== subject detail / edit

@Composable
private fun SubjectDetailSheet(vm: KecViewModel, id: String, today: LocalDate, dismiss: () -> Unit) {
    val db = vm.db
    val s = db.subject(id)
    if (s == null) { dismiss(); return }
    val c = KecTheme.c
    val st = Core.summary(db).per.getValue(id)
    val hist = Core.history(db, id)
    val marks = db.records.entries.sortedByDescending { it.key }.flatMap { (d, rec) ->
        if (rec.holiday.isNotEmpty()) emptyList()
        else rec.slots.values.filter { it.sid == id && it.st != null }.map { d to it.st!! } + rec.extras.filter { it.sid == id }.map { d to it.st }
    }.take(8)
    KSheet(s.name, dismiss, footer = { close ->
        KButton("Edit", { vm.sheet = Sheet.SubjectEdit(id) }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.Edit)
        KButton("Calculator", { vm.calcSid = id; vm.calcTarget = null; vm.tab = Tab.CALC; close() }, Modifier.weight(1f), BtnKind.PRIMARY, KIcons.Calc)
    }) {
        KChip(if (s.kind == SubjectKind.LAB) "Lab \u00b7 ${Core.entryWeight(s, 1)} attendance per session" else "Lecture", Tone.ACC, if (s.kind == SubjectKind.LAB) KIcons.Flask else KIcons.Book)
        val sub = listOf(s.code, s.teacher).filter { it.isNotEmpty() }.joinToString(" · ")
        if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodyMedium, color = c.ink2)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Ring(st.pct, st.target, 110.dp, 11.dp, caption = "${st.att}/${st.tot}")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KChip(adviceText(st.advice), adviceTone(st.advice))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KChip("${st.p} P", Tone.OK); KChip("${st.a} A", Tone.BAD)
                    if (st.c > 0) KChip("${st.c} C"); if (st.d > 0) KChip("${st.d} D", Tone.DUTY)
                }
                Text("Target ${st.target}%" + if (s.target == null) " (default)" else " (this subject)", style = MaterialTheme.typography.bodySmall, color = c.ink3)
            }
        }
        if (s.baseTot > 0) Text("Carried over: ${s.baseAtt}/${s.baseTot} classes from before using the app", style = MaterialTheme.typography.bodySmall, color = c.ink3)
        if (hist.size >= 2) {
            SectionTitle("Trend")
            Sparkline(hist.map { it.pct }, st.target)
        }
        val proj = Core.projection(db, id, today)
        if (proj != null && proj.rem > 0) {
            SectionTitle("Until semester end")
            Text(
                "${proj.rem} classes left \u00b7 " + if (proj.reachable) "skip at most ${proj.canMiss}, attend ${proj.mustAttend}." else "target is out of reach.",
                style = MaterialTheme.typography.bodyMedium, color = c.ink2,
            )
        }
        if (marks.isNotEmpty()) {
            SectionTitle("Recent marks")
            marks.forEach { (d, m) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(dateLong(d), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.ink2)
                    KChip(statusName(m), statusTone(m))
                }
            }
        }
    }
}

@Composable
private fun SubjectEditSheet(vm: KecViewModel, id: String?, dismiss: () -> Unit) {
    val db = vm.db
    val old = id?.let { db.subject(it) }
    var name by remember { mutableStateOf(old?.name ?: "") }
    var code by remember { mutableStateOf(old?.code ?: "") }
    var teacher by remember { mutableStateOf(old?.teacher ?: "") }
    var color by remember { mutableStateOf(old?.color ?: Core.nextColor(db)) }
    var ownTarget by remember { mutableStateOf(old?.target != null) }
    var target by remember { mutableStateOf(old?.target ?: db.settings.target) }
    var baseTot by remember { mutableStateOf(old?.baseTot ?: 0) }
    var baseAtt by remember { mutableStateOf(old?.baseAtt ?: 0) }
    var kind by remember { mutableStateOf(old?.kind ?: SubjectKind.LECTURE) }
    var labW by remember { mutableStateOf(old?.labW ?: 1) }
    KSheet(if (old == null) "New subject" else "Edit subject", dismiss, footer = { close ->
        if (old != null) KButton("Delete", {
            vm.ask(ConfirmRequest("Delete ${old.name}?", "Its timetable slots and all its attendance marks will be removed too.", "Delete", true) {
                vm.commit(Core.deleteSubject(vm.db, old.id)); vm.toastUndo("Subject deleted"); close()
            })
        }, Modifier.weight(1f), BtnKind.DANGER_OUTLINE)
        KButton("Save", {
            if (name.isBlank()) vm.toast("Enter a subject name") else {
                val draft = Subject(old?.id ?: "", name, code, teacher, color, if (ownTarget) target else null, baseAtt.coerceAtMost(baseTot), baseTot, kind, labW)
                if (old == null) {
                    val (next, added) = Core.addSubject(vm.db, draft)
                    if (added == null) vm.toast("Couldn't add the subject (limit reached or name missing)") else { vm.commit(next); vm.toast("Subject added"); close() }
                } else { vm.commit(Core.updateSubject(vm.db, draft)); close() }
            }
        }, Modifier.weight(1f), BtnKind.PRIMARY)
    }) {
        KTextField(name, { name = it.take(50) }, "Subject name", placeholder = "e.g. Power Systems")
        Text("TYPE", style = MaterialTheme.typography.labelSmall, color = KecTheme.c.ink2)
        SegmentedControl(
            listOf("Lecture", "Lab"), if (kind == SubjectKind.LAB) 1 else 0, { kind = if (it == 1) SubjectKind.LAB else SubjectKind.LECTURE },
            icons = listOf(KIcons.Book, KIcons.Flask),
        )
        if (kind == SubjectKind.LAB) {
            Banner("Lab session", "One lab runs ${vm.db.settings.labLen / 60.0}".removeSuffix(".0") + " hours (change it in Timetable).", KIcons.Flask, Tone.ACC)
            RowField("Attendance per lab", "How many classes one lab session counts as") { Stepper(labW, 1, 6, { labW = it }) }
        } else Text("A lecture is ${vm.db.settings.periodLen} min. Two back-to-back lectures (${vm.db.settings.periodLen * 2} min) give 2 attendance.", style = MaterialTheme.typography.bodySmall, color = KecTheme.c.ink3)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KTextField(code, { code = it.take(14) }, "Code", Modifier.weight(1f), placeholder = "EE301")
            KTextField(teacher, { teacher = it.take(40) }, "Teacher", Modifier.weight(1f))
        }
        Text("COLOUR", style = MaterialTheme.typography.labelSmall, color = KecTheme.c.ink2)
        ColorSwatches(Core.SUBJECT_COLORS, color) { color = it }
        SwitchRow("Custom target", "Use a different target for this subject", ownTarget) { ownTarget = it }
        if (ownTarget) RowField("Target", null) { Stepper(target, 1, 100, { target = it }, unit = "%") }
        Text("ATTENDANCE BEFORE USING THE APP (optional)", style = MaterialTheme.typography.labelSmall, color = KecTheme.c.ink2)
        RowField("Classes held so far", "Total held this semester before today") { Stepper(baseTot, 0, 999, { baseTot = it; if (baseAtt > it) baseAtt = it }) }
        RowField("Of those, attended", null) { Stepper(baseAtt, 0, baseTot, { baseAtt = it }) }
    }
}

// ====================================================================== timetable entry

@Composable
private fun EntryEditSheet(vm: KecViewModel, day: Int, id: String?, dismiss: () -> Unit) {
    val db = vm.db
    val old = id?.let { i -> db.timetable[day].orEmpty().firstOrNull { it.id == i } }
    val first = db.subjects.firstOrNull()
    var sid by remember { mutableStateOf(old?.sid ?: first?.id) }
    val subj = sid?.let { db.subject(it) }
    val isLab = subj?.kind == SubjectKind.LAB
    var count by remember { mutableStateOf(if (old != null && old.w in 1..6) old.w else 1) }
    val sug = remember { Core.suggestSlot(db, day, Core.entryLength(db, first, 1)) }
    var start by remember { mutableStateOf(old?.start ?: sug.first) }
    var end by remember { mutableStateOf(old?.end ?: sug.second) }
    var touchedStart by remember { mutableStateOf(old != null) }
    var touchedEnd by remember { mutableStateOf(old != null) }
    var room by remember { mutableStateOf(old?.room ?: "") }
    val w = Core.entryWeight(subj, count)
    val h24 = db.settings.h24
    fun refit(sj: Subject?, n: Int) {
        val len = Core.entryLength(db, sj, n)
        if (!touchedStart) { val p = Core.suggestSlot(db, day, len); start = p.first; end = p.second }
        else if (!touchedEnd) end = minOf(start + len, 1439)
    }
    val v = Core.validateEntry(db, day, start, end, old?.id)
    KSheet((if (old == null) "Add class \u2014 " else "Edit class \u2014 ") + Core.DAY_NAMES[day], dismiss, footer = { close ->
        if (old != null) KButton("Delete", {
            vm.commit(Core.deleteEntry(vm.db, day, old.id)); vm.toastUndo("Slot removed"); close()
        }, Modifier.weight(1f), BtnKind.DANGER_OUTLINE)
        KButton("Save", {
            val s = sid
            if (s != null && v.ok) {
                vm.commit(if (old == null) Core.addEntry(vm.db, day, s, start, end, room, w) else Core.updateEntry(vm.db, day, old.id, s, start, end, room, w))
                close()
            }
        }, Modifier.weight(1f), BtnKind.PRIMARY, enabled = sid != null && v.ok)
    }) {
        Text("SUBJECT", style = MaterialTheme.typography.labelSmall, color = KecTheme.c.ink2)
        SubjectPicker(db.subjects, sid) { picked -> sid = picked; refit(db.subject(picked), count) }
        if (isLab) {
            Banner("Lab \u00b7 ${db.settings.labLen / 60} h", "One lab session = $w attendance. The end time is set for you.", KIcons.Flask, Tone.ACC)
        } else {
            RowField("Lectures back to back", "${Core.entryLength(db, subj, count)} min \u00b7 gives $w attendance") {
                Stepper(count, 1, 4, { n -> count = n; refit(subj, n) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimeField("Starts", start, h24, { t ->
                start = t; touchedStart = true
                if (!touchedEnd || end <= t) { touchedEnd = false; end = minOf(t + Core.entryLength(db, subj, count), 1439) }
            }, Modifier.weight(1f))
            TimeField("Ends", end, h24, { end = it; touchedEnd = true }, Modifier.weight(1f))
        }
        KTextField(room, { room = it.take(20) }, "Room (optional)")
        if (v.error != null) Banner(v.error, null, KIcons.Alert, Tone.BAD)
        else if (v.warnings.isNotEmpty()) Banner("Heads up", v.warnings.joinToString("\n"), KIcons.Alert, Tone.WARN)
    }
}

@Composable
private fun CopyDaySheet(vm: KecViewModel, from: Int, dismiss: () -> Unit) {
    val days = vm.db.settings.days.sortedBy { if (it == 0) 7 else it }.filter { it != from }
    var picked by remember { mutableStateOf(setOf<Int>()) }
    KSheet("Copy " + Core.DAY_NAMES[from] + "'s timetable", dismiss, footer = { close ->
        KButton("Cancel", close, Modifier.weight(1f), BtnKind.GHOST)
        KButton("Copy", {
            var db = vm.db
            picked.forEach { db = Core.copyDay(db, from, it) }
            vm.commit(db); vm.toastUndo("Copied to ${plural(picked.size, "day")}"); close()
        }, Modifier.weight(1f), BtnKind.PRIMARY, enabled = picked.isNotEmpty())
    }) {
        Text("The timetable of every day you pick will be replaced.", style = MaterialTheme.typography.bodySmall, color = KecTheme.c.warn)
        days.forEach { d ->
            val n = vm.db.timetable[d].orEmpty().size
            Row(Modifier.fillMaxWidth()) {
                PickPill(Core.DAY_NAMES[d] + if (n > 0) " \u00b7 $n slots" else " \u00b7 empty", d in picked, { picked = if (d in picked) picked - d else picked + d }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

// ====================================================================== import / paste / about

@Composable
private fun ImportPreviewSheet(vm: KecViewModel, r: ImportResult, dismiss: () -> Unit) {
    val c = KecTheme.c
    val inc = r.db
    val n = r.counts
    if (inc == null || n == null) { dismiss(); return }
    KSheet("Backup found", dismiss, footer = { close ->
        KButton("Merge", { vm.commit(Core.merge(vm.db, inc)); vm.toastUndo("Backup merged"); close() }, Modifier.weight(1f), BtnKind.OUTLINE)
        KButton("Replace", { vm.replaceAll(inc); vm.toastUndo("Backup restored"); close() }, Modifier.weight(1f), BtnKind.PRIMARY)
    }) {
        if (r.newer) Banner("Backup from a newer version", "Some details may be ignored; the rest will import.", KIcons.Alert, Tone.WARN)
        KCard(Modifier.fillMaxWidth(), inset = true) {
            listOf("Subjects" to n.subjects, "Timetable slots" to n.entries, "Days recorded" to n.days, "Marks" to n.marks).forEach { (k, v) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text(k, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.ink2)
                    Text("$v", style = MaterialTheme.typography.titleSmall, color = c.ink)
                }
            }
        }
        Text("Replace: everything you have now is swapped for this backup (undo is available).\nMerge: both are combined; where they overlap the backup wins and your settings stay as they are.", style = MaterialTheme.typography.bodySmall, color = c.ink3)
    }
}

@Composable
private fun PasteSheet(vm: KecViewModel, dismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    KSheet("Paste a backup", dismiss, footer = { close ->
        KButton("Cancel", close, Modifier.weight(1f), BtnKind.GHOST)
        KButton("Check", {
            val r = Backup.parseImport(text)
            if (r.ok) vm.sheet = Sheet.ImportPreview(r) else vm.toast(r.error ?: "That doesn't look like a KEC backup")
        }, Modifier.weight(1f), BtnKind.PRIMARY, enabled = text.isNotBlank())
    }) {
        Text("Paste the backup text you copied earlier.", style = MaterialTheme.typography.bodySmall, color = KecTheme.c.ink3)
        KTextField(text, { text = it }, "Backup text", singleLine = false, minLines = 6)
    }
}

@Composable
private fun AboutSheet(vm: KecViewModel, dismiss: () -> Unit) {
    val c = KecTheme.c
    KSheet(null, dismiss) { close ->
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            KecLogo(84.dp)
            Spacer(Modifier.height(10.dp))
            Text("KEC", style = MaterialTheme.typography.headlineLarge, color = c.ink)
            Text("Version ${BuildConfig.VERSION_NAME} \u00b7 Attendance & grades tracker", style = MaterialTheme.typography.bodySmall, color = c.ink3)
        }
        Text(
            "KEC is a personal attendance and grades tracker for engineering, polytechnic, ITI and IIT students. Mark each day's classes from your timetable and instantly see how many you can safely skip, or how many you need to attend to recover \u2014 keep a separate record of your biometric attendance and work out your SGPA and CGPA.",
            style = MaterialTheme.typography.bodyMedium, color = c.ink2, textAlign = TextAlign.Center,
        )
        KCard(Modifier.fillMaxWidth(), inset = true) {
            listOf(
                "No login. Your data stays on the phone; the internet is used only when you check for an update",
                "Ready-made timetables by branch \u2014 load one and edit it freely",
                "Class attendance and college biometric attendance, tracked separately",
                "SGPA and CGPA calculator with a target planner",
                "Lectures (50 min, double = 2 attendance) and 3-hour labs",
                "Safe-skip and recovery calculator with semester projection",
                "Monthly reports and a monthly backup reminder",
                "Duty leave, substitute classes, extra classes and holidays",
                "Sundays are always weekly holidays",
                "Full backup, compatible with the KEC website",
            ).forEach { Text("\u2022  $it", style = MaterialTheme.typography.bodySmall, color = c.ink2, modifier = Modifier.padding(vertical = 2.dp)) }
        }
        UpdateItem(vm)
        Text("Made by \u03A3T\u03A3\u042F\u041FITY", style = MaterialTheme.typography.titleSmall, color = c.acc, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        KButton("Done", close, Modifier.fillMaxWidth(), BtnKind.TONAL)
    }
}

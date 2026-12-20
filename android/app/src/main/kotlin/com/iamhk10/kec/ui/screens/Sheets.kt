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
    val dismiss = { vm.sheet = null }
    when (val sh = vm.sheet) {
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
        Sheet.About -> AboutSheet(dismiss)
        Sheet.Paste -> PasteSheet(vm, dismiss)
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
        MenuItem(KIcons.Check, "Present", "Class attend ki", { mark(Status.P, close) }, Tone.OK, item.st == Status.P)
        MenuItem(KIcons.X, "Absent", "Class miss hui", { mark(Status.A, close) }, Tone.BAD, item.st == Status.A)
        MenuItem(KIcons.Ban, "Cancelled", "Class hui hi nahi — count nahi hogi", { mark(Status.C, close) }, Tone.NEUTRAL, item.st == Status.C)
        MenuItem(KIcons.Duty, "Duty / medical leave", if (vm.db.settings.dutyCounts) "Present jaisa count hoga" else "Count nahi hoga", { mark(Status.D, close) }, Tone.DUTY, item.st == Status.D)
        MenuItem(KIcons.Swap, "Dusra subject (substitute)", "Is slot mein koi aur subject hua", { vm.sheet = Sheet.Swap(sh.date, item) })
        if (item.kind == ItemKind.EXTRA) MenuItem(KIcons.Trash, "Extra class hatao", null, { mark(null, close) }, Tone.BAD)
        else if (item.st != null || item.swapped) MenuItem(KIcons.Reset, "Mark hatao", "Wapas unmarked", { mark(null, close) }, Tone.NEUTRAL)
    }
}

@Composable
private fun SwapSheet(vm: KecViewModel, sh: Sheet.Swap, dismiss: () -> Unit) {
    KSheet("Kaun sa subject hua?", dismiss) { close ->
        Text("Original: " + (vm.db.subject(sh.item.origSid)?.name ?: "—"), style = MaterialTheme.typography.bodySmall, color = KecTheme.c.ink3)
        SubjectPicker(vm.db.subjects, sh.item.sid) { id ->
            vm.commit(Core.swapSlot(vm.db, sh.date, sh.item, id))
            vm.toastUndo("Subject badal gaya")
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
    KSheet("Extra class — " + dateShort(date), dismiss, footer = { close ->
        KButton("Cancel", close, Modifier.weight(1f), BtnKind.GHOST)
        KButton("Add", {
            val id = sid
            if (id != null && (!timed || end > start)) {
                vm.commit(Core.addExtra(vm.db, date, id, st, w, if (timed) start else null, if (timed) end else null))
                vm.toastUndo("Extra class add ho gayi")
                close()
            } else vm.toast("End time start se baad ka hona chahiye")
        }, Modifier.weight(1f), BtnKind.PRIMARY, enabled = sid != null)
    }) {
        Text("Timetable ke bahar ki class (makeup / extra). Attendance mein count hogi.", style = MaterialTheme.typography.bodySmall, color = KecTheme.c.ink3)
        SubjectPicker(db.subjects, sid) { sid = it }
        SegmentedControl(listOf("Present", "Absent"), if (st == Status.P) 0 else 1, { st = if (it == 0) Status.P else Status.A })
        RowField("Kitni classes count", "Lab / double period = 2") { Stepper(w, 1, 6, { w = it }) }
        SwitchRow("Time bhi daalo", "Order sahi dikhane ke liye", timed) { timed = it }
        if (timed) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimeField("Shuru", start, db.settings.h24, { start = it; if (end <= it) end = minOf(it + 60, 1439) }, Modifier.weight(1f))
            TimeField("Khatam", end, db.settings.h24, { end = it }, Modifier.weight(1f))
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
        if (existing.isNotEmpty()) KButton("Hatao", {
            vm.edit { Core.setHoliday(it, date, "") }; vm.toastUndo("Holiday hata di"); close()
        }, Modifier.weight(1f), BtnKind.DANGER_OUTLINE)
        KButton("Save", {
            if (to.isBefore(from)) vm.toast("End date start se pehle nahi ho sakti") else {
                val (next, n) = Core.holidayRange(vm.db, from, to, name, onlyWorking)
                vm.commit(next)
                vm.toastUndo(if (n == 0) "Koi college ka din nahi mila" else plural(n, "din", "din") + " holiday")
                close()
            }
        }, Modifier.weight(1f), BtnKind.PRIMARY)
    }) {
        Text("Holiday ke din class count nahi hoti aur timetable chhup jata hai.", style = MaterialTheme.typography.bodySmall, color = KecTheme.c.ink3)
        KTextField(name, { name = it.take(60) }, "Naam")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Diwali", "Chhath", "Holi", "Eid", "Dussehra", "Exam", "Strike").forEach { p -> PickPill(p, name == p, { name = p }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateField("Se", from, { v -> if (v != null) { from = v; if (to.isBefore(v)) to = v } }, Modifier.weight(1f))
            DateField("Tak", to, { v -> if (v != null) to = v }, Modifier.weight(1f), min = from)
        }
        SwitchRow("Sirf college ke din", "Off din (jaise Sunday) skip honge", onlyWorking) { onlyWorking = it }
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
                Text("Target ${st.target}%" + if (s.target == null) " (global)" else " (is subject ka)", style = MaterialTheme.typography.bodySmall, color = c.ink3)
            }
        }
        if (s.baseTot > 0) Text("Pehle se: ${s.baseAtt}/${s.baseTot} classes (app se pehle ki)", style = MaterialTheme.typography.bodySmall, color = c.ink3)
        if (hist.size >= 2) {
            SectionTitle("Trend")
            Sparkline(hist.map { it.pct }, st.target)
        }
        val proj = Core.projection(db, id, today)
        if (proj != null && proj.rem > 0) {
            SectionTitle("Semester end tak")
            Text(
                "${proj.rem} classes baaki · " + if (proj.reachable) "max ${proj.canMiss} chhod sakte ho, ${proj.mustAttend} attend karni hongi." else "target ab possible nahi.",
                style = MaterialTheme.typography.bodyMedium, color = c.ink2,
            )
        }
        if (marks.isNotEmpty()) {
            SectionTitle("Haal ki marks")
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
    KSheet(if (old == null) "Naya subject" else "Subject edit", dismiss, footer = { close ->
        if (old != null) KButton("Delete", {
            vm.ask(ConfirmRequest("${old.name} delete karein?", "Iske timetable slots aur saari attendance marks bhi hat jayengi.", "Delete", true) {
                vm.commit(Core.deleteSubject(vm.db, old.id)); vm.toastUndo("Subject delete ho gaya"); close()
            })
        }, Modifier.weight(1f), BtnKind.DANGER_OUTLINE)
        KButton("Save", {
            if (name.isBlank()) vm.toast("Subject ka naam likho") else {
                val draft = Subject(old?.id ?: "", name, code, teacher, color, if (ownTarget) target else null, baseAtt.coerceAtMost(baseTot), baseTot)
                if (old == null) {
                    val (next, added) = Core.addSubject(vm.db, draft)
                    if (added == null) vm.toast("Subject add nahi ho paya (limit ya naam)") else { vm.commit(next); vm.toast("Subject add ho gaya"); close() }
                } else { vm.commit(Core.updateSubject(vm.db, draft)); close() }
            }
        }, Modifier.weight(1f), BtnKind.PRIMARY)
    }) {
        KTextField(name, { name = it.take(50) }, "Subject ka naam", placeholder = "jaise Power Systems")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KTextField(code, { code = it.take(14) }, "Code", Modifier.weight(1f), placeholder = "EE301")
            KTextField(teacher, { teacher = it.take(40) }, "Teacher", Modifier.weight(1f))
        }
        Text("RANG", style = MaterialTheme.typography.labelSmall, color = KecTheme.c.ink2)
        ColorSwatches(Core.SUBJECT_COLORS, color) { color = it }
        SwitchRow("Alag target", "Is subject ke liye global target se alag", ownTarget) { ownTarget = it }
        if (ownTarget) RowField("Target", null) { Stepper(target, 1, 100, { target = it }, unit = "%") }
        Text("APP SE PEHLE KI ATTENDANCE (optional)", style = MaterialTheme.typography.labelSmall, color = KecTheme.c.ink2)
        RowField("Ab tak total classes", "Semester mein jitni ho chuki") { Stepper(baseTot, 0, 999, { baseTot = it; if (baseAtt > it) baseAtt = it }) }
        RowField("Unme se attend ki", null) { Stepper(baseAtt, 0, baseTot, { baseAtt = it }) }
    }
}

// ====================================================================== timetable entry

@Composable
private fun EntryEditSheet(vm: KecViewModel, day: Int, id: String?, dismiss: () -> Unit) {
    val db = vm.db
    val old = id?.let { i -> db.timetable[day].orEmpty().firstOrNull { it.id == i } }
    val sug = remember { Core.suggestSlot(db, day) }
    var sid by remember { mutableStateOf(old?.sid ?: db.subjects.firstOrNull()?.id) }
    var start by remember { mutableStateOf(old?.start ?: sug.first) }
    var end by remember { mutableStateOf(old?.end ?: sug.second) }
    var room by remember { mutableStateOf(old?.room ?: "") }
    var w by remember { mutableStateOf(old?.w ?: 1) }
    val v = Core.validateEntry(db, day, start, end, old?.id)
    KSheet((if (old == null) "Class add — " else "Class edit — ") + Core.DAY_NAMES[day], dismiss, footer = { close ->
        if (old != null) KButton("Delete", {
            vm.commit(Core.deleteEntry(vm.db, day, old.id)); vm.toastUndo("Slot hata diya"); close()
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
        SubjectPicker(db.subjects, sid) { sid = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimeField("Shuru", start, db.settings.h24, { start = it; if (end <= it) end = minOf(it + db.settings.periodLen, 1439) }, Modifier.weight(1f))
            TimeField("Khatam", end, db.settings.h24, { end = it }, Modifier.weight(1f))
        }
        KTextField(room, { room = it.take(20) }, "Room (optional)")
        RowField("Kitni class count hogi", "Lab / double period = 2") { Stepper(w, 1, 6, { w = it }) }
        if (v.error != null) Banner(v.error, null, KIcons.Alert, Tone.BAD)
        else if (v.warnings.isNotEmpty()) Banner("Dhyan do", v.warnings.joinToString("\n"), KIcons.Alert, Tone.WARN)
    }
}

@Composable
private fun CopyDaySheet(vm: KecViewModel, from: Int, dismiss: () -> Unit) {
    val days = vm.db.settings.days.sortedBy { if (it == 0) 7 else it }.filter { it != from }
    var picked by remember { mutableStateOf(setOf<Int>()) }
    KSheet(Core.DAY_NAMES[from] + " ka timetable copy", dismiss, footer = { close ->
        KButton("Cancel", close, Modifier.weight(1f), BtnKind.GHOST)
        KButton("Copy karo", {
            var db = vm.db
            picked.forEach { db = Core.copyDay(db, from, it) }
            vm.commit(db); vm.toastUndo("${plural(picked.size, "din", "din")} mein copy ho gaya"); close()
        }, Modifier.weight(1f), BtnKind.PRIMARY, enabled = picked.isNotEmpty())
    }) {
        Text("Chune hue dino ka purana timetable replace ho jayega.", style = MaterialTheme.typography.bodySmall, color = KecTheme.c.warn)
        days.forEach { d ->
            val n = vm.db.timetable[d].orEmpty().size
            Row(Modifier.fillMaxWidth()) {
                PickPill(Core.DAY_NAMES[d] + if (n > 0) " · $n slots" else " · khaali", d in picked, { picked = if (d in picked) picked - d else picked + d }, modifier = Modifier.fillMaxWidth())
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
    KSheet("Backup mila", dismiss, footer = { close ->
        KButton("Merge", { vm.commit(Core.merge(vm.db, inc)); vm.toastUndo("Backup merge ho gaya"); close() }, Modifier.weight(1f), BtnKind.OUTLINE)
        KButton("Replace", { vm.replaceAll(inc); vm.toastUndo("Backup restore ho gaya"); close() }, Modifier.weight(1f), BtnKind.PRIMARY)
    }) {
        if (r.newer) Banner("Naye version ka backup", "Kuch cheezein samajh nahi aa sakti; baaki import ho jayega.", KIcons.Alert, Tone.WARN)
        KCard(Modifier.fillMaxWidth(), inset = true) {
            listOf("Subjects" to n.subjects, "Timetable slots" to n.entries, "Din ka record" to n.days, "Marks" to n.marks).forEach { (k, v) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text(k, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.ink2)
                    Text("$v", style = MaterialTheme.typography.titleSmall, color = c.ink)
                }
            }
        }
        Text("Replace: abhi ka sab data is backup se badal jayega (undo mil jayega).\nMerge: dono mil jayenge, same cheez pe backup wali jeetegi; settings waise hi rahengi.", style = MaterialTheme.typography.bodySmall, color = c.ink3)
    }
}

@Composable
private fun PasteSheet(vm: KecViewModel, dismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    KSheet("Backup paste karo", dismiss, footer = { close ->
        KButton("Cancel", close, Modifier.weight(1f), BtnKind.GHOST)
        KButton("Check karo", {
            val r = Backup.parseImport(text)
            if (r.ok) vm.sheet = Sheet.ImportPreview(r) else vm.toast(r.error ?: "Ye KEC backup nahi lagta")
        }, Modifier.weight(1f), BtnKind.PRIMARY, enabled = text.isNotBlank())
    }) {
        Text("Pehle copy kiya hua backup text yahan paste karo.", style = MaterialTheme.typography.bodySmall, color = KecTheme.c.ink3)
        KTextField(text, { text = it }, "Backup text", singleLine = false, minLines = 6)
    }
}

@Composable
private fun AboutSheet(dismiss: () -> Unit) {
    val c = KecTheme.c
    KSheet(null, dismiss) { close ->
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(76.dp).clip(CircleShape).background(c.acc), contentAlignment = Alignment.Center) {
                Text("K", style = MaterialTheme.typography.displayMedium, color = c.onAcc)
            }
            Spacer(Modifier.height(10.dp))
            Text("KEC", style = MaterialTheme.typography.headlineLarge, color = c.ink)
            Text("Version 2.0 · Katihar Engineering College", style = MaterialTheme.typography.bodySmall, color = c.ink3)
        }
        Text(
            "KEC ek personal attendance tracker hai, Katihar Engineering College, Katihar ke students ke liye. Timetable ke hisaab se roz ki classes mark karo aur turant dekho ki kitni bunk safe hai ya attendance recover karne ke liye kitni classes chahiye.",
            style = MaterialTheme.typography.bodyMedium, color = c.ink2, textAlign = TextAlign.Center,
        )
        KCard(Modifier.fillMaxWidth(), inset = true) {
            listOf(
                "Login nahi, internet permission nahi — data sirf tumhare phone mein",
                "Swipe karke Present / Absent mark karo",
                "Safe bunk aur recovery calculator, semester projection",
                "Duty leave, substitute class, extra class, holidays",
                "Reminders aur home-screen widget",
                "Poora backup — website ke saath compatible",
            ).forEach { Text("•  $it", style = MaterialTheme.typography.bodySmall, color = c.ink2, modifier = Modifier.padding(vertical = 2.dp)) }
        }
        Text("Banaya: Himanshu Kumar Sah (EEE, KEC) · github.com/iamhk10/KEC", style = MaterialTheme.typography.bodySmall, color = c.ink3, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        KButton("Theek hai", close, Modifier.fillMaxWidth(), BtnKind.TONAL)
    }
}

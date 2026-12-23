package com.iamhk10.kec.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.iamhk10.kec.ConfirmRequest
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.Sheet
import com.iamhk10.kec.core.Backup
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.core.FeeKind
import com.iamhk10.kec.core.FeePayment
import com.iamhk10.kec.core.Mess
import com.iamhk10.kec.core.MessMenuDay
import com.iamhk10.kec.core.MessStatus
import com.iamhk10.kec.ui.components.*
import com.iamhk10.kec.ui.dateLong
import com.iamhk10.kec.ui.plural
import com.iamhk10.kec.ui.theme.KecTheme
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// ====================================================================== fee payment

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeeSheet(vm: KecViewModel, sh: Sheet.Fee, today: LocalDate, dismiss: () -> Unit) {
    val c = KecTheme.c
    val existing = remember(sh.id) { sh.id?.let { id -> vm.db.fees.firstOrNull { it.id == id } } }
    val base = remember(sh.id) { existing ?: FeePayment(id = Core.uid(), kind = sh.kind, days = vm.db.settings.messPayDays) }
    var kind by remember(sh.id) { mutableStateOf(base.kind) }
    var amount by remember(sh.id) { mutableStateOf(base.amount?.let { if (it == Math.floor(it)) it.toLong().toString() else it.toString() } ?: "") }
    var utr by remember(sh.id) { mutableStateOf(base.utr) }
    var paidOn by remember(sh.id) { mutableStateOf(base.paidOn) }
    var from by remember(sh.id) { mutableStateOf(base.from) }
    var days by remember(sh.id) { mutableStateOf(base.days) }
    var note by remember(sh.id) { mutableStateOf(base.note) }

    val candidate = FeePayment(base.id, kind, amount.toDoubleOrNull(), utr, paidOn, from, days, note)
    val preview = if (kind == FeeKind.MESS) Mess.summary(Mess.saveFee(vm.db, candidate), today) else null

    KSheet(if (existing == null) "Add payment" else "Edit payment", dismiss, footer = { close ->
        if (existing != null) {
            KButton("Delete", {
                vm.ask(ConfirmRequest("Delete this payment?", "The ${existing.kind.label.lowercase()} record is removed. Undo is available right after.", "Delete", true) {
                    vm.commit(Mess.deleteFee(vm.db, existing.id)); vm.toastUndo("Payment deleted"); close()
                })
            }, Modifier.weight(1f), BtnKind.DANGER_OUTLINE)
        }
        KButton("Save", {
            vm.commit(Mess.saveFee(vm.db, candidate)); vm.toastUndo("Payment saved"); close()
        }, Modifier.weight(1f), BtnKind.PRIMARY, KIcons.Check)
    }) {
        SegmentedControl(
            listOf("Mess", "Maintenance", "Other"), FeeKind.entries.indexOf(kind),
            { i -> kind = FeeKind.entries[i] },
            icons = listOf(KIcons.Mess, KIcons.Hostel, KIcons.Receipt),
        )
        KTextField(amount, { v -> amount = v.filter { ch -> ch.isDigit() || ch == '.' }.take(10) }, "Amount in \u20B9 (optional)", keyboardType = KeyboardType.Decimal)
        KTextField(utr, { v -> utr = Backup.cleanUtr(v) }, "UTR / transaction no. (optional)", placeholder = "e.g. 426112345678")
        if (utr.isNotEmpty() && utr.length < 8) {
            Text("A UTR is usually 12 or more characters. You can still save it as it is.", style = MaterialTheme.typography.bodySmall, color = c.ink3)
        }
        DateField("Payment date (optional)", paidOn, { d -> paidOn = d }, allowClear = true)

        if (kind == FeeKind.MESS) {
            DateField("Mess period starts on", from ?: paidOn ?: today, { d -> from = d })
            Text("DAYS COVERED BY THIS PAYMENT", style = MaterialTheme.typography.labelSmall, color = c.ink2)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 60, 90, 120, 180).forEach { n -> PickPill("$n", days == n, { days = n }) }
            }
            RowField("Exact days", null) { Stepper(days, 1, 400, { v -> days = v }, unit = "days") }
            if (preview != null) {
                val covered = preview.coveredUntil
                val due = preview.dueOn
                val n = preview.daysToDue
                KCard(Modifier.fillMaxWidth(), inset = true) {
                    Text("WHAT THIS MEANS", style = MaterialTheme.typography.labelSmall, color = c.ink2)
                    Text(
                        if (covered != null && due != null && n != null)
                            "Paid till ${dateLong(covered)}. Next payment from ${dateLong(due)}" + if (n > 0) " (in ${plural(n, "day")})." else "."
                        else "Your paid days last beyond 4 years.",
                        style = MaterialTheme.typography.bodyMedium, color = c.ink,
                    )
                    Text("Holidays and leave you note will move this date.", style = MaterialTheme.typography.bodySmall, color = c.ink3)
                }
            }
        }
        KTextField(note, { v -> note = v.take(80) }, "Note (optional)", placeholder = if (kind == FeeKind.MAINTENANCE) "e.g. Semester 5 hostel maintenance" else "")
    }
}

// ====================================================================== one day

@Composable
fun MessDaySheet(vm: KecViewModel, date: LocalDate, today: LocalDate, dismiss: () -> Unit) {
    val c = KecTheme.c
    val db = vm.db
    val cur = db.messDays[date]
    val s = db.settings
    KSheet(dateLong(date), dismiss) { close ->
        Text(
            when {
                cur != null -> "Marked: ${cur.label}"
                date.isAfter(today) -> "Not marked. Mark it now if you already know you will be away."
                s.messAssumeAte -> "Not marked \u2014 counted as ate in mess."
                else -> "Not marked."
            },
            style = MaterialTheme.typography.bodyMedium, color = c.ink2,
        )
        MessStatus.entries.forEach { st ->
            MenuItem(
                messIcon(st), st.label,
                if (Mess.consumes(s, st)) "Uses one paid day" else "Does not use a paid day",
                { vm.commit(Mess.markRange(vm.db, date, date, st)); close() },
                tone = messTone(st), selected = cur == st, trailing = if (cur == st) KIcons.Check else null,
            )
        }
        if (cur != null) KButton("Clear mark", { vm.commit(Mess.markRange(vm.db, date, date, null)); close() }, Modifier.fillMaxWidth(), BtnKind.OUTLINE, KIcons.Reset)
    }
}

// ====================================================================== range

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MessRangeSheet(vm: KecViewModel, today: LocalDate, dismiss: () -> Unit) {
    val c = KecTheme.c
    var st by remember { mutableStateOf<MessStatus?>(MessStatus.HOLIDAY) }
    var from by remember { mutableStateOf(today) }
    var to by remember { mutableStateOf(today) }
    val a = if (from.isAfter(to)) to else from
    val b = if (from.isAfter(to)) from else to
    val n = (ChronoUnit.DAYS.between(a, b) + 1).toInt()
    val tooLong = n > 400
    KSheet("Mark many days", dismiss, footer = { close ->
        KButton("Cancel", close, Modifier.weight(1f), BtnKind.OUTLINE)
        KButton("Apply", {
            vm.commit(Mess.markRange(vm.db, a, b, st)); vm.toastUndo(if (st == null) "Marks cleared" else "${plural(n, "day")} marked"); close()
        }, Modifier.weight(1.4f), BtnKind.PRIMARY, KIcons.Check, enabled = !tooLong)
    }) {
        Text("Winter break, a hospital stay, a trip home \u2014 pick the dates once instead of day by day.", style = MaterialTheme.typography.bodyMedium, color = c.ink2)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MessStatus.entries.forEach { m -> PickPill(m.label, st == m, { st = m }) }
            PickPill("Clear marks", st == null, { st = null })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateField("From", from, { d -> from = d ?: from }, Modifier.weight(1f))
            DateField("To", to, { d -> to = d ?: to }, Modifier.weight(1f))
        }
        Text(
            if (tooLong) "Pick at most 400 days at a time." else "${plural(n, "day")} will be ${st?.label?.lowercase()?.let { "marked: $it" } ?: "cleared"}.",
            style = MaterialTheme.typography.bodySmall, color = if (tooLong) c.bad else c.ink3,
        )
    }
}

// ====================================================================== menu editor

@Composable
fun MessMenuSheet(vm: KecViewModel, today: LocalDate, dismiss: () -> Unit) {
    val c = KecTheme.c
    var day by remember { mutableStateOf(Mess.dayIndex(today)) }
    KSheet("Mess menu", dismiss, footer = { close -> KButton("Done", close, Modifier.fillMaxWidth(), BtnKind.PRIMARY) }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            WEEK.forEachIndexed { i, name ->
                val on = i == day
                val filled = !Mess.menuFor(vm.db, i).isEmpty
                Box(
                    Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (on) c.acc else c.surface2)
                        .border(1.dp, if (on) c.acc else if (filled) c.ok.copy(alpha = 0.7f) else c.line, RoundedCornerShape(12.dp))
                        .bounceClick { day = i },
                    contentAlignment = Alignment.Center,
                ) { Text(name.take(2), style = MaterialTheme.typography.labelMedium, color = if (on) c.onAcc else c.ink2, maxLines = 1) }
            }
        }
        Text("${com.iamhk10.kec.core.Core.DAY_NAMES[day]} \u2014 write the dishes, separated by commas.", style = MaterialTheme.typography.bodySmall, color = c.ink3)

        val m0 = remember(day) { Mess.menuFor(vm.db, day) }
        var b by remember(day) { mutableStateOf(m0.breakfast) }
        var l by remember(day) { mutableStateOf(m0.lunch) }
        var s by remember(day) { mutableStateOf(m0.snacks) }
        var d by remember(day) { mutableStateOf(m0.dinner) }
        fun save(nb: String = b, nl: String = l, ns: String = s, nd: String = d) {
            vm.silent(Mess.withMenu(vm.db, day, MessMenuDay(nb.trim(), nl.trim(), ns.trim(), nd.trim())))
        }
        KTextField(b, { v -> b = v.take(120); save(nb = b) }, "Breakfast \u00b7 7:30 \u2013 9:00 AM", singleLine = false, minLines = 2)
        KTextField(l, { v -> l = v.take(120); save(nl = l) }, "Lunch \u00b7 12:30 \u2013 2:00 PM", singleLine = false, minLines = 2)
        KTextField(s, { v -> s = v.take(120); save(ns = s) }, "Snacks \u00b7 5:00 \u2013 6:00 PM", singleLine = false, minLines = 2)
        KTextField(d, { v -> d = v.take(120); save(nd = d) }, "Dinner \u00b7 7:30 \u2013 9:00 PM", singleLine = false, minLines = 2)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KButton("Copy to all days", {
                vm.ask(ConfirmRequest("Copy to all days?", "Every day of the week gets this menu. Menus you wrote for other days are replaced.", "Copy") {
                    val cur = MessMenuDay(b.trim(), l.trim(), s.trim(), d.trim())
                    vm.silent(vm.db.copy(menu = if (cur.isEmpty) emptyMap() else (0..6).associateWith { cur }))
                    vm.toast("Menu copied to all days")
                })
            }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.Copy, small = true)
            KButton("Clear day", {
                b = ""; l = ""; s = ""; d = ""
                vm.silent(Mess.withMenu(vm.db, day, MessMenuDay()))
            }, Modifier.weight(1f), BtnKind.DANGER_OUTLINE, KIcons.Trash, small = true)
        }
    }
}

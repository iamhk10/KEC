package com.iamhk10.kec.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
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
import com.iamhk10.kec.core.Dish
import androidx.compose.foundation.layout.PaddingValues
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

private val SUGGEST = listOf(
    "Paneer sabzi", "Chicken curry", "Fish curry", "Egg curry", "Roti", "Puri", "Paratha", "Jeera rice", "Dal fry", "Dal chawal",
    "Chole", "Chhote bhature", "Aloo sabzi", "Mix veg", "Samosa", "Poha", "Idli sambar", "Tea", "Milk", "Sweet", "Salad", "Curd", "Noodles", "Bread butter",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MessMenuSheet(vm: KecViewModel, today: LocalDate, dismiss: () -> Unit) {
    val c = KecTheme.c
    var day by remember { mutableStateOf(vm.menuDay.coerceIn(0, 6)) }
    val focus = remember { vm.menuMeal }
    KSheet("Mess timetable", dismiss, footer = { close -> KButton("Done", close, Modifier.fillMaxWidth(), BtnKind.PRIMARY, KIcons.Check) }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            WEEK.forEachIndexed { i, name ->
                val on = i == day
                val filled = !Mess.menuFor(vm.db, i).isEmpty
                Box(
                    Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (on) c.ink else c.surface2)
                        .border(1.dp, if (on) c.ink else if (filled) c.ok.copy(alpha = 0.7f) else c.line, RoundedCornerShape(14.dp))
                        .bounceClick { day = i },
                    contentAlignment = Alignment.Center,
                ) { Text(name, style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp), color = if (on) c.bg else c.ink2, maxLines = 1) }
            }
        }
        Text(
            "${Core.DAY_NAMES[day]}. Type a dish and add it \u2014 the picture and veg / non-veg mark appear by themselves (paneer, chicken, fish, puri, roti, dal chawal, bhature...).",
            style = MaterialTheme.typography.bodySmall, color = c.ink3,
        )
        MEALS.forEachIndexed { i, meal -> MealEditor(vm, day, i, meal, focus == i) }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KButton("Copy day to all days", {
                vm.ask(ConfirmRequest("Copy to all days?", "Every day of the week gets this day's menu. Menus you wrote for other days are replaced.", "Copy") {
                    val cur = Mess.menuFor(vm.db, day)
                    vm.silent(vm.db.copy(menu = if (cur.isEmpty) emptyMap() else (0..6).associateWith { cur }))
                    vm.toast("Menu copied to all days")
                })
            }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.Copy, small = true)
            KButton("Clear day", { vm.silent(Mess.withMenu(vm.db, day, MessMenuDay())) }, Modifier.weight(1f), BtnKind.DANGER_OUTLINE, KIcons.Trash, small = true)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealEditor(vm: KecViewModel, day: Int, i: Int, meal: Meal, highlight: Boolean) {
    val c = KecTheme.c
    val st = vm.db.settings
    val times = Mess.times(st)
    val (from, to) = times[i]
    val dishes = Dish.split(Mess.mealOf(Mess.menuFor(vm.db, day), i))
    var text by remember(day, i) { mutableStateOf("") }

    fun write(list: List<String>) {
        vm.silent(Mess.withMenu(vm.db, day, Mess.withMeal(Mess.menuFor(vm.db, day), i, Dish.join(list))))
    }
    fun add(name: String) {
        val n = name.trim().take(40)
        if (n.isEmpty() || dishes.any { it.equals(n, ignoreCase = true) }) return
        write(dishes + n)
    }
    fun setTimes(a: Int, b: Int) {
        val list = times.toMutableList()
        list[i] = a to b
        vm.setSettings { it.copy(messTimes = Mess.encodeTimes(list)) }
    }

    KCard(Modifier.fillMaxWidth(), inset = !highlight, accent = if (highlight) meal.color else null, padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(meal.color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(meal.icon, null, Modifier.size(19.dp), tint = meal.color)
            }
            Text(meal.name, style = MaterialTheme.typography.titleSmall, color = c.ink, modifier = Modifier.weight(1f))
            Text("${dishes.size} ${if (dishes.size == 1) "dish" else "dishes"}", style = MaterialTheme.typography.labelSmall, color = c.ink3)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimeField("From", from, st.h24, { v -> setTimes(v, if (v >= to) minOf(1440, v + 30) else to) }, Modifier.weight(1f))
            TimeField("To", to, st.h24, { v -> if (v > from) setTimes(from, v) }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        if (dishes.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                dishes.forEachIndexed { k, d -> DishChip(d, onRemove = { write(dishes.filterIndexed { idx, _ -> idx != k }) }) }
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KTextField(text, { v -> text = v.replace("\n", " ").take(40) }, "Add a dish", Modifier.weight(1f), placeholder = "e.g. Matar paneer")
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(meal.color).bounceClick { add(text); text = "" },
                contentAlignment = Alignment.Center,
            ) { Icon(KIcons.Plus, "Add dish", Modifier.size(22.dp), tint = Color.White) }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SUGGEST.filter { s -> dishes.none { it.equals(s, ignoreCase = true) } }.forEach { s -> DishChip(s, onClick = { add(s) }) }
        }
    }
}

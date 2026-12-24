package com.iamhk10.kec.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.Sheet
import com.iamhk10.kec.Tab
import com.iamhk10.kec.core.Dish
import com.iamhk10.kec.core.FeeKind
import com.iamhk10.kec.core.FeePayment
import com.iamhk10.kec.core.Mess
import com.iamhk10.kec.core.MessMenuDay
import com.iamhk10.kec.core.MessStatus
import com.iamhk10.kec.ui.MONTHS
import com.iamhk10.kec.ui.components.*
import com.iamhk10.kec.ui.dateLong
import com.iamhk10.kec.ui.dateMid
import com.iamhk10.kec.ui.dateShort
import com.iamhk10.kec.ui.plural
import com.iamhk10.kec.ui.timeRange
import com.iamhk10.kec.ui.theme.KecTheme
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.sin

// ====================================================================== shared helpers

@Composable
internal fun messColor(st: MessStatus): Color {
    val c = KecTheme.c
    return when (st) {
        MessStatus.ATE -> c.ok
        MessStatus.HOLIDAY -> c.duty
        MessStatus.MEDICAL -> c.bad
        MessStatus.PERSONAL -> c.warn
    }
}

internal fun messTone(st: MessStatus): Tone = when (st) {
    MessStatus.ATE -> Tone.OK
    MessStatus.HOLIDAY -> Tone.DUTY
    MessStatus.MEDICAL -> Tone.BAD
    MessStatus.PERSONAL -> Tone.WARN
}

internal fun messIcon(st: MessStatus): ImageVector = when (st) {
    MessStatus.ATE -> KIcons.Mess
    MessStatus.HOLIDAY -> KIcons.Sun
    MessStatus.MEDICAL -> KIcons.Medical
    MessStatus.PERSONAL -> KIcons.Person
}

internal fun messShort(st: MessStatus): String = when (st) {
    MessStatus.ATE -> "Ate"
    MessStatus.HOLIDAY -> "Holiday"
    MessStatus.MEDICAL -> "Medical"
    MessStatus.PERSONAL -> "Personal"
}

internal fun feeIcon(k: FeeKind): ImageVector = when (k) {
    FeeKind.MESS -> KIcons.Mess
    FeeKind.MAINTENANCE -> KIcons.Hostel
    FeeKind.OTHER -> KIcons.Receipt
}

internal class Meal(val name: String, val icon: ImageVector, val color: Color, val pick: (MessMenuDay) -> String)

internal val MEALS: List<Meal> = listOf(
    Meal("Breakfast", KIcons.Cup, Color(0xFFF59F00)) { it.breakfast },
    Meal("Lunch", KIcons.Lunch, Color(0xFFE8590C)) { it.lunch },
    Meal("Snacks", KIcons.Cookie, Color(0xFFAE3EC9)) { it.snacks },
    Meal("Dinner", KIcons.Moon, Color(0xFF4263EB)) { it.dinner },
)

internal val WEEK = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

internal fun nowMinutes(): Int = LocalTime.now().let { it.hour * 60 + it.minute }

internal fun openMenuEditor(vm: KecViewModel, day: Int, meal: Int) {
    vm.menuDay = day
    vm.menuMeal = meal
    vm.sheet = Sheet.MessMenu
}

private fun dueWhen(n: Int): String = when {
    n > 0 -> "in ${plural(n, "day")}"
    n == 0 -> "today"
    else -> "${plural(-n, "day")} ago"
}

// ====================================================================== screen

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MessScreen(vm: KecViewModel, today: LocalDate) {
    val db = vm.db
    val s = db.settings
    val c = KecTheme.c
    val sum = remember(db, today) { Mess.summary(db, today) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenHeader(vm, "Mess", "Hostel & fees") }

        item { Box(Modifier.staggerIn(0)) { MessHero(vm, sum, today) } }

        if (sum != null && (sum.state == Mess.State.SOON || sum.state == Mess.State.DUE)) {
            item {
                val due = sum.daysToDue ?: 0
                val covered = sum.coveredUntil
                Box(Modifier.padding(horizontal = 20.dp).staggerIn(1)) {
                    Banner(
                        title = when {
                            due > 0 -> "Next payment due ${dueWhen(due)}"
                            due == 0 -> "Mess payment is due today"
                            else -> "Mess payment overdue by ${plural(-due, "day")}"
                        },
                        text = "Your paid days ${if (due > 0) "end" else "ended"} on ${covered?.let { dateLong(it) } ?: "\u2014"}.",
                        icon = KIcons.Alert,
                        tone = if (sum.state == Mess.State.DUE) Tone.BAD else Tone.WARN,
                        onClick = { vm.sheet = Sheet.Fee(null, FeeKind.MESS) },
                        trailing = { Icon(KIcons.Plus, "Add payment", Modifier.size(20.dp).pulse(), tint = toneColor(if (sum.state == Mess.State.DUE) Tone.BAD else Tone.WARN)) },
                    )
                }
            }
        }

        item { Box(Modifier.padding(horizontal = 20.dp).staggerIn(1)) { TodayMarkCard(vm, sum, today) } }

        item { Box(Modifier.padding(horizontal = 20.dp).staggerIn(2)) { StatTiles(vm, sum) } }

        item { Box(Modifier.padding(horizontal = 20.dp).staggerIn(3)) { MessCalendar(vm, sum, today) } }

        item { Box(Modifier.padding(horizontal = 20.dp).staggerIn(4)) { MenuCard(vm, today) } }

        item { Box(Modifier.padding(horizontal = 20.dp).staggerIn(5)) { WeekGrid(vm, today) } }

        item { Box(Modifier.padding(horizontal = 20.dp).staggerIn(5)) { FeesSection(vm) } }

        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                SectionTitle("Mess rules")
                KCard(Modifier.fillMaxWidth()) {
                    Text("Decide what counts as a used day. Everything stays on this phone.", style = MaterialTheme.typography.bodySmall, color = c.ink3)
                    RowField("Days per payment", "Default for a new mess payment") {
                        Stepper(s.messPayDays, 10, 400, { v -> vm.setSettings { it.copy(messPayDays = v) } }, step = 10, unit = "days")
                    }
                    RowField("Remind me before", "Show a warning this many days before the next payment") {
                        Stepper(s.messRemind, 1, 30, { v -> vm.setSettings { it.copy(messRemind = v) } }, unit = "days")
                    }
                    SwitchRow("Unmarked days = ate in mess", "So you only note the exceptions", s.messAssumeAte) { v -> vm.setSettings { it.copy(messAssumeAte = v) } }
                    SwitchRow("Official holidays use a paid day", "Off = holidays extend your paid period", s.messCountHoliday) { v -> vm.setSettings { it.copy(messCountHoliday = v) } }
                    SwitchRow("Medical leave uses a paid day", "Off = medical leave extends your paid period", s.messCountMedical) { v -> vm.setSettings { it.copy(messCountMedical = v) } }
                    SwitchRow("Personal leave uses a paid day", "Off = personal leave extends your paid period", s.messCountPersonal) { v -> vm.setSettings { it.copy(messCountPersonal = v) } }
                    Text("These rules differ between hostels. Follow what your hostel office says.", style = MaterialTheme.typography.bodySmall, color = c.ink3, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

// ====================================================================== hero

@Composable
private fun SteamBowl(size: Dp, tint: Color, accent: Color) {
    val on = LocalAnim.current
    val t = rememberInfiniteTransition(label = "steam")
    val ph by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart), label = "steam-p")
    val phase = if (on) ph else 0.4f
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val bowl = Path().apply {
            moveTo(w * 0.12f, h * 0.55f)
            lineTo(w * 0.88f, h * 0.55f)
            cubicTo(w * 0.88f, h * 0.85f, w * 0.68f, h * 0.93f, w * 0.5f, h * 0.93f)
            cubicTo(w * 0.32f, h * 0.93f, w * 0.12f, h * 0.85f, w * 0.12f, h * 0.55f)
            close()
        }
        drawPath(bowl, accent)
        drawLine(tint, Offset(w * 0.08f, h * 0.55f), Offset(w * 0.92f, h * 0.55f), strokeWidth = h * 0.05f, cap = StrokeCap.Round)
        drawLine(tint.copy(alpha = 0.6f), Offset(w * 0.32f, h * 0.975f), Offset(w * 0.68f, h * 0.975f), strokeWidth = h * 0.04f, cap = StrokeCap.Round)
        for (i in 0..2) {
            val x0 = w * (0.3f + 0.2f * i)
            val p = (phase + i * 0.33f) % 1f
            val path = Path()
            val steps = 12
            for (k in 0..steps) {
                val f = k / steps.toFloat()
                val y = h * 0.5f - (h * 0.32f) * f - p * h * 0.1f
                val x = x0 + sin((f * 3f + p * 6.2832f + i).toDouble()).toFloat() * w * 0.035f
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            val alpha = sin(p * 3.14159f).coerceIn(0f, 1f) * 0.85f
            drawPath(path, tint.copy(alpha = alpha), style = Stroke(w * 0.035f, cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun MessHero(vm: KecViewModel, sum: Mess.Summary?, today: LocalDate) {
    val white = Color.White
    val dim = Color.White.copy(alpha = 0.75f)
    val shape = RoundedCornerShape(30.dp)
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(shape)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFF59F00), Color(0xFFC2410C), Color(0xFF431407))))
            .drawBehind {
                for (i in 1..4) drawCircle(Color.White.copy(alpha = 0.05f), size.width * 0.13f * i, Offset(size.width * 0.86f, size.height * 0.28f), style = Stroke(1.dp.toPx()))
            }
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SteamBowl(80.dp, white, Color(0xFFFFD43B))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (sum == null) "MESS" else "MESS PAID TILL", style = MaterialTheme.typography.labelSmall, color = dim)
                if (sum == null) {
                    Text("No payment yet", style = MaterialTheme.typography.titleLarge, color = white)
                    Text("Add the mess fee you paid. KEC counts your days and tells you when the next one is due.", style = MaterialTheme.typography.bodySmall, color = dim)
                } else {
                    Text(sum.coveredUntil?.let { dateLong(it) } ?: "Beyond 4 years", style = MaterialTheme.typography.titleLarge, color = white)
                    val due = sum.dueOn
                    val n = sum.daysToDue
                    Text(
                        if (due != null && n != null) "Next payment: ${dateShort(due)} ${due.year} (${dueWhen(n)})" else "Next payment: not needed soon",
                        style = MaterialTheme.typography.bodySmall, color = dim,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (sum == null) {
            KButton("Add mess payment", { vm.sheet = Sheet.Fee(null, FeeKind.MESS) }, Modifier.fillMaxWidth(), BtnKind.PRIMARY, KIcons.Plus)
        } else {
            val left = sum.remaining.coerceAtLeast(0)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigNumber(left.toString(), if (sum.remaining <= 0) Color(0xFFFFA8A8) else white, 6.dp)
                Text("days left", style = MaterialTheme.typography.labelMedium, color = dim, modifier = Modifier.padding(bottom = 2.dp))
            }
            Spacer(Modifier.height(12.dp))
            TickBar(sum.usedFraction, white)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${sum.usedDays} used", style = MaterialTheme.typography.labelMedium, color = dim)
                Text("${sum.paidDays} paid", style = MaterialTheme.typography.labelMedium, color = dim)
            }
        }
    }
}

@Composable
private fun HeroNum(label: String, value: Int, color: Color) {
    val c = KecTheme.c
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CountUpText(value, MaterialTheme.typography.headlineSmall, color)
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.heroDim)
    }
}

// ====================================================================== today quick mark

@Composable
private fun TodayMarkCard(vm: KecViewModel, sum: Mess.Summary?, today: LocalDate) {
    val c = KecTheme.c
    val db = vm.db
    val haptic = rememberHaptic()
    val explicit = db.messDays[today]
    val effective = Mess.statusOn(db, today, today, sum?.start ?: today)
    KCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.accSoft), contentAlignment = Alignment.Center) {
                Icon(KIcons.Cal, null, Modifier.size(22.dp), tint = c.acc)
            }
            Column(Modifier.weight(1f)) {
                Text("Today in the mess", style = MaterialTheme.typography.titleSmall, color = c.ink)
                Text(
                    when {
                        explicit != null -> "${dateMid(today)} \u00b7 ${explicit.label}"
                        effective != null -> "${dateMid(today)} \u00b7 ${effective.label} (assumed)"
                        else -> "${dateMid(today)} \u00b7 not marked"
                    },
                    style = MaterialTheme.typography.bodySmall, color = c.ink3,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MessStatus.entries.forEach { st ->
                val col = messColor(st)
                val on = explicit == st
                val soft = explicit == null && effective == st
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .background(if (on) col.copy(alpha = 0.2f) else c.surface2)
                        .border(1.dp, if (on) col else if (soft) col.copy(alpha = 0.5f) else c.line, RoundedCornerShape(16.dp))
                        .bounceClick { haptic(false); vm.commit(Mess.markRange(vm.db, today, today, if (explicit == st) null else st)) }
                        .padding(vertical = 11.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(messIcon(st), null, Modifier.size(22.dp), tint = if (on || soft) col else c.ink2)
                    Text(messShort(st), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), color = if (on) col else c.ink2, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        KButton("Mark many days", { vm.sheet = Sheet.MessRange }, Modifier.fillMaxWidth(), BtnKind.OUTLINE, KIcons.Cal, small = true)
    }
}

// ====================================================================== stats

@Composable
private fun StatTiles(vm: KecViewModel, sum: Mess.Summary?) {
    val db = vm.db
    fun count(st: MessStatus) = db.messDays.values.count { it == st }
    val vals = listOf(
        MessStatus.ATE to (sum?.ate ?: count(MessStatus.ATE)),
        MessStatus.HOLIDAY to (sum?.holiday ?: count(MessStatus.HOLIDAY)),
        MessStatus.MEDICAL to (sum?.medical ?: count(MessStatus.MEDICAL)),
        MessStatus.PERSONAL to (sum?.personal ?: count(MessStatus.PERSONAL)),
    )
    val c = KecTheme.c
    Column {
        SectionTitle("Your mess days")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            vals.forEach { (st, n) ->
                val col = messColor(st)
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(18.dp)).padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(messIcon(st), null, Modifier.size(18.dp), tint = col)
                    CountUpText(n, MaterialTheme.typography.titleLarge, c.ink)
                    Text(messShort(st), style = MaterialTheme.typography.labelSmall, color = c.ink3, maxLines = 1)
                }
            }
        }
    }
}

// ====================================================================== calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MessCalendar(vm: KecViewModel, sum: Mess.Summary?, today: LocalDate) {
    val c = KecTheme.c
    val db = vm.db
    val m = vm.messMonth
    val first = m.withDayOfMonth(1)
    val lead = first.dayOfWeek.value % 7
    val len = first.lengthOfMonth()
    val rows = (lead + len + 6) / 7
    val start = sum?.start
    Column {
        SectionTitle("Calendar")
        KCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KIconButton(KIcons.Left, "Previous month", { vm.messMonth = vm.messMonth.minusMonths(1) })
                Text("${MONTHS[first.monthValue - 1]} ${first.year}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = c.ink, textAlign = TextAlign.Center)
                KIconButton(KIcons.Right, "Next month", { vm.messMonth = vm.messMonth.plusMonths(1) })
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                listOf("S", "M", "T", "W", "T", "F", "S").forEach {
                    Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = c.ink3, textAlign = TextAlign.Center)
                }
            }
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val idx = r * 7 + col - lead
                        if (idx < 0 || idx >= len) { Box(Modifier.weight(1f).aspectRatio(1f)); continue }
                        val d = first.plusDays(idx.toLong())
                        val st = db.messDays[d]
                        val assumed = st == null && db.settings.messAssumeAte && start != null && !d.isBefore(start) && !d.isAfter(today)
                        val tint = st?.let { messColor(it) }
                        val isDue = sum?.dueOn == d
                        val dot = when {
                            isDue -> c.bad
                            tint != null -> tint
                            assumed -> c.ok.copy(alpha = 0.45f)
                            else -> Color.Transparent
                        }
                        val cell = RoundedCornerShape(11.dp)
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).padding(2.dp).clip(cell)
                                .background(tint?.copy(alpha = 0.2f) ?: Color.Transparent)
                                .then(if (d == today) Modifier.border(1.5.dp, c.acc, cell) else if (isDue) Modifier.border(1.dp, c.bad, cell) else Modifier)
                                .bounceClick { vm.sheet = Sheet.MessDay(d) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${d.dayOfMonth}", style = MaterialTheme.typography.bodySmall, color = if (d == today) c.acc else c.ink)
                                Box(Modifier.size(5.dp).clip(CircleShape).background(dot))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MessStatus.entries.forEach { KChip(it.label, messTone(it), messIcon(it)) }
                KChip("Payment due", Tone.BAD, KIcons.Rupee)
            }
            Text("Tap a day to mark it. Plan ahead too: a holiday you mark in the future moves your due date.", style = MaterialTheme.typography.bodySmall, color = c.ink3, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

// ====================================================================== menu

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MenuCard(vm: KecViewModel, today: LocalDate) {
    val c = KecTheme.c
    val st = vm.db.settings
    val times = Mess.times(st)
    val todayIdx = Mess.dayIndex(today)
    var view by remember { mutableStateOf(todayIdx) }
    val nowMeal = Mess.mealAt(times, nowMinutes())
    val menu = Mess.menuFor(vm.db, view)
    Column {
        SectionTitle("Mess menu", trailing = { KButton("Edit", { openMenuEditor(vm, view, -1) }, kind = BtnKind.TONAL, icon = KIcons.Edit, small = true) })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            WEEK.forEachIndexed { i, name ->
                val on = i == view
                Box(
                    Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (on) c.ink else c.surface)
                        .border(1.dp, if (on) c.ink else if (i == todayIdx) c.acc.copy(alpha = 0.7f) else c.line, RoundedCornerShape(14.dp))
                        .bounceClick { view = i },
                    contentAlignment = Alignment.Center,
                ) { Text(name, style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp), color = if (on) c.bg else c.ink2, maxLines = 1) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MEALS.forEachIndexed { i, meal ->
                val live = view == todayIdx && i == nowMeal
                val dishes = Dish.split(meal.pick(menu))
                KCard(
                    Modifier.fillMaxWidth().bounceClick { openMenuEditor(vm, view, i) },
                    accent = if (live) meal.color else null, padding = PaddingValues(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(meal.color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                            Icon(meal.icon, null, Modifier.size(20.dp).then(if (live) Modifier.bob(2.dp) else Modifier), tint = meal.color)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(meal.name, style = MaterialTheme.typography.titleSmall, color = c.ink)
                            Text(timeRange(times[i].first, times[i].second, st.h24), style = MaterialTheme.typography.labelSmall, color = c.ink3)
                        }
                        if (live) KChip("Now", Tone.ACC)
                        Icon(KIcons.Edit, null, Modifier.size(16.dp), tint = c.ink3)
                    }
                    Spacer(Modifier.height(10.dp))
                    if (dishes.isEmpty()) {
                        Text("Tap to add what is served", style = MaterialTheme.typography.bodySmall, color = c.ink3)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            dishes.forEach { DishChip(it) }
                        }
                    }
                }
            }
        }
    }
}

/** The whole week at a glance: one row per day, one column per meal. Tap a cell to edit it. */
@Composable
private fun WeekGrid(vm: KecViewModel, today: LocalDate) {
    val c = KecTheme.c
    val todayIdx = Mess.dayIndex(today)
    Column {
        SectionTitle("Weekly timetable")
        KCard(Modifier.fillMaxWidth(), padding = PaddingValues(10.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(40.dp))
                MEALS.forEach { m ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(m.icon, m.name, Modifier.size(18.dp), tint = m.color)
                        Text(m.name.take(5), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = c.ink3, maxLines = 1)
                    }
                }
            }
            for (d in 0..6) {
                val menu = Mess.menuFor(vm.db, d)
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(WEEK[d], Modifier.width(40.dp), style = MaterialTheme.typography.labelMedium, color = if (d == todayIdx) c.acc else c.ink2)
                    MEALS.forEachIndexed { i, m ->
                        val dishes = Dish.split(m.pick(menu))
                        Box(
                            Modifier.weight(1f).padding(horizontal = 2.dp).height(42.dp).clip(RoundedCornerShape(12.dp))
                                .background(m.color.copy(alpha = if (dishes.isEmpty()) 0.05f else 0.12f))
                                .then(if (d == todayIdx) Modifier.border(1.dp, m.color.copy(alpha = 0.55f), RoundedCornerShape(12.dp)) else Modifier)
                                .bounceClick { openMenuEditor(vm, d, i) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (dishes.isEmpty()) Icon(KIcons.Plus, null, Modifier.size(14.dp), tint = c.ink3.copy(alpha = 0.6f))
                            else Row(horizontalArrangement = Arrangement.spacedBy(1.dp), verticalAlignment = Alignment.CenterVertically) {
                                dishes.take(3).forEach { DishIcon(Dish.kindOf(it), 17.dp) }
                                if (dishes.size > 3) Text("+${dishes.size - 3}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = c.ink2)
                            }
                        }
                    }
                }
            }
            Text("Tap any box to change what is served. Dish pictures follow the name you type.", style = MaterialTheme.typography.bodySmall, color = c.ink3, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
        }
    }
}

// ====================================================================== fees

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeesSection(vm: KecViewModel) {
    val c = KecTheme.c
    val fees = vm.db.fees.sortedByDescending { it.paidOn ?: it.from ?: LocalDate.MIN }
    Column {
        SectionTitle("Fee payments")
        if (fees.isEmpty()) {
            KCard(Modifier.fillMaxWidth()) {
                Text("Keep your mess and maintenance fee receipts in one place. UTR number and date are optional.", style = MaterialTheme.typography.bodyMedium, color = c.ink2)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                fees.forEach { f -> FeeCard(vm, f) }
            }
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            KButton("Mess fee", { vm.sheet = Sheet.Fee(null, FeeKind.MESS) }, kind = BtnKind.PRIMARY, icon = KIcons.Plus, small = true)
            KButton("Maintenance fee", { vm.sheet = Sheet.Fee(null, FeeKind.MAINTENANCE) }, kind = BtnKind.OUTLINE, icon = KIcons.Plus, small = true)
            KButton("Other", { vm.sheet = Sheet.Fee(null, FeeKind.OTHER) }, kind = BtnKind.OUTLINE, icon = KIcons.Plus, small = true)
        }
    }
}

@Composable
private fun FeeCard(vm: KecViewModel, f: FeePayment) {
    val c = KecTheme.c
    val bits = listOfNotNull(
        f.paidOn?.let { "Paid ${dateShort(it)} ${it.year}" },
        f.utr.takeIf { it.isNotBlank() }?.let { "UTR $it" },
    )
    KCard(Modifier.fillMaxWidth().bounceClick { vm.sheet = Sheet.Fee(f.id) }, padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(c.accSoft), contentAlignment = Alignment.Center) {
                Icon(feeIcon(f.kind), null, Modifier.size(22.dp), tint = c.acc)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(f.kind.label, style = MaterialTheme.typography.titleSmall, color = c.ink)
                    if (f.amount != null) Text(Mess.fmtMoney(f.amount), style = MaterialTheme.typography.titleSmall, color = c.acc)
                }
                Text(if (bits.isEmpty()) "No UTR or date noted" else bits.joinToString(" \u00b7 "), style = MaterialTheme.typography.bodySmall, color = c.ink3, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (f.kind == FeeKind.MESS) {
                    val from = Mess.startOf(f, LocalDate.now())
                    Text("${plural(f.days, "day")} from ${dateShort(from)} ${from.year}", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                }
                if (f.note.isNotBlank()) Text(f.note, style = MaterialTheme.typography.bodySmall, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(KIcons.Edit, "Edit", Modifier.size(18.dp), tint = c.ink3)
        }
    }
}

// ====================================================================== compact card for the Today screen

@Composable
fun MessTodayCard(vm: KecViewModel, date: LocalDate) {
    val c = KecTheme.c
    val db = vm.db
    val today = LocalDate.now()
    val sum = remember(db) { Mess.summary(db, today) }
    val st = db.messDays[date] ?: sum?.let { Mess.statusOn(db, date, today, it.start) }
    val times = Mess.times(db.settings)
    val idx = if (date == today) Mess.mealAt(times, nowMinutes()) else 1
    val meal = MEALS[idx]
    val dishes = Dish.split(meal.pick(Mess.menuFor(db, Mess.dayIndex(date))))
    val warn = sum != null && (sum.state == Mess.State.SOON || sum.state == Mess.State.DUE)
    KCard(Modifier.fillMaxWidth().bounceClick { vm.tab = Tab.MESS }, accent = if (warn) toneColor(if (sum?.state == Mess.State.DUE) Tone.BAD else Tone.WARN) else null, padding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(meal.color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(meal.icon, null, Modifier.size(22.dp).bob(2.dp), tint = meal.color)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Mess \u00b7 ${st?.label ?: "not marked"}", style = MaterialTheme.typography.titleSmall, color = c.ink)
                Text(
                    "${meal.name} \u00b7 " + timeRange(times[idx].first, times[idx].second, db.settings.h24),
                    style = MaterialTheme.typography.bodySmall, color = c.ink3, maxLines = 1,
                )
            }
            Icon(KIcons.Right, null, Modifier.size(18.dp), tint = c.ink3)
        }
        if (dishes.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                dishes.take(5).forEach { d ->
                    Box(Modifier.size(34.dp).clip(CircleShape).background(c.surface2), contentAlignment = Alignment.Center) { DishIcon(Dish.kindOf(d), 24.dp) }
                }
                if (dishes.size > 5) Text("+${dishes.size - 5}", style = MaterialTheme.typography.labelMedium, color = c.ink3)
            }
            Text(dishes.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = c.ink2, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        } else {
            Text("Menu not set \u2014 tap to open the Mess tab", style = MaterialTheme.typography.bodySmall, color = c.ink3, modifier = Modifier.padding(top = 8.dp))
        }
        if (warn && sum != null) {
            val n = sum.daysToDue ?: 0
            Text(if (n > 0) "Next payment due ${dueWhen(n)}" else "Mess payment due now", style = MaterialTheme.typography.labelMedium, color = toneColor(if (n > 0) Tone.WARN else Tone.BAD), modifier = Modifier.padding(top = 8.dp))
        }
    }
}

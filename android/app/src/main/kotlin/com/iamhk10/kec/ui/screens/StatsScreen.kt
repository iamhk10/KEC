package com.iamhk10.kec.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.Sheet
import com.iamhk10.kec.StatsView
import com.iamhk10.kec.Tab
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.core.DayStatus
import com.iamhk10.kec.core.Stat
import com.iamhk10.kec.core.Subject
import com.iamhk10.kec.core.SubjectKind
import com.iamhk10.kec.core.Bio
import com.iamhk10.kec.ui.MONTHS_LONG
import com.iamhk10.kec.ui.adviceText
import com.iamhk10.kec.ui.adviceTone
import com.iamhk10.kec.ui.components.*
import com.iamhk10.kec.ui.parseColor
import com.iamhk10.kec.ui.plural
import com.iamhk10.kec.ui.theme.KecTheme
import java.time.LocalDate

@Composable
fun StatsScreen(vm: KecViewModel, today: LocalDate) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(vm, "Subjects", "Attendance") {
            KIconButton(KIcons.Plus, "Add subject", { vm.sheet = Sheet.SubjectEdit(null) }, tint = KecTheme.c.heroFg)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(StatsView.entries.size) { i ->
                val v = StatsView.entries[i]
                PickPill(v.label, vm.statsView == v, { vm.statsView = v })
            }
        }
        when (vm.statsView) {
            StatsView.SUBJECTS -> SubjectsView(vm, today)
            StatsView.BIOMETRIC -> BiometricView(vm, today)
            StatsView.CALENDAR -> CalendarView(vm, today)
            StatsView.INSIGHTS -> InsightsView(vm, today)
            StatsView.REPORTS -> ReportsView(vm, today)
        }
    }
}

@Composable
fun ProgressBar(pct: Double?, target: Int, color: Color, modifier: Modifier = Modifier) {
    val c = KecTheme.c
    val shown = animatedFloat((pct ?: 0.0).toFloat(), 900)
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val r = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(c.surface2, size = size, cornerRadius = r)
        val w = size.width * (shown.coerceIn(0f, 100f) / 100f)
        if (w > 0f) drawRoundRect(color, size = Size(w.coerceAtLeast(size.height), size.height), cornerRadius = r)
        val tx = size.width * target.coerceIn(0, 100) / 100f
        drawLine(c.ink.copy(alpha = 0.6f), Offset(tx, -2f), Offset(tx, size.height + 2f), strokeWidth = 2.dp.toPx())
    }
}

@Composable
fun pctColor(pct: Double?, target: Int): Color {
    val c = KecTheme.c
    return when {
        pct == null -> c.ink3
        pct >= target -> c.ok
        pct >= target - 5 -> c.warn
        else -> c.bad
    }
}

// ====================================================================== subjects

@Composable
private fun SubjectsView(vm: KecViewModel, today: LocalDate) {
    val db = vm.db
    val c = KecTheme.c
    val sum = Core.summary(db)
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (db.subjects.isEmpty()) {
            item {
                EmptyState("No subjects yet", "Add this semester's subjects \u2014 name, code and your own target %.") {
                    KButton("Add a subject", { vm.sheet = Sheet.SubjectEdit(null) }, kind = BtnKind.PRIMARY, icon = KIcons.Plus)
                }
            }
            return@LazyColumn
        }
        item { OverallCard(vm, sum.overall, today) }
        items(db.subjects.size, key = { db.subjects[it].id }) { i ->
            val s = db.subjects[i]
            Box(Modifier.staggerIn(i)) { SubjectCard(s, sum.per.getValue(s.id)) { vm.sheet = Sheet.SubjectDetail(s.id) } }
        }
        item {
            KButton("New subject", { vm.sheet = Sheet.SubjectEdit(null) }, Modifier.fillMaxWidth(), BtnKind.GHOST, KIcons.Plus)
        }
    }
}

@Composable
private fun OverallCard(vm: KecViewModel, st: Stat, today: LocalDate) {
    val c = KecTheme.c
    val db = vm.db
    val a = st.advice
    KCard(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Ring(st.pct, st.target, 118.dp, 12.dp, caption = "overall", numberSize = 25)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(adviceText(a), style = MaterialTheme.typography.titleSmall, color = c.ink)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KChip("${st.p} P", Tone.OK)
                    KChip("${st.a} A", Tone.BAD)
                    if (st.c > 0) KChip("${st.c} C", Tone.NEUTRAL)
                    if (st.d > 0) KChip("${st.d} D", Tone.DUTY)
                }
                Text("${st.att} of ${st.tot} classes \u00b7 target ${st.target}%", style = MaterialTheme.typography.bodySmall, color = c.ink3)
            }
        }
        val proj = Core.projection(db, null, today)
        if (proj != null && proj.rem > 0) {
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).dashedTop(c.line2))
            Spacer(Modifier.height(10.dp))
            Text(
                if (!proj.reachable) "${proj.rem} classes left this semester \u2014 even attending all of them won't reach ${st.target}%."
                else "${proj.rem} classes left this semester: you can skip at most ${proj.canMiss} and must attend ${proj.mustAttend}.",
                style = MaterialTheme.typography.bodySmall, color = c.ink2,
            )
        }
    }
}

@Composable
private fun SubjectCard(s: Subject, st: Stat, onClick: () -> Unit) {
    val c = KecTheme.c
    val col = parseColor(s.color)
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.line, shape).bounceClick(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(col.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(if (s.kind == SubjectKind.LAB) KIcons.Flask else KIcons.Book, null, Modifier.size(15.dp), tint = col)
            }
            Column(Modifier.weight(1f)) {
                Text(s.name, style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = listOf(s.code, s.teacher).filter { it.isNotEmpty() }.joinToString(" · ")
                if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(Core.fmtPct(st.pct), style = MaterialTheme.typography.titleLarge, color = pctColor(st.pct, st.target))
        }
        ProgressBar(st.pct, st.target, pctColor(st.pct, st.target))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KChip(adviceText(st.advice), adviceTone(st.advice), modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.weight(1f))
            Text("${st.att}/${st.tot}", style = MaterialTheme.typography.bodySmall, color = c.ink3)
        }
    }
}

// ====================================================================== calendar

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CalendarView(vm: KecViewModel, today: LocalDate) {
    val db = vm.db
    val c = KecTheme.c
    val month = vm.calMonth
    val first = month.withDayOfMonth(1)
    val lead = Core.dow(first) // Sunday-first grid
    val len = first.lengthOfMonth()
    val rs = Core.rangeStats(db, first, first.withDayOfMonth(len))
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KIconButton(KIcons.Left, "Previous month", { vm.calMonth = first.minusMonths(1) })
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(MONTHS_LONG[first.monthValue - 1] + " " + first.year, style = MaterialTheme.typography.titleLarge, color = c.ink)
                    Text(
                        if (rs.tot > 0) "${Core.fmtPct(rs.pct)} · ${rs.p}P ${rs.a}A" else "Nothing marked this month",
                        style = MaterialTheme.typography.bodySmall, color = c.ink3,
                    )
                }
                KIconButton(KIcons.Right, "Next month", { vm.calMonth = first.plusMonths(1) })
            }
        }
        item {
            KCard(Modifier.fillMaxWidth(), padding = PaddingValues(10.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    Core.DAY_SHORT.forEach { Text(it.take(1), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = c.ink3, textAlign = TextAlign.Center) }
                }
                Spacer(Modifier.height(6.dp))
                val rows = (lead + len + 6) / 7
                for (r in 0 until rows) {
                    Row(Modifier.fillMaxWidth()) {
                        for (col in 0 until 7) {
                            val dayNum = r * 7 + col - lead + 1
                            Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                                if (dayNum in 1..len) {
                                    val d = first.withDayOfMonth(dayNum)
                                    CalCell(d, today, Core.dayStatus(db, d), Core.isWorking(db, d)) { vm.date = d; vm.tab = Tab.TODAY }
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Legend("Sunday", c.gold); Legend("Full", c.ok); Legend("Partial", c.warn); Legend("Absent", c.bad); Legend("Holiday", c.duty); Legend("Cancelled", c.ink3)
            }
        }
        item {
            KButton("Jump to today", { vm.calMonth = today.withDayOfMonth(1) }, Modifier.fillMaxWidth(), BtnKind.GHOST, small = true)
        }
    }
}

@Composable
private fun Legend(label: String, col: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(col))
        Text(label, style = MaterialTheme.typography.bodySmall, color = KecTheme.c.ink3)
    }
}

@Composable
private fun CalCell(d: LocalDate, today: LocalDate, status: DayStatus?, working: Boolean, onClick: () -> Unit) {
    val c = KecTheme.c
    val col = when (status) {
        DayStatus.FULL -> c.ok
        DayStatus.PART -> c.warn
        DayStatus.NONE -> c.bad
        DayStatus.HOLIDAY -> c.duty
        DayStatus.CANCELLED -> c.ink3
        DayStatus.NOTE -> c.line2
        null -> null
    }
    val isToday = d == today
    val sunday = Core.isSunday(d)
    Box(
        Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
            .background(if (sunday) c.gold.copy(alpha = 0.08f) else col?.copy(alpha = 0.18f) ?: Color.Transparent)
            .then(if (isToday) Modifier.border(2.dp, c.acc, RoundedCornerShape(12.dp)) else Modifier)
            .bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "${d.dayOfMonth}", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
            color = if (sunday) c.gold else if (!working && status == null) c.ink3.copy(alpha = 0.6f) else c.ink,
        )
        if (col != null && !sunday) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).size(5.dp).clip(CircleShape).background(col))
    }
}

// ====================================================================== insights

@Composable
private fun InsightsView(vm: KecViewModel, today: LocalDate) {
    val db = vm.db
    val c = KecTheme.c
    val sum = Core.summary(db)
    val week = Core.rangeStats(db, today.minusDays(6), today)
    val month = Core.rangeStats(db, today.minusDays(29), today)
    val streak = Core.streak(db, today)
    val misses = IntArray(7)
    for ((d, rec) in db.records) if (rec.holiday.isEmpty()) misses[Core.dow(d)] += Core.dayCounts(db, d).a
    val maxMiss = (misses.maxOrNull() ?: 0).coerceAtLeast(1)
    val ranked = db.subjects.mapNotNull { s -> sum.per[s.id]?.takeIf { it.tot > 0 }?.let { s to it } }.sortedBy { it.second.pct ?: 0.0 }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniStat("Streak", "$streak", plural(streak, "day") + " without an absence", Tone.OK, Modifier.weight(1f))
                MiniStat("7 days", Core.fmtPct(week.pct), "${week.p}P · ${week.a}A", if ((week.pct ?: 100.0) >= db.settings.target) Tone.OK else Tone.BAD, Modifier.weight(1f))
                MiniStat("30 days", Core.fmtPct(month.pct), "${month.p}P · ${month.a}A", if ((month.pct ?: 100.0) >= db.settings.target) Tone.OK else Tone.BAD, Modifier.weight(1f))
            }
        }
        item {
            KCard(Modifier.fillMaxWidth()) {
                SectionTitle("Most missed weekday")
                Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    val worst = Core.mostMissedWeekday(db)?.first
                    for (i in 0..6) {
                        Column(Modifier.weight(1f).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            Text("${misses[i]}", style = MaterialTheme.typography.bodySmall, color = c.ink3)
                            Spacer(Modifier.height(3.dp))
                            Box(
                                Modifier.fillMaxWidth().height((8 + 74 * misses[i] / maxMiss).dp).clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                    .background(if (i == worst) c.bad else c.acc.copy(alpha = if (misses[i] == 0) 0.15f else 0.55f)),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(Core.DAY_SHORT[i].take(1), style = MaterialTheme.typography.labelSmall, color = if (i == worst) c.bad else c.ink2)
                        }
                    }
                }
                val worst = Core.mostMissedWeekday(db)
                Spacer(Modifier.height(8.dp))
                Text(
                    if (worst != null) "You miss the most classes on ${Core.DAY_NAMES[worst.first]}s (${worst.second} so far)." else "Not enough data to show a pattern yet.",
                    style = MaterialTheme.typography.bodySmall, color = c.ink2,
                )
            }
        }
        if (ranked.isNotEmpty()) {
            item {
                KCard(Modifier.fillMaxWidth()) {
                    SectionTitle("Weakest to strongest")
                    ranked.forEachIndexed { i, (s, st) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).bounceClick { vm.sheet = Sheet.SubjectDetail(s.id) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = c.ink3, modifier = Modifier.width(18.dp))
                            Box(Modifier.size(10.dp).clip(CircleShape).background(parseColor(s.color)))
                            Text(s.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(Core.fmtPct(st.pct), style = MaterialTheme.typography.titleSmall, color = pctColor(st.pct, st.target))
                        }
                    }
                }
            }
        }
        item {
            val trend = overallTrend(db)
            KCard(Modifier.fillMaxWidth()) {
                SectionTitle("Overall trend")
                if (trend.size >= 2) {
                    Sparkline(trend, db.settings.target)
                    Spacer(Modifier.height(6.dp))
                    Text("Running attendance across all subjects. The dashed line is your ${db.settings.target}% target.", style = MaterialTheme.typography.bodySmall, color = c.ink3)
                } else Text("Mark a few days and your trend will appear here.", style = MaterialTheme.typography.bodyMedium, color = c.ink2)
            }
        }
        item {
            val proj = Core.projection(db, null, today)
            KCard(Modifier.fillMaxWidth()) {
                SectionTitle("Semester outlook")
                if (proj == null) {
                    Text("Set the semester end date in More \u2192 Attendance rules to see how many of the remaining classes you can skip.", style = MaterialTheme.typography.bodyMedium, color = c.ink2)
                } else {
                    Text("${proj.rem} classes left", style = MaterialTheme.typography.titleMedium, color = c.ink)
                    Spacer(Modifier.height(4.dp))
                    Text("Attend everything \u2192 ${Core.fmtPct(proj.finalIfAll)}", style = MaterialTheme.typography.bodyMedium, color = c.ok)
                    Text("Skip everything \u2192 ${Core.fmtPct(proj.finalIfNone)}", style = MaterialTheme.typography.bodyMedium, color = c.bad)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (proj.reachable) "To stay at ${proj.target}% you can skip at most ${proj.canMiss}." else "${proj.target}% is no longer reachable.",
                        style = MaterialTheme.typography.bodySmall, color = c.ink2,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, sub: String, tone: Tone, modifier: Modifier) {
    val c = KecTheme.c
    KCard(modifier, padding = PaddingValues(12.dp)) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.ink3)
        Text(value, style = MaterialTheme.typography.headlineSmall, color = toneColor(tone))
        Text(sub, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = c.ink3, maxLines = 2)
    }
}

private fun overallTrend(db: com.iamhk10.kec.core.Db): List<Double> {
    var att = db.subjects.sumOf { it.baseAtt }
    var tot = db.subjects.sumOf { it.baseTot }
    val out = ArrayList<Double>()
    for (d in db.records.keys.sorted()) {
        val dc = Core.dayCounts(db, d)
        if (dc.holiday || dc.p + dc.a == 0) continue
        att += dc.p; tot += dc.p + dc.a
        if (tot > 0) out.add(att * 100.0 / tot)
    }
    return out
}


// ====================================================================== biometric

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun BiometricView(vm: KecViewModel, today: LocalDate) {
    val db = vm.db
    val c = KecTheme.c
    val st = remember(db) { Core.bioStat(db) }
    val months = remember(db, today) { Core.reportMonths(db, today).map { Core.monthReport(db, it) }.filter { it.bio.total > 0 } }
    val recent = remember(db) { db.records.entries.filter { it.value.bio != null }.sortedByDescending { it.key }.take(10) }
    val h24 = db.settings.h24
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            KCard(Modifier.fillMaxWidth().staggerIn(0), padding = PaddingValues(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Ring(st.pct, st.target, 118.dp, 12.dp, caption = "biometric", numberSize = 25)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(KIcons.Fingerprint, null, Modifier.size(18.dp), tint = c.acc)
                            Text("College punch record", style = MaterialTheme.typography.titleSmall, color = c.ink)
                        }
                        if (st.total > 0) Text(adviceText(st.advice), style = MaterialTheme.typography.bodyMedium, color = c.ink2)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { KChip("${st.present} present", Tone.OK); KChip("${st.absent} missed", Tone.BAD) }
                        Text("Target ${st.target}% \u00b7 change it in More", style = MaterialTheme.typography.bodySmall, color = c.ink3)
                    }
                }
            }
        }
        if (st.total == 0) {
            item {
                EmptyState("No biometric days yet", "On the Today screen, mark each college day as Punched or Missed. It is kept separate from your class attendance.") {
                    KButton("Go to Today", { vm.date = today; vm.tab = Tab.TODAY }, kind = BtnKind.PRIMARY, icon = KIcons.Today)
                }
            }
            return@LazyColumn
        }
        item {
            val first = today.withDayOfMonth(1)
            KCard(Modifier.fillMaxWidth().staggerIn(1)) {
                Text(MONTHS_LONG[today.monthValue - 1].uppercase() + " \u00b7 THIS MONTH", style = MaterialTheme.typography.labelSmall, color = c.ink2)
                Spacer(Modifier.height(10.dp))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (day in 1..first.lengthOfMonth()) {
                        val d = first.withDayOfMonth(day)
                        val b = db.records[d]?.bio
                        val sunday = Core.isSunday(d)
                        val col = when {
                            b?.present == true -> c.ok
                            b?.present == false -> c.bad
                            else -> Color.Transparent
                        }
                        Box(
                            Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(col.copy(alpha = if (b != null) 0.22f else 0f))
                                .border(1.dp, if (b != null) col else if (d == today) c.acc else c.line, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("$day", style = MaterialTheme.typography.labelMedium, color = if (b != null) col else if (sunday) c.ink3.copy(alpha = 0.5f) else c.ink2)
                        }
                    }
                }
            }
        }
        if (months.isNotEmpty()) {
            item { SectionTitle("By month") }
            items(months.size) { i ->
                val m = months[i]
                KCard(Modifier.fillMaxWidth().staggerIn(i + 2), padding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(MONTHS_LONG[m.month.monthValue - 1] + " " + m.month.year, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = c.ink)
                        Text(Core.fmtPct(m.bio.pct), style = MaterialTheme.typography.titleMedium, color = pctColor(m.bio.pct, m.bio.target))
                    }
                    Spacer(Modifier.height(8.dp))
                    ProgressBar(m.bio.pct, m.bio.target, pctColor(m.bio.pct, m.bio.target))
                    Spacer(Modifier.height(6.dp))
                    Text("${m.bio.present} present \u00b7 ${m.bio.absent} missed", style = MaterialTheme.typography.bodySmall, color = c.ink3)
                }
            }
        }
        if (recent.isNotEmpty()) {
            item { SectionTitle("Recent punches") }
            item {
                KCard(Modifier.fillMaxWidth()) {
                    recent.forEach { (d, rec) ->
                        val b = rec.bio ?: return@forEach
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(com.iamhk10.kec.ui.dateMid(d), style = MaterialTheme.typography.bodyMedium, color = c.ink)
                                if (b.present && (b.inAt != null || b.outAt != null))
                                    Text(
                                        (b.inAt?.let { "In " + Core.fmtTime(it, h24) } ?: "") + (if (b.inAt != null && b.outAt != null) " \u00b7 " else "") + (b.outAt?.let { "Out " + Core.fmtTime(it, h24) } ?: ""),
                                        style = MaterialTheme.typography.bodySmall, color = c.ink3,
                                    )
                            }
                            KChip(if (b.present) "Punched" else "Missed", if (b.present) Tone.OK else Tone.BAD)
                        }
                    }
                }
            }
        }
    }
}

// ====================================================================== reports

@Composable
private fun ReportsView(vm: KecViewModel, today: LocalDate) {
    val db = vm.db
    val c = KecTheme.c
    val reports = remember(db, today) { Core.reportMonths(db, today).map { Core.monthReport(db, it) } }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (reports.isEmpty()) {
            item { EmptyState("No reports yet", "A report is created for every month you record attendance. Come back after marking some classes.") }
            return@LazyColumn
        }
        items(reports.size) { i ->
            val r = reports[i]
            KCard(Modifier.fillMaxWidth().staggerIn(i).bounceClick { vm.sheet = Sheet.Report(r.month) }, padding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Ring(r.pct, r.target, 66.dp, 7.dp, numberSize = 15)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(MONTHS_LONG[r.month.monthValue - 1] + " " + r.month.year, style = MaterialTheme.typography.titleSmall, color = c.ink)
                        Text("${r.att}/${r.tot} classes" + if (r.bio.total > 0) " \u00b7 biometric " + Core.fmtPct(r.bio.pct) else "", style = MaterialTheme.typography.bodySmall, color = c.ink3)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { KChip("${r.p} P", Tone.OK); KChip("${r.a} A", Tone.BAD) }
                    }
                    Icon(KIcons.Report, null, Modifier.size(20.dp), tint = c.ink3)
                }
            }
        }
    }
}

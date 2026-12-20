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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
        Box(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            SegmentedControl(
                listOf("Subjects", "Calendar", "Insights"), vm.statsView.ordinal, { vm.statsView = StatsView.entries[it] },
                icons = listOf(KIcons.List, KIcons.Cal, KIcons.Chart),
            )
        }
        when (vm.statsView) {
            StatsView.SUBJECTS -> SubjectsView(vm, today)
            StatsView.CALENDAR -> CalendarView(vm, today)
            StatsView.INSIGHTS -> InsightsView(vm, today)
        }
    }
}

@Composable
fun ProgressBar(pct: Double?, target: Int, color: Color, modifier: Modifier = Modifier) {
    val c = KecTheme.c
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val r = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(c.surface2, size = size, cornerRadius = r)
        val w = size.width * ((pct ?: 0.0).toFloat().coerceIn(0f, 100f) / 100f)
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
            SubjectCard(s, sum.per.getValue(s.id)) { vm.sheet = Sheet.SubjectDetail(s.id) }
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
            Box(Modifier.size(12.dp).clip(CircleShape).background(col))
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

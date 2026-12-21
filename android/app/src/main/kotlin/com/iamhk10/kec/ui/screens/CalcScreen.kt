package com.iamhk10.kec.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iamhk10.kec.CalcMode
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.core.AdviceState
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.ui.adviceText
import com.iamhk10.kec.ui.adviceTone
import com.iamhk10.kec.ui.components.*
import com.iamhk10.kec.ui.parseColor
import com.iamhk10.kec.ui.plural
import com.iamhk10.kec.ui.theme.KecTheme
import java.time.LocalDate

@Composable
fun CalcScreen(vm: KecViewModel, today: LocalDate) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(vm, "Skip & recover", "Calculator")
        Box(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            SegmentedControl(listOf("My data", "Manual", "Planner"), vm.calcMode.ordinal, { vm.calcMode = CalcMode.entries[it] })
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (vm.calcMode) {
                CalcMode.LIVE -> liveItems(vm, today)
                CalcMode.MANUAL -> manualItems(vm)
                CalcMode.PLAN -> planItems(vm)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.liveItems(vm: KecViewModel, today: LocalDate) {
    val db = vm.db
    if (db.subjects.isEmpty()) {
        item { EmptyState("No data yet", "Add subjects and mark some attendance first, or use the Manual tab to type your own numbers.") }
        return
    }
    val sum = Core.summary(db)
    val sid = vm.calcSid?.takeIf { db.subject(it) != null }
    val st = if (sid != null) sum.per.getValue(sid) else sum.overall
    val target = vm.calcTarget ?: st.target
    item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Calculate for")
            com.iamhk10.kec.ui.screens.PickerRow(vm, sid)
        }
    }
    item {
        KCard(Modifier.fillMaxWidth()) {
            RowField("Target %", if (vm.calcTarget != null) "Changed for this calculator only" else "From your settings") {
                Stepper(target, 1, 100, { vm.calcTarget = if (it == st.target) null else it }, step = 1, unit = "%")
            }
        }
    }
    item { Verdict(st.att, st.tot, target, if (sid != null) db.subject(sid)?.name ?: "" else "Overall") }
    item { WhatIfCard(st.att, st.tot, target) }
    item { ProjectionCard(vm, sid, today, target) }
}

@Composable
fun PickerRow(vm: KecViewModel, sid: String?) {
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item { PickPill("Overall", sid == null, { vm.calcSid = null; vm.calcTarget = null }) }
        items(vm.db.subjects.size) { i ->
            val s = vm.db.subjects[i]
            PickPill(s.code.ifEmpty { s.name }, s.id == sid, { vm.calcSid = s.id; vm.calcTarget = null }, dot = parseColor(s.color))
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.manualItems(vm: KecViewModel) {
    val att = vm.manualAtt.toIntOrNull()
    val tot = vm.manualTot.toIntOrNull()
    val valid = att != null && tot != null && tot > 0 && att in 0..tot
    item {
        KCard(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp)) {
            Text("Enter your numbers", style = MaterialTheme.typography.titleMedium, color = KecTheme.c.ink)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KTextField(vm.manualAtt, { vm.manualAtt = it.filter(Char::isDigit).take(4) }, "Classes attended", Modifier.weight(1f), keyboardType = KeyboardType.Number)
                KTextField(vm.manualTot, { vm.manualTot = it.filter(Char::isDigit).take(4) }, "Total classes held", Modifier.weight(1f), keyboardType = KeyboardType.Number)
            }
            RowField("Target %", null) {
                Stepper(vm.manualTarget, 1, 100, { vm.manualTarget = it }, unit = "%")
            }
        }
    }
    if (valid) {
        item { Verdict(att!!, tot!!, vm.manualTarget, "Your numbers") }
        item { WhatIfCard(att!!, tot!!, vm.manualTarget) }
    } else {
        item {
            Banner(
                "Numbers incomplete",
                if (att != null && tot != null && att > tot) "Attended classes can't be more than the total." else "Enter both attended and total classes.",
                KIcons.Info, Tone.NEUTRAL,
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.planItems(vm: KecViewModel) {
    val db = vm.db
    item {
        KCard(Modifier.fillMaxWidth()) {
            DateField("Which day are you planning?", vm.plannerDate, { if (it != null) vm.plannerDate = it })
        }
    }
    val p = Core.plannerFor(db, vm.plannerDate)
    if (db.subjects.isEmpty() || p.rows.isEmpty()) {
        item {
            EmptyState(
                if (p.plan.holiday.isNotEmpty()) "Holiday" else if (p.plan.sunday) "Sunday \u2014 weekly holiday" else if (!p.plan.working) "Day off" else "No pending classes",
                if (p.plan.holiday.isNotEmpty()) p.plan.holiday else "There are no unmarked classes on this day, or the timetable is empty.",
            )
        }
        return
    }
    item {
        val tone = if (p.allSafe) Tone.OK else Tone.BAD
        Banner(
            if (p.allSafe) "You can skip every class this day" else "Skipping the whole day is risky",
            plural(p.classes, "class", "classes") + " · overall " + Core.fmtPct(db.let { Core.summary(it).overall.pct }) + " → " + Core.fmtPct(p.overallAfter),
            if (p.allSafe) KIcons.Shield else KIcons.Alert, tone,
        )
    }
    items(p.rows.size) { i ->
        val r = p.rows[i]
        val s = db.subject(r.sid) ?: return@items
        KCard(Modifier.fillMaxWidth(), padding = PaddingValues(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(11.dp).clip(CircleShape).background(parseColor(s.color)))
                Text(s.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = KecTheme.c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                KChip(if (r.ok) "Safe" else "Risky", if (r.ok) Tone.OK else Tone.BAD)
            }
            Spacer(Modifier.height(8.dp))
            val ink = KecTheme.c
            Text("${plural(r.n, "class", "classes")} \u00b7 now ${Core.fmtPct(r.before)} (target ${r.target}%)", style = MaterialTheme.typography.bodySmall, color = ink.ink3)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Skip \u2192 ${Core.fmtPct(r.afterMiss)}", style = MaterialTheme.typography.bodyMedium, color = if (r.ok) ink.ok else ink.bad)
                Text("Attend \u2192 ${Core.fmtPct(r.afterAttend)}", style = MaterialTheme.typography.bodyMedium, color = ink.ink2)
            }
        }
    }
}

// ====================================================================== shared cards

@Composable
fun Verdict(att: Int, tot: Int, target: Int, label: String) {
    val c = KecTheme.c
    val a = Core.advice(att, tot, target)
    val pct = if (tot > 0) att * 100.0 / tot else null
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(c.hero).then(if (c.dark) Modifier.border(1.dp, c.line, shape) else Modifier).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Ring(pct, target, 108.dp, 11.dp, caption = "$att / $tot", numberSize = 22, track = c.heroSoft, textColor = c.heroFg)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(width = 16.dp, height = 2.dp).background(c.gold))
                Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.heroDim, maxLines = 1)
            }
            when (a.state) {
                AdviceState.SAFE -> {
                    CountUpText(a.bunk, MaterialTheme.typography.displaySmall, c.heroFg)
                    Text(if (a.bunk == 1) "class you can safely skip" else "classes you can safely skip", style = MaterialTheme.typography.bodyMedium, color = c.heroDim)
                }
                AdviceState.LOW -> if (a.need != null) {
                    CountUpText(a.need!!, MaterialTheme.typography.displaySmall, c.heroFg, Modifier.pulse())
                    Text("classes to attend in a row to reach ${target}%", style = MaterialTheme.typography.bodyMedium, color = c.heroDim)
                } else {
                    Text("A 100% target can't be recovered", style = MaterialTheme.typography.titleSmall, color = c.heroFg)
                }
                else -> Text(adviceText(a), style = MaterialTheme.typography.titleMedium, color = c.heroFg)
            }
            Spacer(Modifier.height(6.dp))
            Text("Target $target%", style = MaterialTheme.typography.labelMedium, color = c.heroDim)
        }
    }
}

@Composable
fun WhatIfCard(att: Int, tot: Int, target: Int) {
    val c = KecTheme.c
    var attend by remember { mutableIntStateOf(0) }
    var miss by remember { mutableIntStateOf(0) }
    val pct = Core.whatIf(att, tot, attend, miss)
    val ok = pct != null && pct >= target
    KCard(Modifier.fillMaxWidth()) {
        SectionTitle("What if\u2026")
        RowField("I attend the next", "classes") { Stepper(attend, 0, 500, { attend = it }) }
        RowField("I skip the next", "classes") { Stepper(miss, 0, 500, { miss = it }) }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Attendance would be", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.ink2)
            Text(Core.fmtPct(pct), style = MaterialTheme.typography.titleLarge, color = if (pct == null) c.ink3 else if (ok) c.ok else c.bad, modifier = Modifier.pulse(pct != null && !ok))
        }
    }
}

@Composable
fun ProjectionCard(vm: KecViewModel, sid: String?, today: LocalDate, target: Int) {
    val c = KecTheme.c
    val proj = Core.projection(vm.db, sid, today, target)
    KCard(Modifier.fillMaxWidth()) {
        SectionTitle("Until semester end")
        if (proj == null) {
            Text("Set the semester end date in More \u2192 Attendance rules to see how many of the remaining classes you can skip.", style = MaterialTheme.typography.bodyMedium, color = c.ink2)
        } else if (proj.rem == 0) {
            Text("No classes left according to your timetable.", style = MaterialTheme.typography.bodyMedium, color = c.ink2)
        } else {
            Text("${proj.rem} classes left", style = MaterialTheme.typography.titleMedium, color = c.ink)
            Spacer(Modifier.height(6.dp))
            Text("Attend all \u2192 ${Core.fmtPct(proj.finalIfAll)}", style = MaterialTheme.typography.bodyMedium, color = c.ok)
            Text("Attend none \u2192 ${Core.fmtPct(proj.finalIfNone)}", style = MaterialTheme.typography.bodyMedium, color = c.bad)
            Spacer(Modifier.height(6.dp))
            Text(
                if (proj.reachable) "To hold ${target}% you must attend ${proj.mustAttend} and can skip ${proj.canMiss}." else "Even attending everything, ${target}% is out of reach.",
                style = MaterialTheme.typography.bodySmall, color = c.ink2,
            )
        }
    }
}

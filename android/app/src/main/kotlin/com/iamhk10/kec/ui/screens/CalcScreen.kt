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
        ScreenHeader(vm, "Bunk & recovery", "Calculator")
        Box(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
            SegmentedControl(listOf("Mere data", "Manual", "Planner"), vm.calcMode.ordinal, { vm.calcMode = CalcMode.entries[it] })
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 130.dp),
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
        item { EmptyState("Data nahi hai", "Pehle subjects aur attendance daalo, ya Manual tab mein apne numbers likho.") }
        return
    }
    val sum = Core.summary(db)
    val sid = vm.calcSid?.takeIf { db.subject(it) != null }
    val st = if (sid != null) sum.per.getValue(sid) else sum.overall
    val target = vm.calcTarget ?: st.target
    item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Kiska hisaab?")
            com.iamhk10.kec.ui.screens.PickerRow(vm, sid)
        }
    }
    item {
        KCard(Modifier.fillMaxWidth()) {
            RowField("Target %", if (vm.calcTarget != null) "Sirf calculator ke liye badla hai" else "Settings wala target") {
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
            Text("Apne numbers likho", style = MaterialTheme.typography.titleMedium, color = KecTheme.c.ink)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KTextField(vm.manualAtt, { vm.manualAtt = it.filter(Char::isDigit).take(4) }, "Attend ki", Modifier.weight(1f), keyboardType = KeyboardType.Number)
                KTextField(vm.manualTot, { vm.manualTot = it.filter(Char::isDigit).take(4) }, "Total hui", Modifier.weight(1f), keyboardType = KeyboardType.Number)
            }
            RowField("Target %", null) {
                Stepper(vm.manualTarget, 1, 100, { vm.manualTarget = it }, unit = "%")
            }
        }
    }
    if (valid) {
        item { Verdict(att!!, tot!!, vm.manualTarget, "Tumhara hisaab") }
        item { WhatIfCard(att!!, tot!!, vm.manualTarget) }
    } else {
        item {
            Banner(
                "Numbers adhoore hain",
                if (att != null && tot != null && att > tot) "Attend ki hui classes total se zyada nahi ho sakti." else "Attend ki aur total classes dono daalo.",
                KIcons.Info, Tone.NEUTRAL,
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.planItems(vm: KecViewModel) {
    val db = vm.db
    item {
        KCard(Modifier.fillMaxWidth()) {
            DateField("Kis din ka plan?", vm.plannerDate, { if (it != null) vm.plannerDate = it })
        }
    }
    val p = Core.plannerFor(db, vm.plannerDate)
    if (db.subjects.isEmpty() || p.rows.isEmpty()) {
        item {
            EmptyState(
                if (p.plan.holiday.isNotEmpty()) "Holiday hai" else if (!p.plan.working) "Chhutti ka din" else "Koi pending class nahi",
                if (p.plan.holiday.isNotEmpty()) p.plan.holiday else "Is din koi unmarked class nahi hai — ya timetable khaali hai.",
            )
        }
        return
    }
    item {
        val tone = if (p.allSafe) Tone.OK else Tone.BAD
        Banner(
            if (p.allSafe) "Is din ki saari classes skip kar sakte ho" else "Poora din skip karna risky hai",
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
            Text("${plural(r.n, "class", "classes")} · abhi ${Core.fmtPct(r.before)} (target ${r.target}%)", style = MaterialTheme.typography.bodySmall, color = ink.ink3)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Miss → ${Core.fmtPct(r.afterMiss)}", style = MaterialTheme.typography.bodyMedium, color = if (r.ok) ink.ok else ink.bad)
                Text("Attend → ${Core.fmtPct(r.afterAttend)}", style = MaterialTheme.typography.bodyMedium, color = ink.ink2)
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
    val tone = adviceTone(a)
    KCard(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp), accent = toneColor(tone)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Ring(pct, target, 104.dp, 10.dp, caption = "$att/$tot", numberSize = 22)
            Column(Modifier.weight(1f)) {
                Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.ink3)
                when (a.state) {
                    AdviceState.SAFE -> {
                        Text("${a.bunk}", style = MaterialTheme.typography.displaySmall, color = c.ok)
                        Text(if (a.bunk == 1) "class safely chhod sakte ho" else "classes safely chhod sakte ho", style = MaterialTheme.typography.bodyMedium, color = c.ink2)
                    }
                    AdviceState.LOW -> if (a.need != null) {
                        Text("${a.need}", style = MaterialTheme.typography.displaySmall, color = c.bad)
                        Text("lagataar classes attend karo ${target}% ke liye", style = MaterialTheme.typography.bodyMedium, color = c.ink2)
                    } else {
                        Text("100% target ab recover nahi ho sakta", style = MaterialTheme.typography.titleSmall, color = c.bad)
                    }
                    else -> Text(adviceText(a), style = MaterialTheme.typography.titleSmall, color = toneColor(tone))
                }
            }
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
        SectionTitle("Agar aisa ho toh…")
        RowField("Aage attend karun", null) { Stepper(attend, 0, 500, { attend = it }) }
        RowField("Aage miss karun", null) { Stepper(miss, 0, 500, { miss = it }) }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Tab attendance", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.ink2)
            Text(Core.fmtPct(pct), style = MaterialTheme.typography.titleLarge, color = if (pct == null) c.ink3 else if (ok) c.ok else c.bad)
        }
    }
}

@Composable
fun ProjectionCard(vm: KecViewModel, sid: String?, today: LocalDate, target: Int) {
    val c = KecTheme.c
    val proj = Core.projection(vm.db, sid, today, target)
    KCard(Modifier.fillMaxWidth()) {
        SectionTitle("Semester end tak")
        if (proj == null) {
            Text("More → Semester dates mein end date daalo; phir yahan dikhega ki baaki classes mein kitni chhod sakte ho.", style = MaterialTheme.typography.bodyMedium, color = c.ink2)
        } else if (proj.rem == 0) {
            Text("Timetable ke hisaab se koi class baaki nahi.", style = MaterialTheme.typography.bodyMedium, color = c.ink2)
        } else {
            Text("${proj.rem} classes baaki", style = MaterialTheme.typography.titleMedium, color = c.ink)
            Spacer(Modifier.height(6.dp))
            Text("Sab attend → ${Core.fmtPct(proj.finalIfAll)}", style = MaterialTheme.typography.bodyMedium, color = c.ok)
            Text("Koi nahi → ${Core.fmtPct(proj.finalIfNone)}", style = MaterialTheme.typography.bodyMedium, color = c.bad)
            Spacer(Modifier.height(6.dp))
            Text(
                if (proj.reachable) "${target}% ke liye ${proj.mustAttend} attend karni hongi, ${proj.canMiss} chhod sakte ho." else "Ab sab attend karke bhi ${target}% nahi ban sakta.",
                style = MaterialTheme.typography.bodySmall, color = c.ink2,
            )
        }
    }
}

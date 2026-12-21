package com.iamhk10.kec.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iamhk10.kec.ConfirmRequest
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.Sheet
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.core.Gpa
import com.iamhk10.kec.core.GpaCourse
import com.iamhk10.kec.core.GpaSem
import com.iamhk10.kec.ui.components.*
import com.iamhk10.kec.ui.plural
import com.iamhk10.kec.ui.theme.KecTheme

@Composable
private fun gpaColor(v: Double?, max: Double): androidx.compose.ui.graphics.Color {
    val c = KecTheme.c
    val f = if (v == null) 0.0 else v / max
    return when { v == null -> c.ink3; f >= 0.75 -> c.ok; f >= 0.55 -> c.warn; else -> c.bad }
}

// ====================================================================== screen

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GpaScreen(vm: KecViewModel) {
    val db = vm.db
    val s = db.settings
    val c = KecTheme.c
    val scale = Gpa.scale(s.gradeScale)
    val cgpa = remember(db.gpa) { Gpa.cgpa(db.gpa) }
    val credits = remember(db.gpa) { Gpa.totalCredits(db.gpa) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenHeader(vm, "Grades", "SGPA & CGPA") }

        item { CgpaHero(cgpa, credits, db.gpa.size, scale.max, s.pctFactor) }

        if (db.gpa.isEmpty()) {
            item {
                Box(Modifier.padding(horizontal = 20.dp)) {
                    EmptyState("No semesters yet", "Add a semester, enter each subject's credits and grade, and KEC works out your SGPA and CGPA.") {
                        KButton("Add semester", { addSemester(vm) }, kind = BtnKind.PRIMARY, icon = KIcons.Plus)
                    }
                }
            }
        } else {
            item { Box(Modifier.padding(horizontal = 20.dp)) { SectionTitle("Semesters") } }
            itemsIndexed(db.gpa, key = { _, g -> g.id }) { i, g ->
                Box(Modifier.padding(horizontal = 20.dp).staggerIn(i)) { SemesterCard(vm, g, scale.max) }
            }
            item {
                Box(Modifier.padding(horizontal = 20.dp)) {
                    KButton("Add semester", { addSemester(vm) }, Modifier.fillMaxWidth(), BtnKind.OUTLINE, KIcons.Plus)
                }
            }
        }

        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                SectionTitle("Grading scale")
                KCard(Modifier.fillMaxWidth()) {
                    Text("Pick the scale your university uses. Courses you already entered keep their points.", style = MaterialTheme.typography.bodySmall, color = c.ink3)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Gpa.SCALES.forEach { sc -> PickPill(sc.name, sc.id == s.gradeScale, { vm.setSettings { it.copy(gradeScale = sc.id) } }) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("PERCENTAGE = CGPA \u00d7", style = MaterialTheme.typography.labelSmall, color = c.ink2)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(9.5, 10.0, 9.0, 9.25).forEach { f ->
                            PickPill(Gpa.fmt(f, if (f == 9.25) 2 else if (f == 9.5) 1 else 0), s.pctFactor == f, { vm.setSettings { it.copy(pctFactor = f) } })
                        }
                    }
                }
            }
        }

        if (cgpa != null) item { Box(Modifier.padding(horizontal = 20.dp)) { PlannerCard(cgpa, credits, scale.max) } }
    }
}

private fun addSemester(vm: KecViewModel) {
    val g = GpaSem(Core.uid(), "Semester ${vm.db.gpa.size + 1}")
    vm.editGpa { it + g }
    vm.sheet = Sheet.GpaSemester(g.id)
}

@Composable
private fun CgpaHero(cgpa: Double?, credits: Double, sems: Int, max: Double, factor: Double) {
    val c = KecTheme.c
    val shape = RoundedCornerShape(28.dp)
    val shown = animatedFloat((cgpa ?: 0.0).toFloat(), 900)
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(shape).background(c.hero)
            .then(if (c.dark) Modifier.border(1.dp, c.line, shape) else Modifier).padding(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.width(18.dp).height(2.dp).background(c.gold))
            Text("CUMULATIVE GPA", style = MaterialTheme.typography.labelSmall, color = c.heroDim)
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (cgpa == null) "\u2014" else Gpa.fmt(shown.toDouble()),
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 56.sp, lineHeight = 62.sp), color = c.heroFg,
            )
            Text("/ ${Gpa.fmt(max, if (max == Math.floor(max)) 0 else 1)}", style = MaterialTheme.typography.titleMedium, color = c.heroDim, modifier = Modifier.padding(bottom = 10.dp))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.heroSoft).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            HeroCell(if (cgpa == null) "\u2014" else Gpa.fmt(Gpa.percent(cgpa, factor), 1) + "%", "approx. percent", Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(28.dp).background(c.heroFg.copy(alpha = 0.18f)))
            HeroCell(Gpa.fmtCredits(credits), "credits", Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(28.dp).background(c.heroFg.copy(alpha = 0.18f)))
            HeroCell("$sems", if (sems == 1) "semester" else "semesters", Modifier.weight(1f))
        }
    }
}

@Composable
private fun HeroCell(value: String, label: String, modifier: Modifier) {
    val c = KecTheme.c
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp), color = c.heroFg, maxLines = 1)
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = c.heroDim, maxLines = 1)
    }
}

@Composable
private fun SemesterCard(vm: KecViewModel, g: GpaSem, max: Double) {
    val c = KecTheme.c
    val sg = Gpa.sgpa(g)
    val cr = Gpa.credits(g)
    val col = gpaColor(sg, max)
    KCard(Modifier.fillMaxWidth().bounceClick { vm.sheet = Sheet.GpaSemester(g.id) }, padding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(g.name, style = MaterialTheme.typography.titleMedium, color = c.ink, maxLines = 1)
                Text(
                    (if (g.courses.isEmpty()) (if (g.quickSgpa != null) "Quick entry" else "Empty") else plural(g.courses.size, "course")) + " \u00b7 ${Gpa.fmtCredits(cr)} credits",
                    style = MaterialTheme.typography.bodySmall, color = c.ink3,
                )
                if (sg != null) ProgressBar(sg / max * 100.0, 75, col, Modifier.padding(top = 6.dp))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Gpa.fmt(sg), style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp), color = col)
                Text("SGPA", style = MaterialTheme.typography.labelSmall, color = c.ink3)
            }
        }
    }
}

@Composable
private fun PlannerCard(cgpa: Double, credits: Double, max: Double) {
    val c = KecTheme.c
    var target by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("22") }
    val t = target.toDoubleOrNull()
    val n = next.toDoubleOrNull()
    val need = if (t != null && n != null) Gpa.neededSgpa(cgpa, credits, n, t) else null
    Column {
        SectionTitle("Target planner")
        KCard(Modifier.fillMaxWidth()) {
            Text("What SGPA do you need next semester to reach your target CGPA?", style = MaterialTheme.typography.bodySmall, color = c.ink3)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KTextField(target, { target = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) }, "Target CGPA", Modifier.weight(1f), placeholder = "e.g. 8.5", keyboardType = KeyboardType.Decimal)
                KTextField(next, { next = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) }, "Next sem credits", Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
            }
            if (need != null) {
                Spacer(Modifier.height(12.dp))
                val ok = need <= max
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (need <= 0) "Already safe \u2014 even a poor semester keeps you above ${Gpa.fmt(t)}" else if (ok) "You need an SGPA of" else "Not reachable in one semester \u2014 you would need",
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.ink2,
                    )
                    if (need > 0) Text(Gpa.fmt(need), style = MaterialTheme.typography.titleLarge, color = if (ok) c.ok else c.bad, modifier = Modifier.pulse(!ok))
                }
            }
        }
    }
}

// ====================================================================== semester editor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GpaSemesterSheet(vm: KecViewModel, id: String, dismiss: () -> Unit) {
    val g = vm.db.gpa.firstOrNull { it.id == id }
    if (g == null) { dismiss(); return }
    val c = KecTheme.c
    val scale = Gpa.scale(vm.db.settings.gradeScale)
    val sg = Gpa.sgpa(g)
    fun edit(fn: (GpaSem) -> GpaSem) = vm.editGpa { list -> list.map { if (it.id == id) fn(it) else it } }
    fun editCourse(cid: String, fn: (GpaCourse) -> GpaCourse) = edit { s -> s.copy(courses = s.courses.map { if (it.id == cid) fn(it) else it }) }

    KSheet(g.name, dismiss, footer = { close ->
        KButton("Delete", {
            vm.ask(ConfirmRequest("Delete ${g.name}?", "Its courses and grades will be removed from the calculator.", "Delete", true) {
                vm.editGpa { l -> l.filter { it.id != id } }; close()
            })
        }, Modifier.weight(1f), BtnKind.DANGER_OUTLINE)
        KButton("Done", close, Modifier.weight(1f), BtnKind.PRIMARY)
    }) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.hero).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("SGPA", style = MaterialTheme.typography.labelSmall, color = c.heroDim)
                Text(Gpa.fmt(sg), style = MaterialTheme.typography.displaySmall, color = c.heroFg)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${Gpa.fmtCredits(Gpa.credits(g))} credits", style = MaterialTheme.typography.titleSmall, color = c.heroFg)
                Text(scale.name.substringBefore(" \u00b7"), style = MaterialTheme.typography.bodySmall, color = c.heroDim)
            }
        }
        KTextField(g.name, { v -> edit { it.copy(name = v.take(40)) } }, "Semester name")

        if (g.courses.isEmpty() && g.quickSgpa != null) {
            Text("QUICK ENTRY", style = MaterialTheme.typography.labelSmall, color = c.ink2)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                var a by remember(g.id) { mutableStateOf(Gpa.fmt(g.quickSgpa)) }
                var b by remember(g.id) { mutableStateOf(g.quickCredits?.let { Gpa.fmtCredits(it) } ?: "") }
                KTextField(a, { v -> a = v.filter { ch -> ch.isDigit() || ch == '.' }.take(5); a.toDoubleOrNull()?.let { x -> edit { it.copy(quickSgpa = x.coerceIn(0.0, scale.max)) } } }, "SGPA", Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                KTextField(b, { v -> b = v.filter { ch -> ch.isDigit() || ch == '.' }.take(5); edit { it.copy(quickCredits = b.toDoubleOrNull()) } }, "Total credits", Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
            }
            KButton("Enter courses instead", { edit { it.copy(quickSgpa = null, quickCredits = null, courses = listOf(GpaCourse(Core.uid(), "", 3.0))) } }, Modifier.fillMaxWidth(), BtnKind.GHOST, small = true)
        } else {
            g.courses.forEachIndexed { i, course ->
                CourseCard(i, course, scale, { fn -> editCourse(course.id, fn) }, { edit { s -> s.copy(courses = s.courses.filter { it.id != course.id }) } })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KButton("Add course", { edit { it.copy(courses = it.courses + GpaCourse(Core.uid(), "", 3.0)) } }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.Plus, small = true)
                if (g.courses.isEmpty()) KButton("I only know my SGPA", { edit { it.copy(quickSgpa = 0.0, quickCredits = 20.0) } }, Modifier.weight(1.4f), BtnKind.GHOST, small = true)
            }
            if (g.courses.isNotEmpty()) Text("Courses without a grade are ignored in the SGPA. A failed course (0 points) still counts its credits.", style = MaterialTheme.typography.bodySmall, color = c.ink3)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CourseCard(index: Int, course: GpaCourse, scale: Gpa.Scale, edit: ((GpaCourse) -> GpaCourse) -> Unit, remove: () -> Unit) {
    val c = KecTheme.c
    var name by remember(course.id) { mutableStateOf(course.name) }
    var cr by remember(course.id) { mutableStateOf(Gpa.fmtCredits(course.credits)) }
    var gp by remember(course.id) { mutableStateOf(if (course.graded) Gpa.fmt(course.gp, 1).removeSuffix(".0") else "") }
    KCard(Modifier.fillMaxWidth(), inset = true, padding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KTextField(name, { v -> name = v.take(60); edit { it.copy(name = name) } }, "Course ${index + 1}", Modifier.weight(1f), placeholder = "Subject name")
            KTextField(cr, { v -> cr = v.filter { ch -> ch.isDigit() || ch == '.' }.take(4); edit { it.copy(credits = cr.toDoubleOrNull() ?: 0.0) } }, "Credits", Modifier.width(92.dp), keyboardType = KeyboardType.Decimal)
            KIconButton(KIcons.Trash, "Remove course", remove, tint = c.bad, size = 38.dp)
        }
        Spacer(Modifier.height(10.dp))
        if (scale.grades.isEmpty()) {
            KTextField(gp, { v ->
                gp = v.filter { ch -> ch.isDigit() || ch == '.' }.take(5)
                val x = gp.toDoubleOrNull()
                edit { it.copy(gp = x ?: 0.0, graded = x != null, grade = "") }
            }, "Grade points", Modifier.fillMaxWidth(), placeholder = "e.g. 8.5", keyboardType = KeyboardType.Decimal)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                scale.grades.forEach { opt ->
                    val on = course.graded && course.grade == opt.label
                    PickPill(opt.label, on, { edit { if (on) it.copy(graded = false, grade = "", gp = 0.0) else it.copy(graded = true, grade = opt.label, gp = opt.points) } })
                }
            }
            if (course.graded) Text("${Gpa.fmt(course.gp, 1)} grade points", style = MaterialTheme.typography.bodySmall, color = c.ink3, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

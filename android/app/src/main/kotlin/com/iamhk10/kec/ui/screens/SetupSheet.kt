package com.iamhk10.kec.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.core.Branches
import com.iamhk10.kec.core.Template
import com.iamhk10.kec.ui.components.*
import com.iamhk10.kec.ui.plural
import com.iamhk10.kec.ui.theme.KecTheme

/** Choose course level, branch and semester; matching ready-made timetables are offered to load. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupSheet(vm: KecViewModel, dismiss: () -> Unit) {
    val s = vm.db.settings
    val c = KecTheme.c
    val level = s.level.ifEmpty { "engg" }
    val lv = Branches.level(level) ?: Branches.LEVELS.first()
    val inList = lv.branches.any { it.equals(s.branch, true) }
    val found = vm.templatesFor(s.level, s.branch)

    KSheet("Course & branch", dismiss, footer = { close -> KButton("Done", close, Modifier.weight(1f), BtnKind.PRIMARY) }) {
        Text("Pick what you study. If a ready timetable exists for your branch you can load it in one tap \u2014 you can edit everything afterwards.", style = MaterialTheme.typography.bodySmall, color = c.ink3)

        Text("LEVEL", style = MaterialTheme.typography.labelSmall, color = c.ink2)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Branches.LEVELS.forEach { l -> PickPill(l.name, l.id == level, { vm.setSettings { it.copy(level = l.id) } }) }
        }
        Text(lv.hint, style = MaterialTheme.typography.bodySmall, color = c.ink3)

        if (lv.branches.isNotEmpty()) {
            Text(if (level == "iti") "TRADE" else "BRANCH", style = MaterialTheme.typography.labelSmall, color = c.ink2)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                lv.branches.forEach { b -> PickPill(b, s.branch.equals(b, true), { vm.setSettings { it.copy(branch = b, level = level) } }) }
            }
        }
        KTextField(
            if (inList) "" else s.branch, { v -> vm.setSettings { it.copy(branch = v.take(40), level = level) } },
            if (lv.branches.isEmpty()) "Course / branch" else "Not in the list? Type it here", placeholder = "e.g. Marine Engineering",
        )

        val maxSem = lv.maxSem
        RowField("Semester / year", "Which one are you in now?") {
            Stepper(s.semester.toIntOrNull()?.coerceIn(1, maxSem) ?: 1, 1, maxSem, { v -> vm.setSettings { it.copy(semester = v.toString()) } })
        }
        KTextField(s.college, { v -> vm.setSettings { it.copy(college = v.take(80)) } }, "College / institute")

        Text("READY TIMETABLES", style = MaterialTheme.typography.labelSmall, color = c.ink2)
        when {
            s.branch.isBlank() -> Text("Choose your branch to see the timetables available for it.", style = MaterialTheme.typography.bodyMedium, color = c.ink3)
            found.isEmpty() -> Banner("No ready timetable for ${s.branch} yet", "Build your own in the Timetable tab \u2014 it only takes a minute. More branches are added in updates.", KIcons.Info, Tone.NEUTRAL)
            else -> found.sortedBy { if (it.semester == s.semester) 0 else 1 }.forEachIndexed { i, t -> TemplateCard(vm, t, i, dismiss) }
        }
    }
}

@Composable
private fun TemplateCard(vm: KecViewModel, t: Template, index: Int, dismiss: () -> Unit) {
    val c = KecTheme.c
    val current = vm.db.settings.templateId == t.id
    KCard(Modifier.fillMaxWidth().staggerIn(index), inset = true, padding = androidx.compose.foundation.layout.PaddingValues(14.dp), accent = if (current) c.ok else null) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(KIcons.Table, null, Modifier.size(24.dp), tint = c.acc)
            Column(Modifier.weight(1f)) {
                Text(t.title, style = MaterialTheme.typography.titleSmall, color = c.ink)
                Text(plural(t.subjects.size, "subject") + " \u00b7 " + plural(t.classCount, "class", "classes") + " a week", style = MaterialTheme.typography.bodySmall, color = c.ink3)
            }
            if (current) KChip("Loaded", Tone.OK)
        }
        if (t.note.isNotEmpty()) Text(t.note, style = MaterialTheme.typography.bodySmall, color = c.ink2, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(10.dp))
        KButton(if (current) "Load again" else "Load this timetable", { vm.applyTemplate(t) }, Modifier.fillMaxWidth(), BtnKind.PRIMARY, KIcons.Download, small = true)
    }
}

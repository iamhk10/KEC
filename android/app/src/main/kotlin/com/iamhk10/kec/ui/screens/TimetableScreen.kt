package com.iamhk10.kec.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iamhk10.kec.ConfirmRequest
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.Sheet
import com.iamhk10.kec.Tab
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.core.Entry
import com.iamhk10.kec.ui.components.*
import com.iamhk10.kec.ui.parseColor
import com.iamhk10.kec.ui.plural
import com.iamhk10.kec.ui.theme.KecTheme

@Composable
fun TimetableScreen(vm: KecViewModel) {
    val db = vm.db
    val c = KecTheme.c
    val h24 = db.settings.h24
    // Monday..Saturday first, Sunday last
    val days = db.settings.days.sortedBy { if (it == 0) 7 else it }.ifEmpty { listOf(1, 2, 3, 4, 5, 6) }
    val day = if (vm.ttDay in days) vm.ttDay else days.first()
    val entries = db.timetable[day].orEmpty().sortedBy { it.start }
    val counts = days.associateWith { db.timetable[it].orEmpty().size }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(vm, "Timetable", "Hafte ka naksha")
        if (db.subjects.isEmpty()) {
            EmptyState(
                "Pehle subjects chahiye",
                "Timetable mein class daalne se pehle subjects add karo.",
                Modifier.padding(horizontal = 20.dp),
            ) {
                KButton("Subject add karo", { vm.tab = Tab.STATS; vm.sheet = Sheet.SubjectEdit(null) }, kind = BtnKind.PRIMARY, icon = KIcons.Plus)
            }
            return@Column
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                DayTabs(days, day, { vm.ttDay = it }, counts)
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(Core.DAY_NAMES[day], style = MaterialTheme.typography.headlineSmall, color = c.ink)
                        Text(
                            if (entries.isEmpty()) "Is din koi class nahi" else plural(entries.sumOf { Core.weight(it.w) }, "class", "classes") + " · " + plural(entries.size, "slot"),
                            style = MaterialTheme.typography.bodySmall, color = c.ink3,
                        )
                    }
                    KButton("Add", { vm.sheet = Sheet.EntryEdit(day, null) }, kind = BtnKind.PRIMARY, icon = KIcons.Plus, small = true)
                }
            }
            if (entries.isEmpty()) {
                item {
                    KCard(Modifier.fillMaxWidth()) {
                        Text("Khaali din", style = MaterialTheme.typography.titleMedium, color = c.ink)
                        Text("“Add” dabake pehli class daalo, ya kisi aur din ki copy karo.", style = MaterialTheme.typography.bodyMedium, color = c.ink2)
                    }
                }
            } else {
                val lunch = db.settings.lunch
                val lunchAt = if (lunch.on) entries.indexOfFirst { it.start >= lunch.start }.let { if (it < 0) entries.size else it } else -1
                entries.forEachIndexed { i, e ->
                    if (i == lunchAt) item(key = "lunch") { LunchRow(lunch.start, lunch.end, h24) }
                    item(key = e.id) { EntryRow(vm, day, e) }
                }
                if (lunchAt == entries.size) item(key = "lunch") { LunchRow(lunch.start, lunch.end, h24) }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KButton("Copy day", { vm.sheet = Sheet.CopyDay(day) }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.Copy, small = true, enabled = entries.isNotEmpty())
                    KButton("Clear day", {
                        vm.ask(ConfirmRequest("${Core.DAY_NAMES[day]} saaf karein?", "Is din ke saare timetable slots hat jayenge. Purani attendance marks safe rahengi.", "Clear", true) {
                            vm.edit { Core.clearDay(it, day) }
                            vm.toastUndo("${Core.DAY_NAMES[day]} saaf ho gaya")
                        })
                    }, Modifier.weight(1f), BtnKind.DANGER_OUTLINE, KIcons.Trash, small = true, enabled = entries.isNotEmpty())
                }
            }
            item { TimingCard(vm) }
        }
    }
}

@Composable
private fun EntryRow(vm: KecViewModel, day: Int, e: Entry) {
    val c = KecTheme.c
    val db = vm.db
    val s = db.subject(e.sid)
    val col = s?.let { parseColor(it.color) } ?: c.ink3
    val h24 = db.settings.h24
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(shape).background(c.surface).border(1.dp, c.line, shape)
            .bounceClick { vm.sheet = Sheet.EntryEdit(day, e.id) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(6.dp).fillMaxHeight().background(col))
        Column(Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp).width(74.dp)) {
            Text(Core.fmtTime(e.start, h24), style = MaterialTheme.typography.titleSmall, color = c.ink)
            Text(Core.fmtTime(e.end, h24), style = MaterialTheme.typography.bodySmall, color = c.ink3)
        }
        Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
            Text(s?.name ?: "(hata hua subject)", style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(s?.code?.ifEmpty { null }, e.room.ifEmpty { null }?.let { "Room $it" }).joinToString(" · ")
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (e.w > 1) KChip("×${e.w}", Tone.ACC, modifier = Modifier.padding(end = 6.dp))
        Icon(KIcons.Edit, null, Modifier.padding(end = 14.dp).size(18.dp), tint = c.ink3)
    }
}

@Composable
private fun LunchRow(start: Int, end: Int, h24: Boolean) {
    val c = KecTheme.c
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f).height(1.dp).dashedTop(c.line2))
        Icon(KIcons.Lunch, null, Modifier.size(16.dp), tint = c.ink3)
        Text("Lunch · " + Core.fmtTime(start, h24) + " – " + Core.fmtTime(end, h24), style = MaterialTheme.typography.bodySmall, color = c.ink3)
        Box(Modifier.weight(1f).height(1.dp).dashedTop(c.line2))
    }
}

@Composable
private fun TimingCard(vm: KecViewModel) {
    val s = vm.db.settings
    val c = KecTheme.c
    KCard(Modifier.fillMaxWidth()) {
        Text("TIMING", style = MaterialTheme.typography.labelSmall, color = c.ink2)
        Spacer(Modifier.height(4.dp))
        SwitchRow("Lunch break", "Class suggest karte waqt lunch skip hota hai", s.lunch.on) { on ->
            vm.setSettings { it.copy(lunch = it.lunch.copy(on = on)) }
        }
        if (s.lunch.on) {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeField("Shuru", s.lunch.start, s.h24, { v -> vm.setSettings { it.copy(lunch = it.lunch.copy(start = v, end = maxOf(it.lunch.end, v + 5))) } }, Modifier.weight(1f))
                TimeField("Khatam", s.lunch.end, s.h24, { v -> vm.setSettings { it.copy(lunch = it.lunch.copy(end = maxOf(v, it.lunch.start + 5))) } }, Modifier.weight(1f))
            }
        }
        RowField("Period ki length", "Naye slot ka default (minute)") {
            Stepper(s.periodLen, 10, 240, { v -> vm.setSettings { it.copy(periodLen = v) } }, step = 5, unit = "min")
        }
    }
}

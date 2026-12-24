package com.iamhk10.kec.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import com.iamhk10.kec.core.Bio
import com.iamhk10.kec.core.SubjectKind
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.focus.onFocusChanged
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.Sheet
import com.iamhk10.kec.Tab
import com.iamhk10.kec.CalcMode
import com.iamhk10.kec.core.AdviceState
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.core.DayStatus
import com.iamhk10.kec.core.ItemKind
import com.iamhk10.kec.core.PlanItem
import com.iamhk10.kec.core.Stat
import com.iamhk10.kec.core.Status
import com.iamhk10.kec.core.Subject
import com.iamhk10.kec.ui.adviceText
import com.iamhk10.kec.ui.adviceTone
import com.iamhk10.kec.ui.components.*
import com.iamhk10.kec.ui.dateLong
import com.iamhk10.kec.ui.greeting
import com.iamhk10.kec.ui.dateShort
import com.iamhk10.kec.ui.parseColor
import com.iamhk10.kec.ui.plural
import com.iamhk10.kec.ui.theme.KecTheme
import com.iamhk10.kec.core.ThemeMode
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max

private const val RANGE = 400

fun markItem(vm: KecViewModel, date: LocalDate, item: PlanItem, st: Status?) {
    vm.guardFirstMark { vm.commit(Core.setStatus(vm.db, date, item, st)) }
}

// ====================================================================== screen

@Composable
fun TodayScreen(vm: KecViewModel, today: LocalDate) {
    val db = vm.db
    if (db.subjects.isEmpty()) {
        Onboarding(vm)
        return
    }
    val pager = rememberPagerState(
        initialPage = (RANGE + Core.daysBetween(today, vm.date)).coerceIn(0, 2 * RANGE),
        pageCount = { 2 * RANGE + 1 },
    )

    // date chosen elsewhere (ribbon, picker, calendar) -> pager
    LaunchedEffect(vm.date, today) {
        val target = (RANGE + Core.daysBetween(today, vm.date)).coerceIn(0, 2 * RANGE)
        if (pager.currentPage != target) {
            if (abs(pager.currentPage - target) > 3) pager.scrollToPage(target) else pager.animateScrollToPage(target)
        }
    }
    // pager swiped -> date
    LaunchedEffect(pager, today) {
        snapshotFlow { pager.settledPage }.collect { p ->
            val d = today.plusDays((p - RANGE).toLong())
            if (d != vm.date) vm.date = d
        }
    }

    Column(Modifier.fillMaxSize()) {
        Hero(vm, today)
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f),
            beyondViewportPageCount = 0,
            key = { it },
        ) { page ->
            DayPage(vm, today.plusDays((page - RANGE).toLong()), today)
        }
    }
}

// ====================================================================== hero

@Composable
private fun Hero(vm: KecViewModel, today: LocalDate) {
    val c = KecTheme.c
    val db = vm.db
    val sum = remember(db) { Core.summary(db) }
    val d = vm.date
    val plan = remember(db, d) { Core.dayPlan(db, d) }
    val o = sum.overall
    val title = when (Core.daysBetween(today, d)) {
        0 -> "Today"
        1 -> "Tomorrow"
        -1 -> "Yesterday"
        else -> Core.DAY_NAMES[Core.dow(d)]
    }
    val name = db.settings.nick.trim().ifEmpty { db.settings.name.trim().substringBefore(' ') }
    val hello = greeting(java.time.LocalTime.now().hour) + if (name.isNotEmpty()) ", $name" else ""
    val shape = RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp)

    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.hero)
            .then(if (c.dark) Modifier.border(1.dp, c.line, shape) else Modifier)
            .statusBarsPadding().padding(top = 10.dp, bottom = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.padding(end = 12.dp).bounceClick { vm.sheet = Sheet.Profile }) {
                Avatar(vm.photo, db.settings.nick.ifBlank { db.settings.name }, 46.dp)
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.width(18.dp).height(2.dp).background(c.gold))
                    Text(hello.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.heroDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(title, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp, lineHeight = 42.sp), color = c.heroFg)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(dateLong(d), style = MaterialTheme.typography.bodySmall, color = c.heroDim, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                    AnimatedVisibility(d != today, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                        Row(
                            Modifier.clip(CircleShape).background(c.gold).bounceClick { vm.date = today }.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(KIcons.Today, null, Modifier.size(13.dp), tint = Color(0xFF1B1B1B))
                            Text("Today", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), color = Color(0xFF1B1B1B))
                        }
                    }
                }
            }
            HubButton(vm, c.heroFg)
        }
        Spacer(Modifier.height(6.dp))
        DateRibbon(vm, today)
    }
}

@Composable
private fun HeroStat(value: String, label: String, modifier: Modifier) {
    val c = KecTheme.c
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp), color = c.heroFg, maxLines = 1)
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = c.heroDim, maxLines = 1)
    }
}

@Composable
private fun HeroDivider() {
    Box(Modifier.width(1.dp).height(28.dp).background(KecTheme.c.heroFg.copy(alpha = 0.18f)))
}

// ====================================================================== date ribbon

@Composable
private fun DateRibbon(vm: KecViewModel, today: LocalDate) {
    val db = vm.db
    val sel = vm.date
    val idx = RANGE + Core.daysBetween(today, sel)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = max(0, RANGE + Core.daysBetween(today, sel) - 2))
    LaunchedEffect(sel) {
        val first = state.firstVisibleItemIndex
        val target = max(0, idx - 2)
        if (abs(first - target) > 12) state.scrollToItem(target) else state.animateScrollToItem(target)
    }
    LazyRow(
        state = state,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(2 * RANGE + 1, key = { it }) { i ->
            val d = today.plusDays((i - RANGE).toLong())
            DayPill(
                date = d, selected = d == sel, isToday = d == today, status = Core.dayStatus(db, d),
                working = Core.isWorking(db, d), onClick = { vm.date = d },
            )
        }
    }
}

@Composable
private fun DayPill(date: LocalDate, selected: Boolean, isToday: Boolean, status: DayStatus?, working: Boolean, onClick: () -> Unit) {
    val c = KecTheme.c
    val sunday = Core.isSunday(date)
    val onSel = if (c.dark) c.bg else c.heroTop
    val bg by animateColorAsState(if (selected) c.heroFg else Color.Transparent, animSpec(220), label = "pill-bg")
    val fg by animateColorAsState(if (selected) onSel else c.heroFg, animSpec(220), label = "pill-fg")
    val shape = RoundedCornerShape(18.dp)
    val dot = when {
        sunday -> Color.Transparent
        status == DayStatus.FULL -> c.ok
        status == DayStatus.PART -> c.warn
        status == DayStatus.NONE -> c.bad
        status == DayStatus.HOLIDAY -> c.duty
        status == DayStatus.CANCELLED || status == DayStatus.NOTE -> c.heroDim
        else -> Color.Transparent
    }
    val dim = if (working || selected) 1f else 0.55f
    Column(
        Modifier.width(48.dp).height(68.dp).clip(shape).background(bg)
            .then(if (isToday && !selected) Modifier.border(1.5.dp, c.heroFg.copy(alpha = 0.5f), shape) else Modifier)
            .bounceClick(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(Core.DAY_SHORT[Core.dow(date)].uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = fg.copy(alpha = 0.75f * dim))
        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), color = fg.copy(alpha = dim))
        Box(
            Modifier.padding(top = 4.dp).size(6.dp).clip(CircleShape).background(dot)
                .then(if (sunday) Modifier.border(1.dp, fg.copy(alpha = 0.4f), CircleShape) else Modifier),
        )
    }
}

// ====================================================================== one day

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayPage(vm: KecViewModel, date: LocalDate, today: LocalDate) {
    val c = KecTheme.c
    val db = vm.db
    val plan = remember(db, date) { Core.dayPlan(db, date) }
    val sum = remember(db) { Core.summary(db) }
    val isFuture = date.isAfter(today)
    val h24 = db.settings.h24
    val lunch = db.settings.lunch

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (plan.sunday) {
            item(key = "sunday") { SundayCard(db, date) }
            return@LazyColumn
        }

        if (vm.needsBackupNudge() && date == today) {
            item(key = "nudge") {
                Banner(
                    "Back up your data", "Everything is stored only on this phone. Export a backup so you can restore it later.", KIcons.Download, Tone.ACC,
                    trailing = {
                        KButton("Back up", { vm.tab = Tab.MORE }, small = true, kind = BtnKind.TONAL)
                        KIconButton(KIcons.X, "Dismiss", { vm.nudgeDismissed = true }, size = 36.dp)
                    },
                )
            }
        }

        if (plan.holiday.isEmpty() && plan.items.isNotEmpty()) item(key = "carousel") { ClassCarousel(vm, date, today, plan.items, isFuture) }

        if (plan.holiday.isNotEmpty()) {
            item(key = "holiday") { HolidayCard(vm, date, plan.holiday) }
        } else if (plan.items.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    if (plan.working) "No classes today" else "Day off",
                    if (plan.working) "This day's timetable is empty. Add classes in the Timetable tab, or log an extra class."
                    else "This weekday is switched off in your settings. If a class did happen, you can still log it as an extra class.",
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KButton("Extra class", { vm.sheet = Sheet.Extra(date) }, icon = KIcons.Plus)
                        if (plan.working) KButton("Timetable", { vm.ttDay = Core.dow(date); vm.tab = Tab.TIMETABLE }, kind = BtnKind.GHOST)
                    }
                }
            }
        } else {
            item(key = "progress") { ProgressStrip(plan.items, isFuture) }
        }

        if (plan.working && plan.holiday.isEmpty()) item(key = "bio") { BioCard(vm, date, isFuture) }

        if (vm.db.settings.hostel) item(key = "mess") { MessTodayCard(vm, date) }

        item(key = "insights") { InsightsRow(vm, date, today) }

        if (plan.items.isNotEmpty()) {
            val lunchIdx = if (lunch.on && plan.working) plan.items.indexOfFirst { (it.start ?: -1) >= lunch.start }.takeIf { it >= 0 } else null
            itemsIndexed(plan.items, key = { _, row -> row.key + row.kind.name }) { idx, item ->
                val showLunchBefore = idx == lunchIdx
                Column(Modifier.animateItem().staggerIn(idx)) {
                    if (showLunchBefore) LunchBand(lunch.start, lunch.end, h24)
                    ClassRow(vm, date, item, db.subject(item.sid), sum.per[item.sid], isFuture, idx == 0, idx == plan.items.lastIndex)
                }
            }
        }

        item(key = "quick") { QuickActions(vm, date, plan, isFuture) }
        item(key = "note") { NoteField(vm, date, plan.note) }
    }
}

@Composable
private fun SundayCard(db: com.iamhk10.kec.core.Db, date: LocalDate) {
    val c = KecTheme.c
    // first class of the next working day
    var next: LocalDate? = null
    for (i in 1..7) {
        val d = date.plusDays(i.toLong())
        if (Core.isWorking(db, d) && db.timetable[Core.dow(d)].orEmpty().isNotEmpty()) { next = d; break }
    }
    val first = next?.let { Core.dayPlan(db, it).items.firstOrNull() }
    val h24 = db.settings.h24
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        KCard(Modifier.fillMaxWidth(), padding = PaddingValues(24.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(72.dp).clip(CircleShape).background(c.gold.copy(alpha = 0.14f)).border(1.5.dp, c.gold.copy(alpha = 0.6f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(KIcons.Sun, null, Modifier.size(34.dp), tint = c.gold)
                }
                Spacer(Modifier.height(14.dp))
                Text("Sunday", style = MaterialTheme.typography.headlineMedium, color = c.ink)
                Text("WEEKLY HOLIDAY", style = MaterialTheme.typography.labelSmall, color = c.gold)
                Spacer(Modifier.height(10.dp))
                Text(
                    "There are no classes on Sundays, so nothing is counted and nothing can be marked or changed. Rest up.",
                    style = MaterialTheme.typography.bodyMedium, color = c.ink2, textAlign = TextAlign.Center,
                )
            }
        }
        if (next != null && first != null) {
            KCard(Modifier.fillMaxWidth(), inset = true) {
                Text("UP NEXT \u00b7 " + Core.DAY_NAMES[Core.dow(next)].uppercase(), style = MaterialTheme.typography.labelSmall, color = c.ink3)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(db.subject(first.sid)?.let { parseColor(it.color) } ?: c.ink3))
                    Column(Modifier.weight(1f)) {
                        Text(db.subject(first.sid)?.name ?: "Class", style = MaterialTheme.typography.titleMedium, color = c.ink)
                        Text(
                            com.iamhk10.kec.ui.timeRange(first.start, first.end, h24) + " \u00b7 " +
                                plural(Core.dayPlan(db, next).items.size, "class", "classes") + " that day",
                            style = MaterialTheme.typography.bodySmall, color = c.ink3,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressStrip(items: List<PlanItem>, isFuture: Boolean) {
    val c = KecTheme.c
    val total = items.size
    val marked = items.count { it.st != null }
    val present = items.count { it.st == Status.P || it.st == Status.D }
    val absent = items.count { it.st == Status.A }
    KCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (isFuture) plural(total, "class", "classes") + " scheduled"
                    else if (marked == total) "All " + plural(total, "class", "classes") + " marked"
                    else "$marked of $total marked",
                    style = MaterialTheme.typography.titleSmall, color = c.ink,
                )
                Text(
                    if (isFuture) "Marking opens on the day"
                    else if (marked == 0) "Swipe a card or tap a button"
                    else "$present present \u00b7 $absent absent" + if (marked < total) " \u00b7 ${total - marked} to go" else "",
                    style = MaterialTheme.typography.bodySmall, color = c.ink3,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            items.forEach { it ->
                val col by animateColorAsState(
                    when (it.st) { Status.P -> c.ok; Status.A -> c.bad; Status.C -> c.ink3; Status.D -> c.duty; null -> c.line2 },
                    animSpec(300), label = "seg",
                )
                Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(col))
            }
        }
    }
}

@Composable
private fun LunchBand(start: Int, end: Int, h24: Boolean) {
    val c = KecTheme.c
    Row(
        Modifier.fillMaxWidth().padding(start = 78.dp, bottom = 10.dp).clip(RoundedCornerShape(14.dp)).background(c.gold.copy(alpha = 0.10f))
            .border(1.dp, c.gold.copy(alpha = 0.35f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(KIcons.Lunch, null, Modifier.size(18.dp).bob(2.5.dp), tint = c.gold)
        Column(Modifier.weight(1f)) {
            Text("Lunch break", style = MaterialTheme.typography.titleSmall, color = c.ink2)
            Text("${end - start} min \u00b7 time to recharge", style = MaterialTheme.typography.bodySmall, color = c.ink3)
        }
        Text(com.iamhk10.kec.ui.timeRange(start, end, h24), style = MaterialTheme.typography.bodySmall, color = c.ink3)
    }
}

// ====================================================================== insights

private data class Insight(val label: String, val value: String, val sub: String, val tone: Tone, val onClick: (() -> Unit)? = null)

@Composable
private fun InsightsRow(vm: KecViewModel, date: LocalDate, today: LocalDate) {
    val db = vm.db
    val list = remember(db, date, today) {
        val sum = Core.summary(db)
        val out = ArrayList<Insight>()
        val low = db.subjects.filter { sum.per[it.id]?.advice?.state == AdviceState.LOW }.minByOrNull { sum.per[it.id]?.pct ?: 100.0 }
        if (low != null) {
            val st = sum.per.getValue(low.id)
            out.add(Insight("Needs attention", Core.fmtPct(st.pct), low.name + " \u00b7 " + adviceText(st.advice).replaceFirstChar { it.lowercase() }, Tone.BAD) { vm.sheet = Sheet.SubjectDetail(low.id) })
        }
        if (!date.isBefore(today)) {
            val p = Core.plannerFor(db, date)
            if (p.classes > 0) {
                out.add(
                    Insight(
                        if (date == today) "Skip today?" else "Skip this day?",
                        if (p.allSafe) "Safe" else "Risky",
                        if (p.allSafe) "Every subject stays above target" else "Some subjects would drop below target",
                        if (p.allSafe) Tone.OK else Tone.BAD,
                    ) { vm.plannerDate = date; vm.calcMode = CalcMode.PLAN; vm.tab = Tab.CALC },
                )
            }
        }
        val rem = Core.remaining(db, today, null)
        if (rem != null && rem > 0) out.add(Insight("Semester", rem.toString(), "classes left until " + (db.settings.semEnd?.let { dateShort(it) } ?: ""), Tone.NEUTRAL) { vm.tab = Tab.STATS; vm.statsView = com.iamhk10.kec.StatsView.INSIGHTS })
        out
    }
    if (list.isEmpty()) return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 6.dp)) {
        items(list) { it -> InsightCard(it) }
    }
}

@Composable
private fun InsightCard(i: Insight) {
    val c = KecTheme.c
    val col = toneColor(i.tone)
    KCard(
        Modifier.width(176.dp).then(if (i.onClick != null) Modifier.bounceClick(onClick = i.onClick) else Modifier),
        padding = PaddingValues(14.dp, 12.dp),
        accent = if (i.tone == Tone.NEUTRAL) null else col,
    ) {
        Text(i.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(i.value, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp), color = if (i.tone == Tone.NEUTRAL) c.ink else col, maxLines = 1)
        Text(i.sub, style = MaterialTheme.typography.bodySmall, color = c.ink2, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

// ====================================================================== class row

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ClassRow(
    vm: KecViewModel,
    date: LocalDate,
    item: PlanItem,
    subject: Subject?,
    stat: Stat?,
    isFuture: Boolean,
    first: Boolean,
    last: Boolean,
) {
    val c = KecTheme.c
    val h24 = vm.db.settings.h24
    val haptic = rememberHaptic()
    val color = subject?.let { parseColor(it.color) } ?: c.ink3
    val st = item.st

    val nodeColor by animateColorAsState(
        when (st) { Status.P -> c.ok; Status.A -> c.bad; Status.C -> c.ink3; Status.D -> c.duty; null -> c.line2 },
        animSpec(300), label = "node",
    )
    val cardBg by animateColorAsState(
        when (st) {
            Status.P -> c.ok.copy(alpha = 0.08f); Status.A -> c.bad.copy(alpha = 0.08f)
            Status.C -> c.ink3.copy(alpha = 0.10f); Status.D -> c.duty.copy(alpha = 0.09f); null -> c.surface
        },
        animSpec(300), label = "card",
    )

    val swipe by rememberUpdatedState<(Status) -> Unit> { s ->
        if (!isFuture) { haptic(true); markItem(vm, date, item, s) }
    }
    val dismiss = rememberSwipeToDismissBoxState(
        confirmValueChange = { v ->
            when (v) {
                SwipeToDismissBoxValue.StartToEnd -> swipe(Status.P)
                SwipeToDismissBoxValue.EndToStart -> swipe(Status.A)
                else -> {}
            }
            false
        },
        positionalThreshold = { it * 0.38f },
    )

    Row(
        Modifier.fillMaxWidth().drawBehind {
            val x = 58.dp.toPx() + 10.dp.toPx()
            val top = if (first) 24.dp.toPx() else 0f
            val bottom = if (last) 24.dp.toPx() else size.height
            drawLine(c.line2, Offset(x, top), Offset(x, bottom), strokeWidth = 2.dp.toPx())
            drawCircle(c.bg, 8.dp.toPx(), Offset(x, 24.dp.toPx()))
            if (st == null) drawCircle(nodeColor, 6.dp.toPx(), Offset(x, 24.dp.toPx()), style = Stroke(2.dp.toPx()))
            else drawCircle(nodeColor, 6.dp.toPx(), Offset(x, 24.dp.toPx()))
        },
    ) {
        Column(Modifier.width(58.dp).padding(top = 14.dp), horizontalAlignment = Alignment.End) {
            val s = item.start
            if (s != null) {
                val t = Core.fmtTime(s, h24).split(" ")
                Text(t[0], style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = c.ink)
                Text(
                    if (item.end != null) "→ " + Core.fmtTime(item.end, true) else t.getOrElse(1) { "" },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = c.ink3, maxLines = 1,
                )
            } else {
                Text("Extra", style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp), color = c.acc)
            }
        }
        Spacer(Modifier.width(20.dp))
        Box(Modifier.weight(1f).padding(bottom = 10.dp)) {
            SwipeToDismissBox(
                state = dismiss,
                enableDismissFromStartToEnd = !isFuture,
                enableDismissFromEndToStart = !isFuture,
                backgroundContent = {
                    val dir = dismiss.dismissDirection
                    val col = when (dir) { SwipeToDismissBoxValue.StartToEnd -> c.ok; SwipeToDismissBoxValue.EndToStart -> c.bad; else -> Color.Transparent }
                    Row(
                        Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).background(col.copy(alpha = 0.2f)).padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = if (dir == SwipeToDismissBoxValue.StartToEnd) Arrangement.Start else Arrangement.End,
                    ) {
                        if (dir != SwipeToDismissBoxValue.Settled) {
                            Icon(if (dir == SwipeToDismissBoxValue.StartToEnd) KIcons.Check else KIcons.X, null, Modifier.size(22.dp), tint = col)
                            Spacer(Modifier.width(8.dp))
                            Text(if (dir == SwipeToDismissBoxValue.StartToEnd) "Present" else "Absent", style = MaterialTheme.typography.titleSmall, color = col)
                        }
                    }
                },
            ) {
                val shape = RoundedCornerShape(22.dp)
                Column(
                    Modifier.fillMaxWidth().clip(shape).background(c.surface).background(cardBg)
                        .border(1.dp, if (st == null) c.line else nodeColor.copy(alpha = 0.35f), shape)
                        .drawBehind { drawRect(color, topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(4.dp.toPx(), size.height)) }
                        .padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                ) {
                    Text(
                        subject?.name ?: "Deleted subject",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (st == Status.C) c.ink3 else c.ink,
                        textDecoration = if (st == Status.C) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                    )
                    FlowRow(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (subject != null && subject.code.isNotEmpty()) KChip(subject.code)
                        if (item.room.isNotEmpty()) KChip(item.room)
                        if (subject?.kind == SubjectKind.LAB) KChip("Lab" + (item.w.takeIf { it > 1 }?.let { " \u00b7 $it attendance" } ?: ""), Tone.DUTY, KIcons.Flask)
                        else if (item.w == 2) KChip("Double lecture \u00b7 2", Tone.ACC, KIcons.Book)
                        else if (item.w > 2) KChip("×${item.w} classes", Tone.ACC, KIcons.Book)
                        if (item.swapped) KChip("Substitute", Tone.WARN)
                        if (item.kind == ItemKind.EXTRA) KChip("Extra", Tone.ACC)
                        if (item.orphan) KChip("Removed from timetable")
                        if (st == Status.D) KChip(if (vm.db.settings.dutyCounts) "Duty leave · present" else "Duty leave · excluded", Tone.DUTY)
                    }
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Stamp("Present", Status.P, st, !isFuture, Modifier.weight(1f)) { markItem(vm, date, item, if (st == Status.P) null else Status.P) }
                        Stamp("Absent", Status.A, st, !isFuture, Modifier.weight(1f)) { markItem(vm, date, item, if (st == Status.A) null else Status.A) }
                        Stamp("Cancel", Status.C, st, true, Modifier.weight(1f)) { markItem(vm, date, item, if (st == Status.C) null else Status.C) }
                        Box(
                            Modifier.size(42.dp).clip(RoundedCornerShape(12.dp))
                                .border(1.5.dp, if (st == Status.D) c.duty else c.line2, RoundedCornerShape(12.dp))
                                .background(if (st == Status.D) c.duty.copy(alpha = 0.15f) else Color.Transparent)
                                .bounceClick { vm.sheet = Sheet.ClassMenu(date, item) },
                            contentAlignment = Alignment.Center,
                        ) { Icon(if (st == Status.D) KIcons.Duty else KIcons.Dots, "More", Modifier.size(20.dp), tint = if (st == Status.D) c.duty else c.ink2) }
                    }
                    if (stat != null) HintLine(item, stat, isFuture)
                }
            }
        }
    }
}

@Composable
private fun HintLine(item: PlanItem, stat: Stat, isFuture: Boolean) {
    val c = KecTheme.c
    if (item.st == null && !isFuture) {
        val miss = Core.whatIf(stat.att, stat.tot, 0, item.w)
        val att = Core.whatIf(stat.att, stat.tot, item.w, 0)
        val bad = stat.att * 100 < stat.target * (stat.tot + item.w)
        Row(Modifier.padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("If you miss → ", style = MaterialTheme.typography.bodySmall, color = c.ink2)
            Text(Core.fmtPct(miss), style = MaterialTheme.typography.labelMedium, color = if (bad) c.bad else c.ok, modifier = Modifier.pulse(bad))
            Text("   ·   attend → ", style = MaterialTheme.typography.bodySmall, color = c.ink2)
            Text(Core.fmtPct(att), style = MaterialTheme.typography.labelMedium, color = c.ink)
        }
    } else if (item.st == null && isFuture) {
        Text("Upcoming \u2014 you can mark it on the day", style = MaterialTheme.typography.bodySmall, color = c.ink3, modifier = Modifier.padding(top = 9.dp))
    } else if (item.st != null) {
        Text(
            "Now " + Core.fmtPct(stat.pct) + " · " + adviceText(stat.advice).replaceFirstChar { it.lowercase() },
            style = MaterialTheme.typography.bodySmall, color = c.ink2, modifier = Modifier.padding(top = 9.dp),
        )
    }
}

@Composable
private fun Stamp(label: String, code: Status, current: Status?, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = KecTheme.c
    val haptic = rememberHaptic()
    val on = current == code
    val tone = when (code) { Status.P -> c.ok; Status.A -> c.bad; else -> c.ink2 }
    val bg by animateColorAsState(if (on) tone.copy(alpha = 0.16f) else Color.Transparent, animSpec(220), label = "stamp-bg")
    val fg by animateColorAsState(if (on) tone else c.ink2, animSpec(220), label = "stamp-fg")
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.height(42.dp).clip(shape).background(bg).border(1.5.dp, if (on) tone else c.line2, shape)
            .bounceClick(enabled) { haptic(false); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold),
            color = if (enabled) fg else fg.copy(alpha = 0.4f), maxLines = 1,
        )
    }
}

// ====================================================================== quick actions & note

@Composable
private fun QuickActions(vm: KecViewModel, date: LocalDate, plan: com.iamhk10.kec.core.DayPlan, isFuture: Boolean) {
    val haptic = rememberHaptic()
    val unmarked = plan.items.count { it.st == null }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (unmarked > 0 && plan.holiday.isEmpty() && !isFuture) {
            KButton("All present", {
                haptic(true)
                vm.guardFirstMark {
                    val (next, n) = Core.markAll(vm.db, date, Status.P)
                    vm.commit(next)
                    vm.toastUndo(plural(n, "class", "classes") + " marked present")
                }
            }, icon = KIcons.Check, kind = BtnKind.TONAL, small = true)
        }
        KButton("Extra class", { vm.sheet = Sheet.Extra(date) }, icon = KIcons.Plus, small = true)
        if (plan.holiday.isEmpty()) KButton("Holiday", { vm.sheet = Sheet.Holiday(date) }, icon = KIcons.Sun, small = true)
        KButton("Bunk planner", { vm.plannerDate = if (date.isBefore(LocalDate.now())) LocalDate.now().plusDays(1) else date; vm.calcMode = CalcMode.PLAN; vm.tab = Tab.CALC }, icon = KIcons.Calc, small = true)
    }
}

@Composable
private fun NoteField(vm: KecViewModel, date: LocalDate, note: String) {
    var text by remember(date) { mutableStateOf(note) }
    KTextField(
        value = text,
        onValueChange = { text = it.take(300); vm.silent(Core.setNote(vm.db, date, text)) },
        label = "Note for this day",
        placeholder = "Assignment, test, anything\u2026",
        singleLine = false,
        minLines = 2,
    )
}

// ====================================================================== onboarding

@Composable
private fun Onboarding(vm: KecViewModel) {
    val c = KecTheme.c
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp)).background(c.hero)
                .statusBarsPadding().padding(horizontal = 24.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            KecLogo(92.dp, Modifier.bob(3.dp))
            Spacer(Modifier.height(16.dp))
            Text("Welcome to KEC", style = MaterialTheme.typography.headlineMedium, color = c.heroFg, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(
                "A private attendance and grades register for engineering, polytechnic, ITI and IIT students. No login, no server \u2014 everything stays on your phone.",
                style = MaterialTheme.typography.bodyLarge, color = c.heroDim, textAlign = TextAlign.Center,
            )
        }
        Column(Modifier.padding(20.dp).padding(bottom = 110.dp)) {
            KCard(Modifier.fillMaxWidth()) {
                listOf(
                    "Choose your branch" to "Load a ready timetable, or build your own",
                    "Check your subjects" to "Lectures, labs, codes and your target %",
                    "Mark every day" to "Swipe a card or tap the buttons",
                    "Know your limit" to "See exactly how many classes you can skip",
                ).forEachIndexed { i, (t, s) ->
                    Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(32.dp).border(1.5.dp, c.gold, CircleShape), contentAlignment = Alignment.Center) {
                            Text("${i + 1}", style = MaterialTheme.typography.titleSmall, color = c.gold)
                        }
                        Column { Text(t, style = MaterialTheme.typography.titleSmall, color = c.ink); Text(s, style = MaterialTheme.typography.bodySmall, color = c.ink3) }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            KButton("Choose branch & load timetable", { vm.sheet = Sheet.Setup }, Modifier.fillMaxWidth(), BtnKind.PRIMARY, KIcons.Grad)
            Spacer(Modifier.height(10.dp))
            KButton("Add your first subject", { vm.tab = Tab.STATS; vm.sheet = Sheet.SubjectEdit(null) }, Modifier.fillMaxWidth(), BtnKind.OUTLINE, KIcons.Plus)
            Spacer(Modifier.height(10.dp))
            KButton("Try with sample data", {
                vm.ask(com.iamhk10.kec.ConfirmRequest("Load sample data?", "Demo subjects, a timetable and some attendance will be added. You can remove it later from More \u2192 Delete all data.", "Load sample") { vm.loadSample() })
            }, Modifier.fillMaxWidth(), BtnKind.GHOST)
            Spacer(Modifier.height(14.dp))
            Text("Have a backup from the website or an older version? Import it from More \u2192 Backup & restore.", style = MaterialTheme.typography.bodySmall, color = c.ink3, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

// ====================================================================== holiday & biometric

@Composable
private fun HolidayCard(vm: KecViewModel, date: LocalDate, name: String) {
    val c = KecTheme.c
    KCard(Modifier.fillMaxWidth().staggerIn(0), accent = c.gold, padding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(58.dp).clip(CircleShape).background(c.gold.copy(alpha = 0.15f)).border(1.5.dp, c.gold.copy(alpha = 0.6f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(KIcons.Sun, null, Modifier.size(30.dp).slowSpin(), tint = c.gold)
            }
            Column(Modifier.weight(1f)) {
                Text("HOLIDAY", style = MaterialTheme.typography.labelSmall, color = c.gold)
                Text(name, style = MaterialTheme.typography.titleLarge, color = c.ink, maxLines = 2)
                Text("Classes today don't count towards attendance.", style = MaterialTheme.typography.bodySmall, color = c.ink3)
            }
        }
        Spacer(Modifier.height(12.dp))
        KButton("Remove holiday", { vm.commit(Core.setHoliday(vm.db, date, "")) }, Modifier.fillMaxWidth(), BtnKind.OUTLINE, small = true)
    }
}

/** Biometric attendance: only a record of the DAYS you punched at the college machine. It is separate from class attendance. */
@Composable
private fun BioCard(vm: KecViewModel, date: LocalDate, isFuture: Boolean) {
    val db = vm.db
    val bio = db.records[date]?.bio
    val h24 = db.settings.h24
    val haptic = rememberHaptic()
    val stat = remember(db) { Core.bioStat(db) }
    val cur: Status? = when (bio?.present) { true -> Status.P; false -> Status.A; null -> null }
    fun setBio(b: Bio?) = vm.guardFirstMark { vm.commit(Core.setBio(vm.db, date, b)) }
    val white = Color.White
    val shape = RoundedCornerShape(30.dp)
    val pct = stat.pct
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF339AF0), Color(0xFF1864AB), Color(0xFF0B2545))))
            .drawBehind {
                for (i in 1..4) drawCircle(white.copy(alpha = 0.05f), size.width * 0.13f * i, Offset(size.width * 0.85f, size.height * 0.3f), style = Stroke(1.dp.toPx()))
            }
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(white.copy(alpha = 0.18f)).border(1.dp, white.copy(alpha = 0.22f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(KIcons.Fingerprint, null, Modifier.size(20.dp).pulse(cur == null && !isFuture, 0.5f), tint = white)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Biometric attendance", style = MaterialTheme.typography.titleSmall, color = white)
                Text("Days you punched at the machine \u2014 separate from class attendance", style = MaterialTheme.typography.labelSmall, color = white.copy(alpha = 0.72f), maxLines = 2)
            }
        }
        Spacer(Modifier.height(16.dp))
        BigNumber(if (pct == null) "--" else String.format(java.util.Locale.US, "%.1f", pct), white, 5.dp, unit = "%")
        Spacer(Modifier.height(6.dp))
        Text(
            if (stat.total == 0) "NO DAYS RECORDED YET" else "${stat.present} DAYS PUNCHED \u00b7 ${stat.absent} MISSED",
            style = MaterialTheme.typography.labelSmall, color = white.copy(alpha = 0.72f),
        )
        Spacer(Modifier.height(8.dp))
        TickBar((pct ?: 0.0).toFloat() / 100f, white, marker = stat.target / 100f, height = 16.dp, ticks = 48)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Triple("Punched", Status.P, KIcons.Check), Triple("Missed", Status.A, KIcons.X)).forEach { (label, code, icon) ->
                val on = cur == code
                Row(
                    Modifier.weight(1f).height(46.dp).clip(CircleShape)
                        .background(white.copy(alpha = if (on) 0.34f else 0.16f)).border(1.dp, white.copy(alpha = if (on) 0.6f else 0.22f), CircleShape)
                        .bounceClick(!isFuture) {
                            haptic(false)
                            setBio(if (on) null else if (code == Status.P) Bio(true, bio?.inAt, bio?.outAt) else Bio(false, null, null))
                        },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(icon, null, Modifier.size(18.dp), tint = white.copy(alpha = if (isFuture) 0.5f else 1f))
                    Spacer(Modifier.width(7.dp))
                    Text(label, style = MaterialTheme.typography.labelLarge, color = white.copy(alpha = if (isFuture) 0.5f else 1f))
                }
            }
        }
        AnimatedVisibility(cur == Status.P) {
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeChip("In", bio?.inAt, h24, { t -> setBio(Bio(true, t, bio?.outAt)) }, if (bio?.inAt != null) ({ setBio(Bio(true, null, bio.outAt)) }) else null)
                TimeChip("Out", bio?.outAt, h24, { t -> setBio(Bio(true, bio?.inAt, t)) }, if (bio?.outAt != null) ({ setBio(Bio(true, bio.inAt, null)) }) else null)
            }
        }
    }
}

package com.iamhk10.kec.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.Sheet
import com.iamhk10.kec.Tab
import com.iamhk10.kec.core.AdviceState
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.core.DayPlan
import com.iamhk10.kec.core.PlanItem
import com.iamhk10.kec.core.Status
import com.iamhk10.kec.core.Subject
import com.iamhk10.kec.core.SubjectKind
import com.iamhk10.kec.ui.components.*
import com.iamhk10.kec.ui.dateMid
import com.iamhk10.kec.ui.parseColor
import com.iamhk10.kec.ui.theme.KecTheme
import com.iamhk10.kec.ui.timeRange
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

private val White = Color.White

private fun Modifier.glass(alpha: Float = 0.18f, shape: androidx.compose.ui.graphics.Shape = CircleShape): Modifier =
    this.clip(shape).background(White.copy(alpha = alpha)).border(1.dp, White.copy(alpha = 0.22f), shape)

// ====================================================================== daily progress

/** Overall attendance as a dot-matrix number on a warm gradient card, with a tick progress bar. */
@Composable
fun DailyProgressCard(vm: KecViewModel, date: LocalDate, today: LocalDate, plan: DayPlan) {
    val db = vm.db
    val sum = remember(db) { Core.summary(db) }
    val o = sum.overall
    val streak = remember(db, today) { Core.streak(db, today) }
    val a = o.advice
    val pct = o.pct
    val txt = if (pct == null) "--" else String.format(Locale.US, "%.1f", pct)
    val marked = plan.items.count { it.st != null }
    val shape = RoundedCornerShape(30.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFFEF7B3A), Color(0xFFA33E12), Color(0xFF40170A))))
            .drawBehind {
                for (i in 1..4) drawCircle(White.copy(alpha = 0.05f), size.width * 0.13f * i, Offset(size.width * 0.85f, size.height * 0.3f), style = Stroke(1.dp.toPx()))
            }
            .bounceClick { vm.tab = Tab.STATS }
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).glass(), contentAlignment = Alignment.Center) { Icon(KIcons.Target, null, Modifier.size(18.dp), tint = White) }
            Spacer(Modifier.width(10.dp))
            Text("Attendance", style = MaterialTheme.typography.titleSmall, color = White)
            Spacer(Modifier.weight(1f))
            Text(dateMid(date), style = MaterialTheme.typography.bodySmall, color = White.copy(alpha = 0.75f))
        }
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            DotText(txt, White, 6.dp)
            DotText("%", White.copy(alpha = 0.85f), 3.dp, Modifier.padding(start = 8.dp, bottom = 2.dp))
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(
                    when (a.state) { AdviceState.NONE -> "\u2014"; AdviceState.LOW -> a.need?.toString() ?: "\u2014"; else -> a.bunk.toString() },
                    style = MaterialTheme.typography.headlineSmall, color = White,
                )
                Text(if (a.state == AdviceState.LOW) "classes to recover" else "classes you can skip", style = MaterialTheme.typography.labelSmall, color = White.copy(alpha = 0.7f))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(if (plan.items.isEmpty()) "\u2014" else "$marked/${plan.items.size}", style = MaterialTheme.typography.headlineSmall, color = White)
                Text("marked on this day", style = MaterialTheme.typography.labelSmall, color = White.copy(alpha = 0.7f))
            }
        }
        Spacer(Modifier.height(14.dp))
        TickBar((pct ?: 0.0).toFloat() / 100f, White, marker = o.target / 100f)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Target ${o.target}%", style = MaterialTheme.typography.labelSmall, color = White.copy(alpha = 0.7f), modifier = Modifier.weight(1f))
            Icon(KIcons.Flame, null, Modifier.size(14.dp), tint = Color(0xFFFFC078))
            Spacer(Modifier.width(4.dp))
            Text(if (streak == 1) "1 day streak" else "$streak day streak", style = MaterialTheme.typography.labelSmall, color = White.copy(alpha = 0.85f))
        }
    }
}

// ====================================================================== class carousel

private fun endOf(i: PlanItem): Int = i.end ?: i.start?.plus(50) ?: Int.MAX_VALUE

/** Swipeable class cards: the class that is on now or comes next is first, the following ones are one swipe away. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ClassCarousel(vm: KecViewModel, date: LocalDate, today: LocalDate, items: List<PlanItem>, isFuture: Boolean) {
    val c = KecTheme.c
    val db = vm.db
    val h24 = db.settings.h24
    val isToday = date == today
    var nowMin by remember { mutableStateOf(LocalTime.now().let { it.hour * 60 + it.minute }) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
        }
    }
    fun keyOf(i: PlanItem) = i.key + i.kind.name
    val keys = items.map { keyOf(it) }
    // order is decided once per set of classes, so marking a class never reshuffles the cards under your finger
    val orderKeys = remember(date, keys) {
        val m = LocalTime.now().let { it.hour * 60 + it.minute }
        var up = if (isToday) items.indexOfFirst { endOf(it) > m } else 0
        if (up < 0) up = 0
        (items.drop(up) + items.take(up)).map { keyOf(it) }
    }
    val byKey = items.associateBy { keyOf(it) }
    val ordered = orderKeys.mapNotNull { byKey[it] }
    if (ordered.isEmpty()) return
    val pager = rememberPagerState(pageCount = { ordered.size })
    val page = pager.currentPage

    Column {
        SectionTitle(
            if (isToday) "Up next" else "Classes",
            trailing = { KChip("${(page + 1).coerceAtMost(ordered.size)} / ${ordered.size}", Tone.NEUTRAL) },
        )
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(end = if (ordered.size > 1) 44.dp else 0.dp),
            pageSpacing = 12.dp,
            beyondViewportPageCount = 1,
            key = { ordered.getOrNull(it)?.let { i -> keyOf(i) } ?: it },
        ) { i ->
            val item = ordered.getOrNull(i)
            if (item != null) ClassCard(vm, date, item, db.subject(item.sid), isFuture, isToday, nowMin, h24)
        }
        if (ordered.size > 1) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                ordered.indices.forEach { i ->
                    val w by animateDpAsState(if (i == page) 22.dp else 6.dp, label = "dot-w")
                    Box(Modifier.padding(horizontal = 3.dp).height(6.dp).width(w).clip(CircleShape).background(if (i == page) c.acc else c.line2))
                }
            }
        }
    }
}

@Composable
private fun ClassCard(vm: KecViewModel, date: LocalDate, item: PlanItem, subject: Subject?, isFuture: Boolean, isToday: Boolean, nowMin: Int, h24: Boolean) {
    val haptic = rememberHaptic()
    val base = subject?.let { parseColor(it.color) } ?: Color(0xFF6B7280)
    val top = lerp(base, White, 0.10f)
    val bottom = lerp(base, Color.Black, 0.5f)
    val st = item.st
    val s = item.start
    val e = item.end
    val live = isToday && s != null && e != null && nowMin >= s && nowMin < e
    val dur = if (s != null && e != null) e - s else null
    val (num, cap) = when {
        st == Status.P -> "P" to "Present"
        st == Status.A -> "A" to "Absent"
        st == Status.C -> "C" to "Cancelled"
        st == Status.D -> "D" to "Duty leave"
        live -> ((e ?: nowMin) - nowMin).toString() to "min left \u00b7 on now"
        isToday && s != null && nowMin < s -> {
            val m = s - nowMin
            if (m < 100) m.toString() to "min to start" else String.format(Locale.US, "%.1f", m / 60.0) to "hours to start"
        }
        dur != null -> dur.toString() to if (isToday) "min class \u00b7 over" else "min class"
        else -> item.w.toString() to "attendance"
    }
    val tag = subject?.code?.takeIf { it.isNotBlank() } ?: if (subject?.kind == SubjectKind.LAB) "LAB" else "LECTURE"
    val shape = RoundedCornerShape(30.dp)
    val canMark = !isFuture

    Column(
        Modifier.fillMaxWidth().height(246.dp).clip(shape)
            .background(Brush.linearGradient(listOf(top, bottom)))
            .drawBehind {
                for (i in 1..4) drawCircle(White.copy(alpha = 0.06f), size.width * 0.14f * i, Offset(size.width * 0.78f, size.height * 0.36f), style = Stroke(1.dp.toPx()))
            }
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tag.uppercase(), Modifier.glass().padding(horizontal = 12.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium, color = White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.weight(1f))
            Row(Modifier.glass().padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(KIcons.Clock, null, Modifier.size(13.dp), tint = White)
                Text(if (s == null) "Extra class" else timeRange(s, e, h24), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), color = White, maxLines = 1)
            }
        }
        Column {
            DotText(num, White, 5.dp, Modifier.then(if (live) Modifier.pulse(true, 0.7f) else Modifier))
            Spacer(Modifier.height(6.dp))
            Text(cap.uppercase(), style = MaterialTheme.typography.labelSmall, color = White.copy(alpha = 0.72f))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(subject?.name ?: "Deleted subject", style = MaterialTheme.typography.titleLarge, color = White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(
                item.room.takeIf { it.isNotBlank() },
                subject?.teacher?.takeIf { it.isNotBlank() },
                if (item.w > 1) "${item.w} attendance" else null,
            ).joinToString(" \u00b7 ")
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.weight(1f).height(48.dp).glass(if (st == Status.P) 0.34f else 0.2f)
                    .bounceClick(canMark) { haptic(false); markItem(vm, date, item, if (st == Status.P) null else Status.P) }
                    .padding(start = 16.dp, end = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    when { isFuture -> "Opens on the day"; st == Status.P -> "Present \u00b7 tap to undo"; else -> "Mark present" },
                    style = MaterialTheme.typography.labelLarge, color = White.copy(alpha = if (canMark) 1f else 0.6f), modifier = Modifier.weight(1f), maxLines = 1,
                )
                Box(Modifier.size(38.dp).clip(CircleShape).background(White), contentAlignment = Alignment.Center) {
                    Icon(if (st == Status.P) KIcons.Check else KIcons.Right, null, Modifier.size(18.dp), tint = bottom)
                }
            }
            Box(
                Modifier.size(48.dp).glass(if (st == Status.A) 0.38f else 0.2f).bounceClick(canMark) { haptic(false); markItem(vm, date, item, if (st == Status.A) null else Status.A) },
                contentAlignment = Alignment.Center,
            ) { Icon(KIcons.X, "Absent", Modifier.size(20.dp), tint = White.copy(alpha = if (canMark) 1f else 0.5f)) }
            Box(
                Modifier.size(48.dp).glass().bounceClick { vm.sheet = Sheet.ClassMenu(date, item) },
                contentAlignment = Alignment.Center,
            ) { Icon(KIcons.Dots, "More", Modifier.size(20.dp), tint = White) }
        }
    }
}

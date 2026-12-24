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
import com.iamhk10.kec.core.Stat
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
    val sum = remember(db) { Core.summary(db) }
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
            if (item != null) ClassCard(vm, date, item, db.subject(item.sid), sum.per[item.sid], isFuture, isToday, nowMin, h24)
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

private fun inText(m: Int): String = if (m < 60) "$m min" else "${m / 60} h ${m % 60} min"

/** One class. The big number is the attendance of THIS subject only; marking the class changes only that subject. */
@Composable
private fun ClassCard(vm: KecViewModel, date: LocalDate, item: PlanItem, subject: Subject?, stat: Stat?, isFuture: Boolean, isToday: Boolean, nowMin: Int, h24: Boolean) {
    val haptic = rememberHaptic()
    val base = subject?.let { parseColor(it.color) } ?: Color(0xFF6B7280)
    val top = lerp(base, White, 0.10f)
    val bottom = lerp(base, Color.Black, 0.5f)
    val st = item.st
    val s = item.start
    val e = item.end
    val live = isToday && s != null && e != null && nowMin >= s && nowMin < e
    val pct = stat?.pct
    val txt = if (pct == null) "--" else String.format(Locale.US, "%.1f", pct)
    val status = when {
        st == Status.P -> "Present"
        st == Status.A -> "Absent"
        st == Status.C -> "Cancelled"
        st == Status.D -> "Duty leave"
        live -> "On now \u00b7 ${inText((e ?: nowMin) - nowMin)} left"
        isToday && s != null && nowMin < s -> "Starts in ${inText(s - nowMin)}"
        isToday && e != null -> "Class over"
        else -> null
    }
    val tag = subject?.code?.takeIf { it.isNotBlank() } ?: if (subject?.kind == SubjectKind.LAB) "LAB" else "LECTURE"
    val shape = RoundedCornerShape(30.dp)
    val canMark = !isFuture
    val low = stat != null && pct != null && pct < stat.target

    Column(
        Modifier.fillMaxWidth().height(290.dp).clip(shape)
            .background(Brush.linearGradient(listOf(top, bottom)))
            .drawBehind {
                for (i in 1..4) drawCircle(White.copy(alpha = 0.06f), size.width * 0.14f * i, Offset(size.width * 0.78f, size.height * 0.3f), style = Stroke(1.dp.toPx()))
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
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                BigNumber(txt, White, 5.dp, Modifier.weight(1f), unit = "%")
                if (status != null) {
                    Text(
                        status, Modifier.glass(if (live) 0.3f else 0.18f).padding(horizontal = 10.dp, vertical = 5.dp).then(if (live) Modifier.pulse(true, 0.7f) else Modifier),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), color = White, maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("THIS SUBJECT\u2019S ATTENDANCE" + if (stat != null && stat.tot > 0) " \u00b7 ${stat.att}/${stat.tot}" else "", style = MaterialTheme.typography.labelSmall, color = White.copy(alpha = 0.72f))
            Spacer(Modifier.height(8.dp))
            TickBar((pct ?: 0.0).toFloat() / 100f, White, marker = (stat?.target ?: 75) / 100f, height = 16.dp, ticks = 48)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(subject?.name ?: "Deleted subject", style = MaterialTheme.typography.titleLarge, color = White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(
                item.room.takeIf { it.isNotBlank() },
                subject?.teacher?.takeIf { it.isNotBlank() },
                if (item.w > 1) "${item.w} attendance" else null,
            ).joinToString(" \u00b7 ")
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (st == null && canMark && stat != null) {
                val miss = Core.whatIf(stat.att, stat.tot, 0, item.w)
                val att = Core.whatIf(stat.att, stat.tot, item.w, 0)
                val missBad = miss != null && miss < stat.target
                Text(
                    "Present \u2192 ${Core.fmtPct(att)}   \u00b7   Absent \u2192 ${Core.fmtPct(miss)}",
                    style = MaterialTheme.typography.labelMedium, color = if (missBad) Color(0xFFFFC9C9) else White.copy(alpha = 0.85f),
                )
            } else if (low) {
                Text("Below your ${stat?.target}% target", style = MaterialTheme.typography.labelMedium, color = Color(0xFFFFC9C9))
            }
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

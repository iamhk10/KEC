package com.iamhk10.kec.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.core.Subject
import com.iamhk10.kec.core.ThemeMode
import com.iamhk10.kec.ui.components.KIconButton
import com.iamhk10.kec.ui.components.KIcons
import com.iamhk10.kec.ui.components.animSpec
import com.iamhk10.kec.ui.components.bounceClick
import com.iamhk10.kec.ui.parseColor
import com.iamhk10.kec.ui.theme.KecTheme

/** Gradient hero panel used at the top of Timetable / Subjects / Calc / More. */
@Composable
fun ScreenHeader(vm: KecViewModel, title: String, subtitle: String? = null, trailing: (@Composable () -> Unit)? = null) {
    val c = KecTheme.c
    val shape = RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(c.hero)
            .then(if (c.dark) Modifier.border(1.dp, c.line, shape) else Modifier)
            .statusBarsPadding().padding(start = 22.dp, end = 8.dp, top = 12.dp, bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            if (subtitle != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.width(18.dp).height(2.dp).background(c.gold))
                    Text(subtitle.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.heroDim)
                }
            }
            Text(title, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp, lineHeight = 38.sp), color = c.heroFg)
        }
        trailing?.invoke()
        KIconButton(
            if (c.dark) KIcons.Sun else KIcons.Moon, "Switch theme",
            { vm.setSettings { it.copy(theme = if (it.theme == ThemeMode.AMOLED) ThemeMode.LIGHT else ThemeMode.AMOLED) } },
            tint = c.heroFg,
        )
    }
}

/** A pill the user can toggle / pick. */
@Composable
fun PickPill(label: String, selected: Boolean, onClick: () -> Unit, dot: Color? = null, modifier: Modifier = Modifier) {
    val c = KecTheme.c
    val bg by animateColorAsState(if (selected) c.acc else c.surface2, animSpec(200), label = "pill-bg")
    val fg by animateColorAsState(if (selected) c.onAcc else c.ink, animSpec(200), label = "pill-fg")
    Row(
        modifier.clip(CircleShape).background(bg).border(1.dp, if (selected) c.acc else c.line, CircleShape)
            .bounceClick(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (dot != null) Box(Modifier.size(9.dp).clip(CircleShape).background(dot))
        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp), color = fg, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectPicker(subjects: List<Subject>, selected: String?, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        subjects.forEach { s -> PickPill(s.name, s.id == selected, { onSelect(s.id) }, dot = parseColor(s.color)) }
    }
}

@Composable
fun DayTabs(days: List<Int>, selected: Int, onSelect: (Int) -> Unit, counts: Map<Int, Int> = emptyMap()) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 0.dp)) {
        items(days.size) { i ->
            val d = days[i]
            val n = counts[d] ?: 0
            PickPill(Core.DAY_SHORT[d] + if (n > 0) " · $n" else "", d == selected, { onSelect(d) })
        }
    }
}

@Composable
fun ColorSwatches(colors: List<String>, selected: String, onPick: (String) -> Unit) {
    val c = KecTheme.c
    FlowRow2 {
        colors.forEach { hex ->
            val on = hex.equals(selected, ignoreCase = true)
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(parseColor(hex))
                    .border(if (on) 3.dp else 1.dp, if (on) c.ink else c.line2, CircleShape)
                    .bounceClick { onPick(hex) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRow2(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
}

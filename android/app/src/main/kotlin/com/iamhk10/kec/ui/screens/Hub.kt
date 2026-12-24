package com.iamhk10.kec.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.Sheet
import com.iamhk10.kec.Tab
import com.iamhk10.kec.core.ThemeMode
import com.iamhk10.kec.ui.components.*
import com.iamhk10.kec.ui.theme.KecTheme

/** The round button in the top-right corner that opens the menu with everything that is not in the bottom bar. */
@Composable
fun HubButton(vm: KecViewModel, tint: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.size(46.dp).clip(CircleShape).background(tint.copy(alpha = 0.14f)).border(1.dp, tint.copy(alpha = 0.3f), CircleShape)
            .bounceClick { vm.sheet = Sheet.Hub },
        contentAlignment = Alignment.Center,
    ) { Icon(KIcons.Widget, "Menu", Modifier.size(22.dp), tint = tint) }
}

@Composable
fun HubSheet(vm: KecViewModel, dismiss: () -> Unit) {
    val c = KecTheme.c
    val s = vm.db.settings
    KSheet("Menu", dismiss) { close ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HubTile("Subjects", "Attendance by subject", KIcons.Stats, Color(0xFF7048E8), Modifier.weight(1f)) { vm.tab = Tab.STATS; close() }
            HubTile("Bunk & recovery", "How many can you skip", KIcons.Calc, Color(0xFFE8590C), Modifier.weight(1f)) { vm.tab = Tab.CALC; close() }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HubTile("Grades", "SGPA & CGPA", KIcons.Grad, Color(0xFF0CA678), Modifier.weight(1f)) { vm.tab = Tab.GPA; close() }
            HubTile("Settings", "Profile, backup, rules", KIcons.More, Color(0xFF1C7ED6), Modifier.weight(1f)) { vm.tab = Tab.MORE; close() }
        }
        SegmentedControl(
            listOf("Light", "AMOLED"), if (s.theme == ThemeMode.LIGHT) 0 else 1,
            { i -> vm.setSettings { it.copy(theme = if (i == 0) ThemeMode.LIGHT else ThemeMode.AMOLED) } },
            icons = listOf(KIcons.Sun, KIcons.Moon),
        )
        Text("NUMBER STYLE", style = MaterialTheme.typography.labelSmall, color = c.ink2)
        SegmentedControl(
            listOf("LED dots", "Bold serif"), if (s.serifDigits) 1 else 0,
            { i -> vm.setSettings { it.copy(serifDigits = i == 1) } },
        )
        SwitchRow("I stay in a hostel", "Shows the Mess tab: mess days, fees and menu", s.hostel) { v -> vm.setSettings { it.copy(hostel = v) } }
        MenuItem(KIcons.Info, "About KEC", "Version, credits", { vm.sheet = Sheet.About }, trailing = KIcons.Right)
    }
}

@Composable
private fun HubTile(title: String, sub: String, icon: ImageVector, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val top = androidx.compose.ui.graphics.lerp(color, Color.White, 0.1f)
    val bottom = androidx.compose.ui.graphics.lerp(color, Color.Black, 0.45f)
    Column(
        modifier.height(116.dp).clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(top, bottom))).bounceClick(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(20.dp), tint = Color.White)
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f), maxLines = 1)
        }
    }
}

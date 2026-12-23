package com.iamhk10.kec

import android.graphics.Color as AColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.iamhk10.kec.core.ThemeMode
import com.iamhk10.kec.notify.Reminders
import com.iamhk10.kec.ui.components.KIcons
import com.iamhk10.kec.ui.components.LocalAnim
import com.iamhk10.kec.ui.components.LocalHaptics
import com.iamhk10.kec.ui.components.animSpec
import com.iamhk10.kec.ui.components.bounceClick
import com.iamhk10.kec.ui.components.rememberHaptic
import com.iamhk10.kec.ui.screens.CalcScreen
import com.iamhk10.kec.ui.screens.GpaScreen
import com.iamhk10.kec.ui.screens.MessScreen
import com.iamhk10.kec.ui.screens.MoreScreen
import com.iamhk10.kec.ui.screens.SheetHost
import com.iamhk10.kec.ui.screens.StatsScreen
import com.iamhk10.kec.ui.screens.TimetableScreen
import com.iamhk10.kec.ui.screens.TodayScreen
import com.iamhk10.kec.ui.theme.KecApp
import com.iamhk10.kec.ui.theme.KecTheme
import kotlinx.coroutines.delay
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val vm: KecViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Reminders.ensureChannel(this)
        setContent { KecRoot(vm, this) }
    }

    override fun onStop() {
        vm.flush()
        super.onStop()
    }
}

@Composable
private fun KecRoot(vm: KecViewModel, activity: ComponentActivity) {
    val s = vm.db.settings
    val dark = s.theme == ThemeMode.AMOLED

    DisposableEffect(dark) {
        val style = if (dark) SystemBarStyle.dark(AColor.TRANSPARENT) else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        onDispose {}
    }

    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            delay(30_000)
        }
    }

    LaunchedEffect(s.hostel, vm.tab) {
        if (!s.hostel && vm.tab == Tab.MESS) vm.tab = Tab.TODAY
    }

    LaunchedEffect(today.year, today.monthValue) {
        delay(900)
        vm.maybeMonthlyPrompt()
    }

    KecApp(s.theme, s.accent) {
        CompositionLocalProvider(LocalAnim provides s.anim, LocalHaptics provides s.haptics) {
            val c = KecTheme.c
            BackHandler(enabled = vm.tab != Tab.TODAY && vm.sheet == null && vm.confirm == null) { vm.tab = Tab.TODAY }

            Box(Modifier.fillMaxSize().background(c.bg)) {
                Crossfade(vm.tab, animationSpec = animSpec(180), label = "tab") { tab ->
                    when (tab) {
                        Tab.TODAY -> TodayScreen(vm, today)
                        Tab.TIMETABLE -> TimetableScreen(vm)
                        Tab.STATS -> StatsScreen(vm, today)
                        Tab.CALC -> CalcScreen(vm, today)
                        Tab.GPA -> GpaScreen(vm)
                        Tab.MESS -> MessScreen(vm, today)
                        Tab.MORE -> MoreScreen(vm, today)
                    }
                }
                SnackbarHost(
                    vm.snack,
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 86.dp, start = 16.dp, end = 16.dp),
                ) { data ->
                    Snackbar(data, containerColor = c.ink, contentColor = c.bg, actionColor = c.bg)
                }
                Dock(vm, Modifier.align(Alignment.BottomCenter))
            }
            SheetHost(vm, today)
        }
    }
}

private fun iconFor(t: Tab): ImageVector = when (t) {
    Tab.TODAY -> KIcons.Today
    Tab.TIMETABLE -> KIcons.Table
    Tab.STATS -> KIcons.Stats
    Tab.CALC -> KIcons.Calc
    Tab.GPA -> KIcons.Grad
    Tab.MESS -> KIcons.Mess
    Tab.MORE -> KIcons.More
}

@Composable
private fun Dock(vm: KecViewModel, modifier: Modifier) {
    val c = KecTheme.c
    val haptic = rememberHaptic()
    Row(
        modifier.navigationBarsPadding().padding(bottom = 12.dp)
            .shadow(if (c.dark) 0.dp else 14.dp, CircleShape, ambientColor = c.ink.copy(alpha = 0.3f), spotColor = c.ink.copy(alpha = 0.3f))
            .clip(CircleShape).background(c.surface).border(1.dp, c.line2, CircleShape)
            .padding(6.dp).animateContentSize(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tabs = Tab.entries.filter { it != Tab.MESS || vm.db.settings.hostel }
        val tight = tabs.size > 6
        tabs.forEach { t ->
            val on = t == vm.tab
            val bg by animateColorAsState(if (on) c.acc else androidx.compose.ui.graphics.Color.Transparent, animSpec(220), label = "dock-bg")
            val fg by animateColorAsState(if (on) c.onAcc else c.ink2, animSpec(220), label = "dock-fg")
            Row(
                Modifier.clip(CircleShape).background(bg)
                    .bounceClick { haptic(false); vm.tab = t }
                    .padding(horizontal = if (on) (if (tight) 10.dp else 13.dp) else (if (tight) 7.dp else 10.dp), vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (tight) 5.dp else 7.dp),
            ) {
                Icon(iconFor(t), t.label, Modifier.size(if (tight) 21.dp else 22.dp), tint = fg)
                if (on) Text(t.dock, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
            }
        }
    }
}

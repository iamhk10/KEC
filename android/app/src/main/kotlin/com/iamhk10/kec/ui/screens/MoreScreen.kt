package com.iamhk10.kec.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.iamhk10.kec.BuildConfig
import com.iamhk10.kec.ConfirmRequest
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.Sheet
import com.iamhk10.kec.core.Accent
import com.iamhk10.kec.data.UpdateState
import com.iamhk10.kec.core.Backup
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.core.Db
import com.iamhk10.kec.core.ThemeMode
import com.iamhk10.kec.ui.components.*
import com.iamhk10.kec.ui.dateLong
import com.iamhk10.kec.ui.plural
import com.iamhk10.kec.ui.theme.KecTheme
import com.iamhk10.kec.ui.theme.accentColor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoreScreen(vm: KecViewModel, today: LocalDate) {
    val db = vm.db
    val s = db.settings
    val c = KecTheme.c
    val ctx = LocalContext.current
    val stamp = today.toString()

    val backup = rememberBackupActions(vm)
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) vm.toast("Notification permission denied \u2014 allow it in your phone settings")
    }
    fun ensureNotifPermission() {
        if (Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenHeader(vm, "More", "Settings & backup") }

        item { ProfileCard(vm) }

        item { Section("Institution") {
            val lvName = com.iamhk10.kec.core.Branches.level(s.level)?.name
            MenuItem(
                KIcons.Grad, "Course & branch",
                listOfNotNull(lvName, s.branch.ifBlank { null }, s.semester.takeIf { it.isNotBlank() }?.let { "Semester $it" }).joinToString(" \u00b7 ").ifEmpty { "Not set \u2014 tap to choose" },
                { vm.sheet = Sheet.Setup }, trailing = KIcons.Right,
            )
            MenuItem(KIcons.Table, "Ready-made timetables", "Pick your branch and fill the timetable in one tap", { vm.sheet = Sheet.Setup }, trailing = KIcons.Right)
            Spacer(Modifier.height(6.dp))
            KTextField(s.college, { v -> vm.setSettings { it.copy(college = v.take(80)) } }, "College / institute")
            SwitchRow("I stay in a hostel", "Adds a Mess tab: mess days, fees with UTR, next payment and the weekly menu", s.hostel) { v -> vm.setSettings { it.copy(hostel = v) } }
            Spacer(Modifier.height(8.dp))
        } }

        item { Section("Appearance") {
            SegmentedControl(
                listOf("Light", "AMOLED"), if (s.theme == ThemeMode.LIGHT) 0 else 1,
                { i -> vm.setSettings { it.copy(theme = if (i == 0) ThemeMode.LIGHT else ThemeMode.AMOLED) } },
                icons = listOf(KIcons.Sun, KIcons.Moon),
            )
            Spacer(Modifier.height(12.dp))
            Text("ACCENT", style = MaterialTheme.typography.labelSmall, color = c.ink2)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Accent.entries.forEach { a ->
                    val col = accentColor(a, c.dark)
                    val on = a == s.accent
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(col).border(if (on) 3.dp else 1.dp, if (on) c.ink else c.line2, CircleShape)
                            .bounceClick { vm.setSettings { it.copy(accent = a) } },
                        contentAlignment = Alignment.Center,
                    ) { if (on) Icon(KIcons.Check, null, Modifier.size(18.dp), tint = c.onAcc) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("BIG NUMBERS", style = MaterialTheme.typography.labelSmall, color = c.ink2)
            Spacer(Modifier.height(8.dp))
            SegmentedControl(
                listOf("LED dots", "Bold serif"), if (s.serifDigits) 1 else 0,
                { i -> vm.setSettings { it.copy(serifDigits = i == 1) } },
            )
            SwitchRow("Animations", "Ring, sheet and card motion", s.anim) { v -> vm.setSettings { it.copy(anim = v) } }
            SwitchRow("Haptics", "A light tap when you mark a class", s.haptics) { v -> vm.setSettings { it.copy(haptics = v) } }
            SwitchRow("24-hour time", "Show 13:30 instead of 1:30 PM", s.h24) { v -> vm.setSettings { it.copy(h24 = v) } }
        } }

        item { Section("Attendance rules") {
            RowField("Target attendance", "Your required minimum \u2014 75% by default") {
                Stepper(s.target, 1, 100, { v -> vm.setSettings { it.copy(target = v) } }, unit = "%")
            }
            RowField("Biometric target", "Minimum % for the college biometric record") {
                Stepper(s.bioTarget, 1, 100, { v -> vm.setSettings { it.copy(bioTarget = v) } }, unit = "%")
            }
            SwitchRow("Duty leave counts as present", "On: duty / medical leave counts like a present class", s.dutyCounts) { v -> vm.setSettings { it.copy(dutyCounts = v) } }
            Spacer(Modifier.height(6.dp))
            Text("COLLEGE DAYS (Sunday is always a holiday)", style = MaterialTheme.typography.labelSmall, color = c.ink2)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 2, 3, 4, 5, 6).forEach { d ->
                    val on = d in s.days
                    PickPill(Core.DAY_SHORT[d], on, {
                        val next = if (on) s.days - d else (s.days + d).sorted()
                        if (next.isEmpty()) vm.toast("Keep at least one college day") else vm.setSettings { it.copy(days = next) }
                    })
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DateField("Semester starts", s.semStart, { v -> vm.setSettings { it.copy(semStart = v) } }, Modifier.weight(1f), allowClear = true)
                DateField("Semester ends", s.semEnd, { v -> vm.setSettings { it.copy(semEnd = v) } }, Modifier.weight(1f), allowClear = true, min = s.semStart)
            }
        } }

        item { Section("Reminders") {
            SwitchRow("Daily attendance reminder", "A nudge to mark today's classes", s.remindDaily) { v ->
                if (v) ensureNotifPermission()
                vm.setSettings { it.copy(remindDaily = v) }
            }
            if (s.remindDaily) TimeField("Remind me at", s.remindDailyAt, s.h24, { v -> vm.setSettings { it.copy(remindDailyAt = v) } })
            SwitchRow("Class start reminder", "A notification shortly before each class", s.remindClass) { v ->
                if (v) ensureNotifPermission()
                vm.setSettings { it.copy(remindClass = v) }
            }
            if (s.remindClass) RowField("How early", "Minutes before the class starts") {
                Stepper(s.remindClassBefore, 1, 120, { v -> vm.setSettings { it.copy(remindClassBefore = v) } }, step = 5, unit = "min")
            }
        } }

        val holidays = db.records.filterValues { it.holiday.isNotEmpty() }.toSortedMap()
        item { Section("Holidays") {
            if (holidays.isEmpty()) Text("No holidays added.", style = MaterialTheme.typography.bodyMedium, color = c.ink3)
            holidays.entries.toList().takeLast(12).forEach { (d, rec) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(rec.holiday, style = MaterialTheme.typography.titleSmall, color = c.ink)
                        Text(dateLong(d), style = MaterialTheme.typography.bodySmall, color = c.ink3)
                    }
                    KIconButton(KIcons.Trash, "Remove", { vm.edit { Core.setHoliday(it, d, "") }; vm.toastUndo("Holiday removed") }, tint = c.bad)
                }
            }
            if (holidays.size > 12) Text("\u2026and ${holidays.size - 12} older", style = MaterialTheme.typography.bodySmall, color = c.ink3)
            Spacer(Modifier.height(6.dp))
            KButton("Add a holiday or break", { vm.sheet = Sheet.Holiday(today) }, Modifier.fillMaxWidth(), BtnKind.OUTLINE, KIcons.Plus, small = true)
        } }

        item { Section("Backup & restore") {
            val n = Core.counts(db)
            Text(
                "${plural(n.subjects, "subject")} · ${plural(n.entries, "slot")} · ${plural(n.marks, "mark")}. " +
                    if (s.lastBackup == 0L) "You haven't backed up yet." else "Last backup: " + dateLong(Instant.ofEpochMilli(s.lastBackup).atZone(ZoneId.systemDefault()).toLocalDate()) + ".",
                style = MaterialTheme.typography.bodySmall, color = c.ink2,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KButton("Export file", { backup.exportFile() }, Modifier.weight(1f), BtnKind.PRIMARY, KIcons.Download, small = true)
                KButton("Import file", { backup.importFile() }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.Upload, small = true)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KButton("Share", { backup.share() }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.Share, small = true)
                KButton("Copy", { backup.copy() }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.Copy, small = true)
                KButton("Paste", { vm.sheet = Sheet.Paste }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.List, small = true)
            }
            Spacer(Modifier.height(8.dp))
            KButton("Export CSV (for Excel)", { backup.exportCsv() }, Modifier.fillMaxWidth(), BtnKind.GHOST, KIcons.Table, small = true)
            Spacer(Modifier.height(8.dp))
            Text("Backups from the KEC website import here too, and app backups work on the website.", style = MaterialTheme.typography.bodySmall, color = c.ink3)
        } }

        item { Section("App") {
            UpdateItem(vm)
            MenuItem(KIcons.Info, "About KEC", "Version ${BuildConfig.VERSION_NAME} \u00b7 features, privacy and credits", { vm.sheet = Sheet.About }, trailing = KIcons.Right)
            MenuItem(KIcons.Widget, "Home-screen widget", "Long-press your home screen \u2192 Widgets \u2192 KEC", { vm.toast("Long-press your home screen, then pick Widgets \u2192 KEC") })
            MenuItem(KIcons.Spark, "Load sample data", "Try the app with demo data (undo available)", {
                vm.ask(ConfirmRequest("Load sample data?", "Your current data will be replaced with demo data. You can undo this right after.", "Load sample") { vm.loadSample(); vm.toastUndo("Sample data loaded") })
            })
            MenuItem(KIcons.Reset, "Delete all data", "Subjects, timetable and attendance. Settings stay.", {
                vm.ask(ConfirmRequest("Delete all data?", "Take a backup first. You can still undo right after.", "Delete everything", true) {
                    vm.replaceAll(Db(settings = vm.db.settings)); vm.toastUndo("All data deleted")
                })
            }, tone = Tone.BAD)
        } }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    val c = KecTheme.c
    val icon = when (title) {
        "Institution" -> KIcons.Grad
        "Appearance" -> KIcons.Moon
        "Attendance rules" -> KIcons.Check
        "Reminders" -> KIcons.Bell
        "Holidays" -> KIcons.Sun
        "Backup & restore" -> KIcons.Download
        else -> KIcons.Info
    }
    Column(Modifier.padding(horizontal = 20.dp)) {
        KCard(Modifier.fillMaxWidth(), padding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(c.accSoft), contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(18.dp), tint = c.acc)
                }
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.ink)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
private fun ProfileCard(vm: KecViewModel) {
    val s = vm.db.settings
    val c = KecTheme.c
    val shown = s.name.ifBlank { "Your profile" }
    val line = listOf(s.branch, s.roll.takeIf { it.isNotBlank() }?.let { "Roll $it" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" \u00b7 ")
    Column(Modifier.padding(horizontal = 20.dp).staggerIn(0)) {
        SectionTitle("Profile")
        KCard(Modifier.fillMaxWidth().bounceClick { vm.sheet = Sheet.Profile }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Avatar(vm.photo, s.nick.ifBlank { s.name }, 68.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(shown, style = MaterialTheme.typography.titleMedium, color = c.ink, maxLines = 1)
                    if (s.nick.isNotBlank()) Text("\u201c${s.nick}\u201d", style = MaterialTheme.typography.bodyMedium, color = c.acc, maxLines = 1)
                    Text(if (line.isEmpty()) s.college else line, style = MaterialTheme.typography.bodySmall, color = c.ink3, maxLines = 2)
                }
                Icon(KIcons.Edit, "Edit profile", Modifier.size(20.dp), tint = c.ink3)
            }
        }
    }
}

@Composable
fun UpdateItem(vm: KecViewModel) {
    val ctx = LocalContext.current
    val u = vm.update
    val (title, sub) = when (u) {
        UpdateState.Idle -> "Check for updates" to "Looks for a newer KEC on GitHub"
        UpdateState.Checking -> "Checking\u2026" to "Contacting GitHub"
        UpdateState.UpToDate -> "You're up to date" to "Tap to check again"
        is UpdateState.Available -> "Update available (build ${u.build})" to "Tap to download the new APK"
        is UpdateState.Failed -> "Couldn't check" to u.message + " \u00b7 tap to retry"
    }
    MenuItem(KIcons.Refresh, title, sub, {
        if (u is UpdateState.Available) {
            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        } else vm.checkUpdate()
    }, if (u is UpdateState.Available) Tone.OK else Tone.ACC)
}

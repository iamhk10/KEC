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
import com.iamhk10.kec.ConfirmRequest
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.Sheet
import com.iamhk10.kec.core.Accent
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

private fun writeText(ctx: Context, uri: Uri, text: String): Boolean = try {
    ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
} catch (e: Exception) { false }

private fun readText(ctx: Context, uri: Uri): String? = try {
    ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
} catch (e: Exception) { null }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoreScreen(vm: KecViewModel, today: LocalDate) {
    val db = vm.db
    val s = db.settings
    val c = KecTheme.c
    val ctx = LocalContext.current
    val stamp = today.toString()

    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            if (writeText(ctx, uri, Backup.export(vm.db))) { vm.markBackedUp(); vm.toast("Backup save ho gaya") } else vm.toast("Backup save nahi ho paya")
        }
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.toast(if (writeText(ctx, uri, Core.toCSV(vm.db))) "CSV save ho gayi" else "CSV save nahi ho payi")
    }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = readText(ctx, uri)
            if (text == null) vm.toast("File padh nahi paya") else {
                val r = Backup.parseImport(text)
                if (r.ok) vm.sheet = Sheet.ImportPreview(r) else vm.toast(r.error ?: "Ye KEC backup nahi lagta")
            }
        }
    }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) vm.toast("Notification permission nahi mili — phone Settings se allow karo")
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

        item { Section("Profile") {
            KTextField(s.name, { v -> vm.setSettings { it.copy(name = v.take(40)) } }, "Tumhara naam (optional)")
        } }

        item { Section("Look & feel") {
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
            SwitchRow("Animations", "Ring, sheet aur card ki movement", s.anim) { v -> vm.setSettings { it.copy(anim = v) } }
            SwitchRow("Haptics", "Mark karte waqt halka vibration", s.haptics) { v -> vm.setSettings { it.copy(haptics = v) } }
            SwitchRow("24-ghante ka time", "13:30 jaisa format", s.h24) { v -> vm.setSettings { it.copy(h24 = v) } }
        } }

        item { Section("Attendance rules") {
            RowField("Target attendance", "BEU/College ka minimum — default 75%") {
                Stepper(s.target, 1, 100, { v -> vm.setSettings { it.copy(target = v) } }, unit = "%")
            }
            SwitchRow("Duty leave count ho", "ON: Duty/Medical leave present jaisa ginta hai", s.dutyCounts) { v -> vm.setSettings { it.copy(dutyCounts = v) } }
            Spacer(Modifier.height(6.dp))
            Text("COLLEGE KE DIN", style = MaterialTheme.typography.labelSmall, color = c.ink2)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 2, 3, 4, 5, 6, 0).forEach { d ->
                    val on = d in s.days
                    PickPill(Core.DAY_SHORT[d], on, {
                        val next = if (on) s.days - d else (s.days + d).sorted()
                        if (next.isEmpty()) vm.toast("Kam se kam ek din chahiye") else vm.setSettings { it.copy(days = next) }
                    })
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DateField("Semester start", s.semStart, { v -> vm.setSettings { it.copy(semStart = v) } }, Modifier.weight(1f), allowClear = true)
                DateField("Semester end", s.semEnd, { v -> vm.setSettings { it.copy(semEnd = v) } }, Modifier.weight(1f), allowClear = true, min = s.semStart)
            }
        } }

        item { Section("Reminders") {
            SwitchRow("Roz attendance yaad dilao", "Din ke end mein “aaj ki classes mark karo”", s.remindDaily) { v ->
                if (v) ensureNotifPermission()
                vm.setSettings { it.copy(remindDaily = v) }
            }
            if (s.remindDaily) TimeField("Kitne baje", s.remindDailyAt, s.h24, { v -> vm.setSettings { it.copy(remindDailyAt = v) } })
            SwitchRow("Class se pehle yaad dilao", "Har class shuru hone se pehle notification", s.remindClass) { v ->
                if (v) ensureNotifPermission()
                vm.setSettings { it.copy(remindClass = v) }
            }
            if (s.remindClass) RowField("Kitni der pehle", null) {
                Stepper(s.remindClassBefore, 1, 120, { v -> vm.setSettings { it.copy(remindClassBefore = v) } }, step = 5, unit = "min")
            }
        } }

        val holidays = db.records.filterValues { it.holiday.isNotEmpty() }.toSortedMap()
        item { Section("Holidays") {
            if (holidays.isEmpty()) Text("Koi holiday nahi lagi hai.", style = MaterialTheme.typography.bodyMedium, color = c.ink3)
            holidays.entries.toList().takeLast(12).forEach { (d, rec) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(rec.holiday, style = MaterialTheme.typography.titleSmall, color = c.ink)
                        Text(dateLong(d), style = MaterialTheme.typography.bodySmall, color = c.ink3)
                    }
                    KIconButton(KIcons.Trash, "Hatao", { vm.edit { Core.setHoliday(it, d, "") }; vm.toastUndo("Holiday hata di") }, tint = c.bad)
                }
            }
            if (holidays.size > 12) Text("…aur ${holidays.size - 12} purani", style = MaterialTheme.typography.bodySmall, color = c.ink3)
            Spacer(Modifier.height(6.dp))
            KButton("Holiday ya range add karo", { vm.sheet = Sheet.Holiday(today) }, Modifier.fillMaxWidth(), BtnKind.OUTLINE, KIcons.Plus, small = true)
        } }

        item { Section("Backup & restore") {
            val n = Core.counts(db)
            Text(
                "${plural(n.subjects, "subject")} · ${plural(n.entries, "slot")} · ${plural(n.marks, "mark")}. " +
                    if (s.lastBackup == 0L) "Abhi tak backup nahi liya." else "Aakhri backup: " + dateLong(Instant.ofEpochMilli(s.lastBackup).atZone(ZoneId.systemDefault()).toLocalDate()) + ".",
                style = MaterialTheme.typography.bodySmall, color = c.ink2,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KButton("Export file", { exportJson.launch("KEC-backup-$stamp.json") }, Modifier.weight(1f), BtnKind.PRIMARY, KIcons.Download, small = true)
                KButton("Import file", { importFile.launch(arrayOf("application/json", "text/plain", "*/*")) }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.Upload, small = true)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KButton("Share", {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, "KEC backup $stamp"); putExtra(Intent.EXTRA_TEXT, Backup.export(vm.db))
                    }
                    ctx.startActivity(Intent.createChooser(send, "Backup share karo").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    vm.markBackedUp()
                }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.Share, small = true)
                KButton("Copy", {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("KEC backup", Backup.export(vm.db)))
                    vm.markBackedUp(); vm.toast("Backup clipboard pe copy ho gaya")
                }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.Copy, small = true)
                KButton("Paste", { vm.sheet = Sheet.Paste }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.List, small = true)
            }
            Spacer(Modifier.height(8.dp))
            KButton("CSV export (Excel ke liye)", { exportCsv.launch("KEC-attendance-$stamp.csv") }, Modifier.fillMaxWidth(), BtnKind.GHOST, KIcons.Table, small = true)
            Spacer(Modifier.height(8.dp))
            Text("Website ka backup bhi yahan import ho jata hai, aur app ka backup website mein.", style = MaterialTheme.typography.bodySmall, color = c.ink3)
        } }

        item { Section("App") {
            MenuItem(KIcons.Info, "KEC ke baare mein", "Version 2.0 · banane wala, features, credits", { vm.sheet = Sheet.About }, trailing = KIcons.Right)
            MenuItem(KIcons.Widget, "Home-screen widget", "Home pe long-press → Widgets → KEC", { vm.toast("Home pe long-press karo → Widgets → KEC") })
            MenuItem(KIcons.Spark, "Sample data load karo", "Demo ke liye — tumhara data replace nahi, undo ho sakta hai", {
                vm.ask(ConfirmRequest("Sample data load karein?", "Abhi ka data sample se replace ho jayega. Undo mil jayega.", "Load sample") { vm.loadSample(); vm.toastUndo("Sample data load ho gaya") })
            })
            MenuItem(KIcons.Reset, "Saara data hatao", "Subjects, timetable, attendance — sab. Settings rahengi.", {
                vm.ask(ConfirmRequest("Saara data hata dein?", "Pehle backup le lo. Undo abhi bhi mil jayega.", "Haan, hatao", true) {
                    vm.replaceAll(Db(settings = vm.db.settings)); vm.toastUndo("Saara data hat gaya")
                })
            }, tone = Tone.BAD)
        } }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp)) {
        SectionTitle(title)
        KCard(Modifier.fillMaxWidth()) { content() }
    }
}

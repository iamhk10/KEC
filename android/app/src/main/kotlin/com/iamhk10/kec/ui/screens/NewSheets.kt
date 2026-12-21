package com.iamhk10.kec.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.Sheet
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.ui.MONTHS_LONG
import com.iamhk10.kec.ui.adviceText
import com.iamhk10.kec.ui.adviceTone
import com.iamhk10.kec.ui.components.*
import com.iamhk10.kec.ui.dateShort
import com.iamhk10.kec.ui.parseColor
import com.iamhk10.kec.ui.plural
import com.iamhk10.kec.ui.theme.KecTheme
import java.time.LocalDate
import java.time.YearMonth

// ====================================================================== profile

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSheet(vm: KecViewModel, dismiss: () -> Unit) {
    val s = vm.db.settings
    val c = KecTheme.c
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.setPhoto(uri) }
    KSheet("Your profile", dismiss, footer = { close -> KButton("Done", close, Modifier.weight(1f), BtnKind.PRIMARY) }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(vm.photo, s.nick.ifBlank { s.name }, 108.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KButton(if (vm.photo == null) "Add photo" else "Change photo", {
                    pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }, kind = BtnKind.TONAL, icon = KIcons.Camera, small = true)
                if (vm.photo != null) KButton("Remove", { vm.removePhoto() }, kind = BtnKind.DANGER_OUTLINE, icon = KIcons.Trash, small = true)
            }
            Text("The photo stays on this phone only and isn't part of backups.", style = MaterialTheme.typography.bodySmall, color = c.ink3, textAlign = TextAlign.Center)
        }
        KTextField(s.name, { v -> vm.setSettings { it.copy(name = v.take(40)) } }, "Full name")
        KTextField(s.nick, { v -> vm.setSettings { it.copy(nick = v.take(24)) } }, "Nickname", placeholder = "How should KEC greet you?")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KTextField(s.roll, { v -> vm.setSettings { it.copy(roll = v.take(20)) } }, "Roll no.", Modifier.weight(1f))
            KTextField(s.reg, { v -> vm.setSettings { it.copy(reg = v.take(24)) } }, "Registration no.", Modifier.weight(1f))
        }
        val lvName = com.iamhk10.kec.core.Branches.level(s.level)?.name
        KButton(
            listOf(lvName, s.branch.ifBlank { null }, s.semester.takeIf { it.isNotBlank() }?.let { "Sem $it" }).filterNotNull().joinToString(" \u00b7 ").ifEmpty { "Choose course, branch & semester" },
            { vm.sheet = Sheet.Setup }, Modifier.fillMaxWidth(), BtnKind.TONAL, KIcons.Grad,
        )
        KTextField(s.college, { v -> vm.setSettings { it.copy(college = v.take(80)) } }, "College / institute")
    }
}

// ====================================================================== semester start question

@Composable
fun SemesterStartSheet(vm: KecViewModel, sh: Sheet.SemesterStart, dismiss: () -> Unit) {
    val c = KecTheme.c
    val today = LocalDate.now()
    var start by remember { mutableStateOf<LocalDate?>(vm.db.settings.semStart ?: today.withDayOfMonth(1)) }
    var end by remember { mutableStateOf(vm.db.settings.semEnd) }
    fun finish(save: Boolean) {
        if (save) vm.saveSemester(start, end) else vm.setSettings { it.copy(semPrompted = true) }
        vm.sheet = null
        sh.then()
    }
    KSheet("Before your first mark", dismiss, footer = {
        KButton("Skip", { finish(false) }, Modifier.weight(1f), BtnKind.GHOST)
        KButton("Save & continue", { finish(true) }, Modifier.weight(2f), BtnKind.PRIMARY, KIcons.Check, enabled = start != null)
    }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(KIcons.Cal, null, Modifier.size(44.dp).bob(), tint = c.gold)
            Text("When did your semester start?", style = MaterialTheme.typography.titleLarge, color = c.ink, textAlign = TextAlign.Center)
            Text(
                "KEC counts classes from this date, so your percentage matches the college record. You can change it any time in More.",
                style = MaterialTheme.typography.bodyMedium, color = c.ink2, textAlign = TextAlign.Center,
            )
        }
        DateField("Semester started on", start, { start = it }, Modifier.fillMaxWidth())
        DateField("Semester ends (optional)", end, { end = it }, Modifier.fillMaxWidth(), allowClear = true, min = start)
    }
}

// ====================================================================== monthly report

@Composable
fun ReportSheet(vm: KecViewModel, ym: YearMonth, dismiss: () -> Unit) {
    val ctx = LocalContext.current
    val db = vm.db
    val c = KecTheme.c
    val r = remember(db, ym) { Core.monthReport(db, ym) }
    val text = remember(db, ym) { Core.reportText(db, r) }
    val title = "${MONTHS_LONG[ym.monthValue - 1]} ${ym.year}"
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) vm.toast(if (writeReportPdf(ctx, uri, "KEC \u2014 $title", text)) "PDF saved" else "Couldn't save the PDF")
    }
    KSheet("$title report", dismiss, footer = {
        KButton("Share", {
            val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, "KEC report $title"); putExtra(Intent.EXTRA_TEXT, text) }
            ctx.startActivity(Intent.createChooser(send, "Share report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.Share)
        KButton("Save PDF", { pdf.launch("KEC-report-${ym}.pdf") }, Modifier.weight(1f), BtnKind.PRIMARY, KIcons.Download)
    }) {
        if (!r.hasData) {
            Text("Nothing was recorded this month.", style = MaterialTheme.typography.bodyMedium, color = c.ink3)
            return@KSheet
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.staggerIn(0)) {
            Ring(r.pct, r.target, 112.dp, 11.dp, caption = "${r.att}/${r.tot}")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Classes", style = MaterialTheme.typography.labelSmall, color = c.ink3)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KChip("${r.p} P", Tone.OK); KChip("${r.a} A", Tone.BAD)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (r.c > 0) KChip("${r.c} C"); if (r.d > 0) KChip("${r.d} D", Tone.DUTY)
                }
                Text("Target ${r.target}% \u00b7 ${plural(r.daysMarked, "day")} marked", style = MaterialTheme.typography.bodySmall, color = c.ink3)
            }
        }
        if (r.bio.total > 0) {
            Row(
                Modifier.fillMaxWidth().staggerIn(1), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Ring(r.bio.pct, r.bio.target, 64.dp, 7.dp, numberSize = 15)
                Column {
                    Text("Biometric", style = MaterialTheme.typography.titleSmall, color = c.ink)
                    Text("${r.bio.present} present \u00b7 ${r.bio.absent} absent", style = MaterialTheme.typography.bodySmall, color = c.ink3)
                    KChip(adviceText(r.bio.advice), adviceTone(r.bio.advice))
                }
            }
        }
        if (r.subjects.isNotEmpty()) {
            SectionTitle("Subjects")
            r.subjects.forEachIndexed { i, x ->
                val sj = db.subject(x.sid) ?: return@forEachIndexed
                Column(Modifier.fillMaxWidth().staggerIn(i + 2), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).background(parseColor(sj.color), androidx.compose.foundation.shape.CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text(sj.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 1)
                        Text(Core.fmtPct(x.pct) + "  ${x.att}/${x.tot}", style = MaterialTheme.typography.bodySmall, color = pctColor(x.pct, Core.targetOf(db, sj)))
                    }
                    ProgressBar(x.pct, Core.targetOf(db, sj), parseColor(sj.color))
                }
            }
        }
        if (r.holidays.isNotEmpty()) {
            SectionTitle("Holidays")
            r.holidays.forEach { (d, n) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(dateShort(d), Modifier.width(64.dp), style = MaterialTheme.typography.bodySmall, color = c.ink3)
                    Text(n, style = MaterialTheme.typography.bodyMedium, color = c.ink2)
                }
            }
        }
    }
}

/** Plain, readable A4 PDF made from the report text (no extra libraries). */
fun writeReportPdf(ctx: Context, uri: Uri, title: String, text: String): Boolean = try {
    val doc = PdfDocument()
    val pw = 595; val ph = 842; val margin = 48f
    val body = Paint().apply { textSize = 12f; typeface = Typeface.SERIF; color = 0xFF111111.toInt(); isAntiAlias = true }
    val head = Paint().apply { textSize = 20f; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); color = 0xFF111111.toInt(); isAntiAlias = true }
    val lines = ArrayList<String>()
    for (raw in text.split('\n')) {
        if (raw.isEmpty()) { lines.add(""); continue }
        var rest = raw
        while (rest.isNotEmpty()) {
            val n = body.breakText(rest, true, pw - 2 * margin, null).coerceAtLeast(1)
            lines.add(rest.substring(0, n)); rest = rest.substring(n)
        }
    }
    var page = 1
    var pg = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, page).create())
    var cv = pg.canvas
    cv.drawText(title, margin, margin + 8f, head)
    var y = margin + 40f
    for (ln in lines) {
        if (y > ph - margin) {
            doc.finishPage(pg); page++
            pg = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, page).create()); cv = pg.canvas; y = margin
        }
        cv.drawText(ln, margin, y, body)
        y += 18f
    }
    doc.finishPage(pg)
    val ok = ctx.contentResolver.openOutputStream(uri, "wt")?.use { doc.writeTo(it); true } ?: false
    doc.close()
    ok
} catch (e: Exception) { false }

// ====================================================================== month-start pop-up

@Composable
fun MonthPromptSheet(vm: KecViewModel, month: YearMonth, dismiss: () -> Unit) {
    val c = KecTheme.c
    val backup = rememberBackupActions(vm)
    val r = remember(vm.db, month) { Core.monthReport(vm.db, month) }
    val name = MONTHS_LONG[month.monthValue - 1]
    KSheet(null, dismiss, footer = { close ->
        KButton("Later", close, Modifier.weight(1f), BtnKind.GHOST)
        KButton("View report", { vm.sheet = Sheet.Report(month) }, Modifier.weight(1.4f), BtnKind.OUTLINE, KIcons.Report)
    }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(KIcons.Report, null, Modifier.size(46.dp).bob(), tint = c.gold)
            Text("Your $name report is ready", style = MaterialTheme.typography.titleLarge, color = c.ink, textAlign = TextAlign.Center)
            Text(
                (r.pct?.let { "You finished $name at ${Core.fmtPct(it)} (${r.att}/${r.tot} classes)." } ?: "Here is how $name went.") +
                    " A new month has started \u2014 a good time to back up your data.",
                style = MaterialTheme.typography.bodyMedium, color = c.ink2, textAlign = TextAlign.Center,
            )
        }
        KButton("Back up now (file)", { backup.exportFile() }, Modifier.fillMaxWidth(), BtnKind.PRIMARY, KIcons.Download)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KButton("Share", { backup.share() }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.Share, small = true)
            KButton("Copy", { backup.copy() }, Modifier.weight(1f), BtnKind.OUTLINE, KIcons.Copy, small = true)
        }
    }
}

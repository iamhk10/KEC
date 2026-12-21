package com.iamhk10.kec.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.iamhk10.kec.KecViewModel
import com.iamhk10.kec.Sheet
import com.iamhk10.kec.core.Backup
import com.iamhk10.kec.core.Core
import java.time.LocalDate

fun writeText(ctx: Context, uri: Uri, text: String): Boolean = try {
    ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
} catch (e: Exception) { false }

fun readText(ctx: Context, uri: Uri): String? = try {
    ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
} catch (e: Exception) { null }

/** Everything the "Backup & restore" section and the monthly pop-up can do. */
class BackupActions(
    val exportFile: () -> Unit,
    val importFile: () -> Unit,
    val exportCsv: () -> Unit,
    val share: () -> Unit,
    val copy: () -> Unit,
)

@Composable
fun rememberBackupActions(vm: KecViewModel): BackupActions {
    val ctx = LocalContext.current
    val stamp = LocalDate.now().toString()
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            if (writeText(ctx, uri, Backup.export(vm.db))) { vm.markBackedUp(); vm.toast("Backup saved") } else vm.toast("Couldn't save the backup")
        }
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.toast(if (writeText(ctx, uri, Core.toCSV(vm.db))) "CSV saved" else "Couldn't save the CSV")
    }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = readText(ctx, uri)
            if (text == null) vm.toast("Couldn't read that file") else {
                val r = Backup.parseImport(text)
                if (r.ok) vm.sheet = Sheet.ImportPreview(r) else vm.toast(r.error ?: "That doesn't look like a KEC backup")
            }
        }
    }
    return remember(exportJson, exportCsv, importFile) {
        BackupActions(
            exportFile = { exportJson.launch("KEC-backup-$stamp.json") },
            importFile = { importFile.launch(arrayOf("application/json", "text/plain", "*/*")) },
            exportCsv = { exportCsv.launch("KEC-attendance-$stamp.csv") },
            share = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, "KEC backup $stamp"); putExtra(Intent.EXTRA_TEXT, Backup.export(vm.db))
                }
                ctx.startActivity(Intent.createChooser(send, "Share backup").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                vm.markBackedUp()
            },
            copy = {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("KEC backup", Backup.export(vm.db)))
                vm.markBackedUp(); vm.toast("Backup copied to clipboard")
            },
        )
    }
}

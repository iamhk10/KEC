package com.iamhk10.kec

import android.app.Application
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.iamhk10.kec.core.*
import com.iamhk10.kec.data.Store
import com.iamhk10.kec.notify.Reminders
import com.iamhk10.kec.widget.KecWidget
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class Tab(val label: String, val title: String) {
    TODAY("Today", "Today"),
    TIMETABLE("Timetable", "Timetable"),
    STATS("Stats", "Subjects"),
    CALC("Calc", "Bunk & recovery"),
    MORE("More", "More"),
}

enum class StatsView { SUBJECTS, CALENDAR, INSIGHTS }
enum class CalcMode { LIVE, MANUAL, PLAN }

sealed interface Sheet {
    data class ClassMenu(val date: LocalDate, val item: PlanItem) : Sheet
    data class Swap(val date: LocalDate, val item: PlanItem) : Sheet
    data class Extra(val date: LocalDate) : Sheet
    data class Holiday(val date: LocalDate) : Sheet
    data class SubjectDetail(val id: String) : Sheet
    data class SubjectEdit(val id: String?) : Sheet
    data class EntryEdit(val day: Int, val id: String?) : Sheet
    data class CopyDay(val from: Int) : Sheet
    data class ImportPreview(val result: ImportResult) : Sheet
    data object About : Sheet
    data object Paste : Sheet
}

data class ConfirmRequest(
    val title: String,
    val message: String,
    val okLabel: String,
    val danger: Boolean = false,
    val onOk: () -> Unit,
)

class KecViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store = Store(app)

    var db by mutableStateOf(store.load())
        private set

    var tab by mutableStateOf(Tab.TODAY)
    var date by mutableStateOf(LocalDate.now())
    var ttDay by mutableStateOf(LocalDate.now().let { Core.dow(it).let { d -> if (d == 0) 1 else d } })
    var statsView by mutableStateOf(StatsView.SUBJECTS)
    var calMonth by mutableStateOf(LocalDate.now().withDayOfMonth(1))
    var calcMode by mutableStateOf(CalcMode.LIVE)
    var calcSid by mutableStateOf<String?>(null) // null = overall
    var calcTarget by mutableStateOf<Int?>(null)
    var manualAtt by mutableStateOf("")
    var manualTot by mutableStateOf("")
    var manualTarget by mutableStateOf(75)
    var plannerDate by mutableStateOf(LocalDate.now().plusDays(1))
    var sheet by mutableStateOf<Sheet?>(null)
    var confirm by mutableStateOf<ConfirmRequest?>(null)
    var nudgeDismissed by mutableStateOf(false)

    val snack = SnackbarHostState()

    private var prev: Db? = null
    private var saveJob: Job? = null

    init {
        manualTarget = db.settings.target
    }

    // ------------------------------------------------------------ state changes

    /** A user data edit: remembers the previous state so it can be undone. */
    fun commit(next: Db) {
        if (next == db) return
        prev = db
        db = next
        persist()
    }

    fun edit(fn: (Db) -> Db) = commit(fn(db))

    /** Settings-style change: saved, but not part of Undo. */
    fun silent(next: Db) {
        db = next
        persist()
    }

    fun setSettings(fn: (Settings) -> Settings) = silent(db.copy(settings = fn(db.settings)))

    fun undo() {
        val p = prev ?: return
        prev = null
        db = p
        persist()
    }

    fun replaceAll(next: Db) {
        prev = db
        db = next
        manualTarget = next.settings.target
        persist()
    }

    private fun persist() {
        saveJob?.cancel()
        val snapshot = db
        saveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(150)
            runCatching { store.save(snapshot) }
            runCatching { Reminders.reschedule(app) }
            runCatching { KecWidget().updateAll(app) }
        }
    }

    fun flush() {
        saveJob?.cancel()
        val snapshot = db
        runCatching { store.save(snapshot) }
    }

    // ------------------------------------------------------------ feedback

    fun toast(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        viewModelScope.launch {
            snack.currentSnackbarData?.dismiss()
            val r = snack.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (r == SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }

    fun toastUndo(message: String) = toast(message, "UNDO") { undo() }

    fun ask(req: ConfirmRequest) { confirm = req }

    // ------------------------------------------------------------ backup

    fun markBackedUp() = setSettings { it.copy(lastBackup = System.currentTimeMillis()) }

    fun needsBackupNudge(): Boolean {
        if (nudgeDismissed) return false
        if (Core.counts(db).marks < 5) return false
        return System.currentTimeMillis() - db.settings.lastBackup > 7L * 24 * 3600 * 1000
    }

    fun loadSample() {
        commit(Core.sampleData(LocalDate.now()))
        manualTarget = db.settings.target
    }
}

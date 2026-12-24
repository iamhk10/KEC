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
import com.iamhk10.kec.data.ProfilePhoto
import com.iamhk10.kec.data.Store
import com.iamhk10.kec.data.TemplateStore
import com.iamhk10.kec.data.UpdateChecker
import com.iamhk10.kec.data.UpdateState
import androidx.compose.ui.graphics.ImageBitmap
import android.net.Uri
import java.time.YearMonth
import com.iamhk10.kec.notify.Reminders
import com.iamhk10.kec.widget.KecWidget
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class Tab(val label: String, val title: String, val dock: String = label) {
    TODAY("Today", "Today", "Home"),
    TIMETABLE("Timetable", "Timetable", "Table"),
    STATS("Stats", "Subjects"),
    CALC("Calc", "Bunk & recovery"),
    GPA("GPA", "Grades"),
    MESS("Mess", "Hostel & fees"),
    MORE("More", "More"),
}

enum class StatsView(val label: String) { SUBJECTS("Subjects"), BIOMETRIC("Biometric"), CALENDAR("Calendar"), INSIGHTS("Insights"), REPORTS("Reports") }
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
    data object Profile : Sheet
    data object Setup : Sheet
    data class GpaSemester(val id: String) : Sheet
    data class SemesterStart(val then: () -> Unit) : Sheet
    data class Report(val month: YearMonth) : Sheet
    data class MonthPrompt(val month: YearMonth) : Sheet
    data object Paste : Sheet
    data class Fee(val id: String?, val kind: FeeKind = FeeKind.MESS) : Sheet
    data class MessDay(val date: LocalDate) : Sheet
    data object MessRange : Sheet
    data object MessMenu : Sheet
    data object Hub : Sheet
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

    var db by mutableStateOf(Core.uniqueColors(store.load()))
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
    /** Day (0 = Sunday) and meal (0..3) the menu editor opens on. */
    var menuDay by mutableStateOf(LocalDate.now().let { Mess.dayIndex(it) })
    var menuMeal by mutableStateOf(-1)
    var messMonth by mutableStateOf(LocalDate.now().withDayOfMonth(1))
    var sheet by mutableStateOf<Sheet?>(null)
    var confirm by mutableStateOf<ConfirmRequest?>(null)
    var nudgeDismissed by mutableStateOf(false)

    val snack = SnackbarHostState()

    private var prev: Db? = null
    private var saveJob: Job? = null

    /** Ready-made timetables bundled with the app. */
    val templates: List<Template> by lazy { TemplateStore.load(app) }

    fun templatesFor(level: String, branch: String): List<Template> =
        if (branch.isBlank()) emptyList() else templates.filter { Templates.matches(it, level, branch) }

    fun applyTemplate(t: Template) {
        val go = {
            commit(Templates.apply(db, t))
            toastUndo("Timetable loaded")
        }
        if (db.subjects.isEmpty()) go()
        else ask(ConfirmRequest("Load ${t.title}?", "This replaces your subjects and timetable. Attendance marks of the old subjects are removed (undo is available right after).", "Load", true) { go() })
    }

    /** Edits the GPA calculator data (saved straight away, not part of Undo). */
    fun editGpa(fn: (List<GpaSem>) -> List<GpaSem>) = silent(db.copy(gpa = fn(db.gpa)))

    var photo by mutableStateOf<ImageBitmap?>(null)
        private set
    var update by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    init {
        manualTarget = db.settings.target
        viewModelScope.launch(Dispatchers.IO) { photo = ProfilePhoto.load(app) }
    }

    // ------------------------------------------------------------ profile photo / updates

    fun setPhoto(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            if (ProfilePhoto.save(app, uri)) { photo = ProfilePhoto.load(app); toast("Profile photo updated") }
            else toast("Could not use that picture")
        }
    }

    fun removePhoto() {
        ProfilePhoto.delete(app)
        photo = null
    }

    fun checkUpdate() {
        if (update is UpdateState.Checking) return
        update = UpdateState.Checking
        viewModelScope.launch { update = UpdateChecker.check() }
    }

    // ------------------------------------------------------------ first-mark question, monthly popup

    /** Runs [action]; but the very first time, asks "when did the semester start?" before anything is marked. */
    fun guardFirstMark(action: () -> Unit) {
        if (Core.needsSemesterPrompt(db)) sheet = Sheet.SemesterStart(action) else action()
    }

    fun saveSemester(start: LocalDate?, end: LocalDate?) {
        setSettings { it.copy(semStart = start ?: it.semStart, semEnd = end ?: it.semEnd, semPrompted = true) }
    }

    /** Called when the app opens: once per new month, offer last month's report and a backup. */
    fun maybeMonthlyPrompt() {
        val now = YearMonth.now()
        val key = now.toString()
        val s = db.settings
        if (s.lastMonthPrompt == key) return
        val prevMonth = now.minusMonths(1)
        val hasHistory = Core.monthReport(db, prevMonth).hasData
        setSettings { it.copy(lastMonthPrompt = key) }
        if (hasHistory && sheet == null) sheet = Sheet.MonthPrompt(prevMonth)
    }

    // ------------------------------------------------------------ state changes

    /** A user data edit: remembers the previous state so it can be undone. */
    fun commit(next: Db) {
        val fixed = Core.uniqueColors(next)
        if (fixed == db) return
        prev = db
        db = fixed
        persist()
    }

    fun edit(fn: (Db) -> Db) = commit(fn(db))

    /** Settings-style change: saved, but not part of Undo. */
    fun silent(next: Db) {
        db = Core.uniqueColors(next)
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
        db = Core.uniqueColors(next)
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

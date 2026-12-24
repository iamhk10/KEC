package com.iamhk10.kec.core

import java.time.LocalDate

/** Attendance status of one class. P=present, A=absent, C=cancelled, D=duty/medical leave. */
enum class Status(val code: String) {
    P("P"), A("A"), C("C"), D("D");

    companion object {
        fun of(s: String?): Status? = entries.firstOrNull { it.code == s }
    }
}

enum class ThemeMode { LIGHT, AMOLED }

enum class Accent(val id: String) {
    INK("ink"), MAROON("maroon"), FOREST("forest"), SAFFRON("saffron"), PLUM("plum");

    companion object {
        fun of(s: String?): Accent? = entries.firstOrNull { it.id == s }
    }
}

/** Times are minutes since midnight. Default lunch: 1:20 PM \u2013 2:00 PM (40 minutes). */
data class Lunch(val on: Boolean = true, val start: Int = 13 * 60 + 20, val end: Int = 14 * 60)

data class Settings(
    val theme: ThemeMode = ThemeMode.LIGHT,
    val accent: Accent = Accent.INK,
    val target: Int = 75,
    val lunch: Lunch = Lunch(),
    /** Working weekdays, 0 = Sunday ... 6 = Saturday (same numbering as the web version). */
    val days: List<Int> = listOf(1, 2, 3, 4, 5, 6),
    val semStart: LocalDate? = null,
    val semEnd: LocalDate? = null,
    /** Length of one lecture in minutes (two lectures back-to-back = 100). */
    val periodLen: Int = 50,
    /** Length of one lab session in minutes. */
    val labLen: Int = 180,
    val dutyCounts: Boolean = true,
    val h24: Boolean = false,
    val anim: Boolean = true,
    val haptics: Boolean = true,
    val name: String = "",
    val nick: String = "",
    val roll: String = "",
    val reg: String = "",
    val branch: String = "",
    val college: String = "",
    /** Institution level id: engg, poly, iti, iit, other (see Branches). */
    val level: String = "",
    val semester: String = "",
    val section: String = "",
    /** Id of the grade scale used by the GPA calculator (see Gpa.SCALES). */
    val gradeScale: String = "o10",
    /** CGPA x factor = approximate percentage (9.5 is the usual AICTE / university rule). */
    val pctFactor: Double = 9.5,
    /** Id of the ready-made timetable that was loaded (informational). */
    val templateId: String = "",
    /** Hostel student: shows the Mess tab (meals, leave, fees). */
    val hostel: Boolean = false,
    /** Big numbers as bold serif text instead of LED dots. */
    val serifDigits: Boolean = false,
    /** Days with no mess mark count as "ate" (so only exceptions need to be noted). */
    val messAssumeAte: Boolean = true,
    /** Whether official holidays / medical leave / personal leave use up paid mess days. All off = they extend the cover. */
    val messCountHoliday: Boolean = false,
    val messCountMedical: Boolean = false,
    val messCountPersonal: Boolean = false,
    /** Default number of days one mess payment covers. */
    val messPayDays: Int = 180,
    /** Warn this many days before the next mess payment is due. */
    val messRemind: Int = 7,
    /** Meal windows in minutes since midnight: "start-end" for breakfast, lunch, snacks, dinner. */
    val messTimes: String = Mess.DEFAULT_TIMES,
    val bioTarget: Int = 75,
    /** The \"when did the semester start?\" question has been asked (or answered). */
    val semPrompted: Boolean = false,
    /** yyyy-MM of the last monthly report / backup pop-up. */
    val lastMonthPrompt: String = "",
    val lastBackup: Long = 0L,
    val created: Long = System.currentTimeMillis(),
    // Android-only
    val remindDaily: Boolean = false,
    val remindDailyAt: Int = 17 * 60,
    val remindClass: Boolean = false,
    val remindClassBefore: Int = 10,
)

enum class SubjectKind { LECTURE, LAB }

data class Subject(
    val id: String,
    val name: String,
    val code: String = "",
    val teacher: String = "",
    val color: String = "#c0392b",
    /** Per-subject target; null = use the global target. */
    val target: Int? = null,
    /** Attendance carried over from before the app was used. */
    val baseAtt: Int = 0,
    val baseTot: Int = 0,
    val kind: SubjectKind = SubjectKind.LECTURE,
    /** How many attendance one lab session gives. */
    val labW: Int = 1,
)

/** One timetable slot on a weekday. [w] = how many classes it counts as (lab / double period). */
data class Entry(
    val id: String,
    val sid: String,
    val start: Int,
    val end: Int,
    val room: String = "",
    val w: Int = 1,
)

/** A mark on a timetable slot for a specific date. [st] == null means "swapped but not marked yet". */
data class Slot(val sid: String, val st: Status?, val w: Int = 1, val start: Int? = null, val end: Int? = null)

/** A class outside the timetable (makeup / extra). */
data class Extra(val id: String, val sid: String, val st: Status, val w: Int = 1, val start: Int? = null, val end: Int? = null)

/** Biometric (fingerprint) punch of one day: present / absent, with optional in & out times. */
data class Bio(val present: Boolean, val inAt: Int? = null, val outAt: Int? = null)

data class DayRecord(
    val slots: Map<String, Slot> = emptyMap(),
    val extras: List<Extra> = emptyList(),
    val note: String = "",
    val holiday: String = "",
    val bio: Bio? = null,
) {
    val isEmpty: Boolean get() = slots.isEmpty() && extras.isEmpty() && note.isEmpty() && holiday.isEmpty() && bio == null
}

data class Db(
    val settings: Settings = Settings(),
    val subjects: List<Subject> = emptyList(),
    /** Always has keys 0..6. */
    val timetable: Map<Int, List<Entry>> = (0..6).associateWith { emptyList() },
    val records: Map<LocalDate, DayRecord> = emptyMap(),
    val gpa: List<GpaSem> = emptyList(),
    val fees: List<FeePayment> = emptyList(),
    val messDays: Map<LocalDate, MessStatus> = emptyMap(),
    /** Weekly mess menu: weekday 0 (Sunday) .. 6 (Saturday). */
    val menu: Map<Int, MessMenuDay> = emptyMap(),
) {
    fun subject(id: String?): Subject? = subjects.firstOrNull { it.id == id }
}

enum class ItemKind { SLOT, EXTRA }

/** One row of a day, as the Today screen shows it. */
data class PlanItem(
    val key: String,
    val kind: ItemKind,
    val sid: String,
    val origSid: String,
    val start: Int?,
    val end: Int?,
    val room: String,
    val w: Int,
    val st: Status?,
    val swapped: Boolean = false,
    val orphan: Boolean = false,
)

data class DayPlan(
    val date: LocalDate,
    val working: Boolean,
    val holiday: String,
    val note: String,
    val items: List<PlanItem>,
    /** Sunday is always a weekly holiday: nothing can be marked or edited on it. */
    val sunday: Boolean = false,
)

enum class AdviceState { NONE, SAFE, EDGE, LOW }

/** [need] is null when recovery is impossible (target 100 %). */
data class Advice(val state: AdviceState, val bunk: Int = 0, val need: Int? = 0)

data class Stat(
    val att: Int,
    val tot: Int,
    val p: Int,
    val a: Int,
    val c: Int,
    val d: Int,
    val target: Int,
) {
    val pct: Double? get() = if (tot > 0) att * 100.0 / tot else null
    val advice: Advice get() = Core.advice(att, tot, target)
}

data class Summary(val per: Map<String, Stat>, val overall: Stat)

data class HistPoint(val date: LocalDate, val att: Int, val tot: Int, val pct: Double)

data class Projection(
    val rem: Int,
    val finalIfAll: Double?,
    val finalIfNone: Double?,
    val reachable: Boolean,
    val canMiss: Int,
    val mustAttend: Int,
    val target: Int,
)

data class PlannerRow(val sid: String, val n: Int, val before: Double?, val afterMiss: Double?, val afterAttend: Double?, val target: Int, val ok: Boolean)

data class Planner(val plan: DayPlan, val rows: List<PlannerRow>, val classes: Int, val overallAfter: Double?, val allSafe: Boolean)

data class Validation(val ok: Boolean, val error: String? = null, val warnings: List<String> = emptyList())

data class DayCounts(val p: Int, val a: Int, val c: Int, val holiday: Boolean) {
    val any: Boolean get() = p + a + c > 0
}

enum class DayStatus { HOLIDAY, CANCELLED, NOTE, FULL, NONE, PART }

data class RangeStats(val p: Int, val a: Int) {
    val tot: Int get() = p + a
    val pct: Double? get() = if (tot > 0) p * 100.0 / tot else null
}

data class Counts(val subjects: Int, val entries: Int, val days: Int, val marks: Int)

/** Biometric attendance totals. Only working, non-holiday days with a punch recorded are counted. */
data class BioStat(val present: Int, val absent: Int, val target: Int) {
    val total: Int get() = present + absent
    val pct: Double? get() = if (total > 0) present * 100.0 / total else null
    val advice: Advice get() = Core.advice(present, total, target)
}

data class SubjectMonth(val sid: String, val p: Int, val a: Int, val c: Int, val d: Int, val att: Int, val tot: Int) {
    val pct: Double? get() = if (tot > 0) att * 100.0 / tot else null
}

data class MonthReport(
    val month: java.time.YearMonth,
    val att: Int,
    val tot: Int,
    val p: Int,
    val a: Int,
    val c: Int,
    val d: Int,
    val subjects: List<SubjectMonth>,
    val bio: BioStat,
    val holidays: List<Pair<LocalDate, String>>,
    val daysMarked: Int,
    val target: Int,
) {
    val pct: Double? get() = if (tot > 0) att * 100.0 / tot else null
    val hasData: Boolean get() = tot > 0 || c > 0 || bio.total > 0 || holidays.isNotEmpty()
}


/** One course in a semester of the GPA calculator. [gp] = grade points the user earned (e.g. 8.0). */
data class GpaCourse(val id: String, val name: String = "", val credits: Double = 3.0, val grade: String = "", val gp: Double = 0.0, val graded: Boolean = false)

/**
 * One semester. Either a list of [courses] (SGPA is computed) or, when [courses] is empty and [quickSgpa] is set,
 * just the SGPA and total credits typed in directly (handy for old semesters).
 */
data class GpaSem(
    val id: String,
    val name: String,
    val courses: List<GpaCourse> = emptyList(),
    val quickSgpa: Double? = null,
    val quickCredits: Double? = null,
)


// ---------------------------------------------------------------- hostel: mess & fees

enum class FeeKind(val label: String) { MESS("Mess fee"), MAINTENANCE("Maintenance fee"), OTHER("Other fee") }

/**
 * A fee the student paid. Amount, UTR and date are all optional. For a mess fee, [from] is the first day it covers
 * and [days] how many mess days it pays for (usually 180).
 */
data class FeePayment(
    val id: String,
    val kind: FeeKind = FeeKind.MESS,
    val amount: Double? = null,
    val utr: String = "",
    val paidOn: LocalDate? = null,
    val from: LocalDate? = null,
    val days: Int = 180,
    val note: String = "",
)

/** What the student noted for one day in the mess. */
enum class MessStatus(val label: String) { ATE("Ate in mess"), HOLIDAY("Official holiday"), MEDICAL("Medical leave"), PERSONAL("Personal leave") }

/** What is served on one weekday. */
data class MessMenuDay(val breakfast: String = "", val lunch: String = "", val snacks: String = "", val dinner: String = "") {
    val isEmpty: Boolean get() = breakfast.isEmpty() && lunch.isEmpty() && snacks.isEmpty() && dinner.isEmpty()
}

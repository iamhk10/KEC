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

/** Times are minutes since midnight. */
data class Lunch(val on: Boolean = true, val start: Int = 13 * 60, val end: Int = 13 * 60 + 45)

data class Settings(
    val theme: ThemeMode = ThemeMode.LIGHT,
    val accent: Accent = Accent.INK,
    val target: Int = 75,
    val lunch: Lunch = Lunch(),
    /** Working weekdays, 0 = Sunday ... 6 = Saturday (same numbering as the web version). */
    val days: List<Int> = listOf(1, 2, 3, 4, 5, 6),
    val semStart: LocalDate? = null,
    val semEnd: LocalDate? = null,
    val periodLen: Int = 50,
    val dutyCounts: Boolean = true,
    val h24: Boolean = false,
    val anim: Boolean = true,
    val haptics: Boolean = true,
    val name: String = "",
    val lastBackup: Long = 0L,
    val created: Long = System.currentTimeMillis(),
    // Android-only
    val remindDaily: Boolean = false,
    val remindDailyAt: Int = 17 * 60,
    val remindClass: Boolean = false,
    val remindClassBefore: Int = 10,
)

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

data class DayRecord(
    val slots: Map<String, Slot> = emptyMap(),
    val extras: List<Extra> = emptyList(),
    val note: String = "",
    val holiday: String = "",
) {
    val isEmpty: Boolean get() = slots.isEmpty() && extras.isEmpty() && note.isEmpty() && holiday.isEmpty()
}

data class Db(
    val settings: Settings = Settings(),
    val subjects: List<Subject> = emptyList(),
    /** Always has keys 0..6. */
    val timetable: Map<Int, List<Entry>> = (0..6).associateWith { emptyList() },
    val records: Map<LocalDate, DayRecord> = emptyMap(),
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

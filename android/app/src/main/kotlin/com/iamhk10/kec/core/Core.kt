package com.iamhk10.kec.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.floor
import kotlin.random.Random

/**
 * Pure attendance logic (no Android, no I/O). A direct port of the web version's core.js, so a backup
 * from the website imports into the app and the maths is identical. Every "mutation" returns a new [Db].
 */
object Core {
    const val MAX_SUBJECTS = 60
    const val INF = -1

    val SUBJECT_COLORS = listOf(
        "#E8590C", "#7048E8", "#1C7ED6", "#0CA678", "#D6336C", "#F59F00", "#37B24D", "#AE3EC9",
        "#E03131", "#1098AD", "#4263EB", "#C2255C", "#F76707", "#2F9E44", "#5C7CFA", "#FA5252",
    )
    val DAY_NAMES = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
    val DAY_SHORT = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

    private val HEX = Regex("^#[0-9a-fA-F]{6}$")

    // ------------------------------------------------------------------ utils

    fun uid(): String =
        java.lang.Long.toString(Random.nextLong(1L, Long.MAX_VALUE), 36).take(8) +
            System.currentTimeMillis().toString(36).takeLast(4)

    fun weight(w: Int?): Int = if (w != null && w in 1..6) w else 1

    /** 0 = Sunday ... 6 = Saturday. */
    fun dow(d: LocalDate): Int = d.dayOfWeek.value % 7

    fun daysBetween(a: LocalDate, b: LocalDate): Int = ChronoUnit.DAYS.between(a, b).toInt()

    fun fmtTime(min: Int, h24: Boolean): String {
        val m = ((min % 1440) + 1440) % 1440
        val h = m / 60
        val mm = m % 60
        if (h24) return String.format(Locale.ROOT, "%02d:%02d", h, mm)
        val h12 = if (h % 12 == 0) 12 else h % 12
        return String.format(Locale.ROOT, "%d:%02d %s", h12, mm, if (h < 12) "AM" else "PM")
    }

    fun fmtPct(p: Double?): String {
        if (p == null || p.isNaN()) return "—"
        val v = floor(p * 10 + 1e-9) / 10 // truncate: never round up across a threshold
        return if (v == floor(v)) v.toLong().toString() + "%" else String.format(Locale.ROOT, "%.1f%%", v)
    }

    // ------------------------------------------------------------------ maths

    fun advice(att: Int, tot: Int, t: Int): Advice {
        if (tot <= 0) return Advice(AdviceState.NONE, 0, 0)
        if (att * 100 >= t * tot) {
            val bunk = (100 * att - t * tot) / t
            return Advice(if (bunk >= 1) AdviceState.SAFE else AdviceState.EDGE, bunk, 0)
        }
        if (t >= 100) return Advice(AdviceState.LOW, 0, null)
        val num = t * tot - 100 * att
        val den = 100 - t
        return Advice(AdviceState.LOW, 0, (num + den - 1) / den)
    }

    fun whatIf(att: Int, tot: Int, attend: Int, miss: Int): Double? {
        val a = att + attend
        val t = tot + attend + miss
        return if (t > 0) a * 100.0 / t else null
    }

    fun targetOf(db: Db, s: Subject?): Int = s?.target ?: db.settings.target

    private class Tally(var att: Int, var tot: Int) {
        var p = 0
        var a = 0
        var c = 0
        var d = 0
    }

    private fun applyItem(t: Tally, st: Status?, w: Int, dutyCounts: Boolean) {
        if (st == null) return
        val ww = weight(w)
        when (st) {
            Status.P -> { t.p += ww; t.att += ww; t.tot += ww }
            Status.A -> { t.a += ww; t.tot += ww }
            Status.C -> t.c += ww
            Status.D -> { t.d += ww; if (dutyCounts) { t.att += ww; t.tot += ww } }
        }
    }

    private inline fun forEachItem(db: Db, cb: (LocalDate, String, Status?, Int) -> Unit) {
        for ((date, rec) in db.records) {
            if (isSunday(date)) continue
            if (rec.holiday.isEmpty()) for (s in rec.slots.values) cb(date, s.sid, s.st, s.w)
            for (e in rec.extras) cb(date, e.sid, e.st, e.w)
        }
    }

    fun summary(db: Db): Summary {
        val t = HashMap<String, Tally>()
        for (s in db.subjects) t[s.id] = Tally(s.baseAtt, s.baseTot)
        forEachItem(db) { _, sid, st, w -> t[sid]?.let { applyItem(it, st, w, db.settings.dutyCounts) } }
        val per = LinkedHashMap<String, Stat>()
        var att = 0; var tot = 0; var p = 0; var a = 0; var c = 0; var d = 0
        for (s in db.subjects) {
            val x = t.getValue(s.id)
            per[s.id] = Stat(x.att, x.tot, x.p, x.a, x.c, x.d, targetOf(db, s))
            att += x.att; tot += x.tot; p += x.p; a += x.a; c += x.c; d += x.d
        }
        return Summary(per, Stat(att, tot, p, a, c, d, db.settings.target))
    }

    /** Running attendance % of one subject over time (for the trend chart). */
    fun history(db: Db, sid: String): List<HistPoint> {
        val s = db.subject(sid) ?: return emptyList()
        val acc = Tally(s.baseAtt, s.baseTot)
        val out = ArrayList<HistPoint>()
        for (date in db.records.keys.sorted()) {
            if (isSunday(date)) continue
            val rec = db.records.getValue(date)
            val before = acc.tot
            if (rec.holiday.isEmpty()) for (sl in rec.slots.values) if (sl.sid == sid) applyItem(acc, sl.st, sl.w, db.settings.dutyCounts)
            for (e in rec.extras) if (e.sid == sid) applyItem(acc, e.st, e.w, db.settings.dutyCounts)
            if (acc.tot != before && acc.tot > 0) out.add(HistPoint(date, acc.att, acc.tot, acc.att * 100.0 / acc.tot))
        }
        return out
    }

    // ------------------------------------------------------------------ a day

    fun isSunday(d: LocalDate): Boolean = d.dayOfWeek == java.time.DayOfWeek.SUNDAY

    /** Sunday is never a working day, whatever the settings say. */
    fun isWorking(db: Db, date: LocalDate): Boolean = !isSunday(date) && dow(date) in db.settings.days

    fun dayPlan(db: Db, date: LocalDate): DayPlan {
        if (isSunday(date)) return DayPlan(date, false, "", "", emptyList(), sunday = true)
        val rec = db.records[date] ?: DayRecord()
        val working = isWorking(db, date)
        val items = ArrayList<PlanItem>()
        val used = HashSet<String>()
        if (working) {
            for (e in db.timetable[dow(date)].orEmpty()) {
                val r = rec.slots[e.id]
                used.add(e.id)
                items.add(
                    PlanItem(
                        key = e.id, kind = ItemKind.SLOT, sid = r?.sid ?: e.sid, origSid = e.sid,
                        start = e.start, end = e.end, room = e.room, w = if (r != null) weight(r.w) else weight(e.w),
                        st = r?.st, swapped = r != null && r.sid != e.sid,
                    ),
                )
            }
        }
        // marks whose timetable slot no longer exists (or the day was switched off) stay visible and clearable
        for ((k, r) in rec.slots) {
            if (k in used) continue
            items.add(
                PlanItem(
                    key = k, kind = ItemKind.SLOT, sid = r.sid, origSid = r.sid, start = r.start, end = r.end, room = "",
                    w = weight(r.w), st = r.st, swapped = false, orphan = true,
                ),
            )
        }
        for (e in rec.extras) {
            items.add(
                PlanItem(
                    key = e.id, kind = ItemKind.EXTRA, sid = e.sid, origSid = e.sid, start = e.start, end = e.end,
                    room = "", w = weight(e.w), st = e.st,
                ),
            )
        }
        items.sortBy { it.start ?: 9999 }
        return DayPlan(date, working, rec.holiday, rec.note, items)
    }

    private fun editRecord(db: Db, date: LocalDate, fn: (DayRecord) -> DayRecord): Db {
        if (isSunday(date)) return db
        val next = fn(db.records[date] ?: DayRecord())
        val recs = db.records.toMutableMap()
        if (next.isEmpty) recs.remove(date) else recs[date] = next
        return db.copy(records = recs)
    }

    fun setStatus(db: Db, date: LocalDate, item: PlanItem, st: Status?): Db = editRecord(db, date) { rec ->
        if (item.kind == ItemKind.EXTRA) {
            val i = rec.extras.indexOfFirst { it.id == item.key }
            when {
                i < 0 -> rec
                st != null -> rec.copy(extras = rec.extras.mapIndexed { idx, x -> if (idx == i) x.copy(st = st) else x })
                else -> rec.copy(extras = rec.extras.filterIndexed { idx, _ -> idx != i })
            }
        } else if (st != null) {
            rec.copy(slots = rec.slots + (item.key to Slot(item.sid, st, item.w, item.start, item.end)))
        } else if (item.swapped) {
            rec.copy(slots = rec.slots + (item.key to Slot(item.sid, null, item.w, item.start, item.end)))
        } else {
            rec.copy(slots = rec.slots - item.key)
        }
    }

    /** Marks every unmarked class of the day. Returns the new db and how many were marked. */
    fun markAll(db: Db, date: LocalDate, st: Status): Pair<Db, Int> {
        val plan = dayPlan(db, date)
        if (plan.holiday.isNotEmpty()) return db to 0
        var cur = db
        var n = 0
        for (item in plan.items) if (item.st == null) { cur = setStatus(cur, date, item, st); n++ }
        return cur to n
    }

    fun swapSlot(db: Db, date: LocalDate, item: PlanItem, newSid: String): Db = editRecord(db, date) { rec ->
        if (item.kind == ItemKind.EXTRA) {
            rec.copy(extras = rec.extras.map { if (it.id == item.key) it.copy(sid = newSid) else it })
        } else if (newSid == item.origSid && item.st == null) {
            rec.copy(slots = rec.slots - item.key)
        } else {
            rec.copy(slots = rec.slots + (item.key to Slot(newSid, item.st, item.w, item.start, item.end)))
        }
    }

    fun setNote(db: Db, date: LocalDate, note: String): Db = editRecord(db, date) { it.copy(note = note.trim().take(300)) }

    fun setHoliday(db: Db, date: LocalDate, name: String): Db = editRecord(db, date) {
        it.copy(holiday = if (name.isBlank()) "" else name.trim().take(60))
    }

    fun holidayRange(db: Db, from: LocalDate, to: LocalDate, name: String, onlyWorking: Boolean): Pair<Db, Int> {
        if (to.isBefore(from)) return db to 0
        val n = minOf(daysBetween(from, to) + 1, 200)
        var cur = db
        var c = 0
        for (i in 0 until n) {
            val d = from.plusDays(i.toLong())
            if (isSunday(d) || (onlyWorking && !isWorking(cur, d))) continue
            cur = setHoliday(cur, d, name.ifBlank { "Holiday" })
            c++
        }
        return cur to c
    }

    fun addExtra(db: Db, date: LocalDate, sid: String, st: Status, w: Int, start: Int?, end: Int?): Db =
        editRecord(db, date) { it.copy(extras = it.extras + Extra(uid(), sid, st, weight(w), start, end)) }

    // ------------------------------------------------------------------ subjects

    fun nextColor(db: Db): String {
        val used = db.subjects.map { it.color.lowercase() }.toSet()
        return SUBJECT_COLORS.firstOrNull { it.lowercase() !in used } ?: SUBJECT_COLORS[db.subjects.size % SUBJECT_COLORS.size]
    }

    /** Gives every subject its own colour: a subject that repeats an earlier subject's colour gets the next unused one. */
    fun uniqueColors(db: Db): Db {
        val seen = HashSet<String>()
        var changed = false
        val out = ArrayList<Subject>(db.subjects.size)
        for (s in db.subjects) {
            var col = s.color
            if (!seen.add(col.lowercase())) {
                val free = SUBJECT_COLORS.firstOrNull { it.lowercase() !in seen }
                if (free != null) { col = free; seen.add(free.lowercase()); changed = true }
            }
            out.add(if (col == s.color) s else s.copy(color = col))
        }
        return if (changed) db.copy(subjects = out) else db
    }

    fun cleanSubject(s: Subject, fallbackColor: String): Subject? {
        val name = s.name.trim().take(50)
        if (name.isEmpty()) return null
        val bt = maxOf(0, s.baseTot)
        val ba = minOf(maxOf(0, s.baseAtt), bt)
        return Subject(
            id = s.id.trim().take(40).ifEmpty { uid() },
            name = name,
            code = s.code.trim().take(14),
            teacher = s.teacher.trim().take(40),
            color = if (HEX.matches(s.color)) s.color else fallbackColor,
            target = s.target?.takeIf { it >= 1 }?.coerceIn(1, 100),
            baseAtt = ba,
            baseTot = bt,
            kind = s.kind,
            labW = s.labW.coerceIn(1, 6),
        )
    }

    fun addSubject(db: Db, s: Subject): Pair<Db, Subject?> {
        if (db.subjects.size >= MAX_SUBJECTS) return db to null
        val clean = cleanSubject(s.copy(id = uid()), nextColor(db)) ?: return db to null
        return db.copy(subjects = db.subjects + clean) to clean
    }

    fun updateSubject(db: Db, s: Subject): Db {
        val i = db.subjects.indexOfFirst { it.id == s.id }
        if (i < 0) return db
        val clean = cleanSubject(s, db.subjects[i].color) ?: return db
        return db.copy(subjects = db.subjects.mapIndexed { idx, x -> if (idx == i) clean else x })
    }

    fun deleteSubject(db: Db, id: String): Db {
        val tt = db.timetable.mapValues { (_, list) -> list.filter { it.sid != id } }
        val recs = LinkedHashMap<LocalDate, DayRecord>()
        for ((date, rec) in db.records) {
            val next = rec.copy(
                slots = rec.slots.filterValues { it.sid != id },
                extras = rec.extras.filter { it.sid != id },
            )
            if (!next.isEmpty) recs[date] = next
        }
        return db.copy(subjects = db.subjects.filter { it.id != id }, timetable = tt, records = recs)
    }

    // ------------------------------------------------------------------ timetable

    /** Minutes a timetable entry of [s] takes: a lab is one long session, lectures are [count] x lecture length. */
    fun entryLength(db: Db, s: Subject?, count: Int): Int =
        if (s?.kind == SubjectKind.LAB) db.settings.labLen else db.settings.periodLen * weight(count)

    /** Attendance an entry gives: one lab session gives the subject's lab weight, N lectures give N. */
    fun entryWeight(s: Subject?, count: Int): Int = if (s?.kind == SubjectKind.LAB) weight(s.labW) else weight(count)

    /** Next free slot of [len] minutes: after the last class of the day, never crossing the lunch break. */
    fun suggestSlot(db: Db, day: Int, len: Int = db.settings.periodLen): Pair<Int, Int> {
        val arr = db.timetable[day].orEmpty()
        val l = db.settings.lunch
        var start = if (arr.isNotEmpty()) arr.maxOf { it.end } else 10 * 60
        if (l.on && start >= l.start && start < l.end) start = l.end
        var end = start + len
        if (l.on && start < l.start && end > l.start) { start = l.end; end = start + len }
        start = start.coerceIn(0, 1438)
        end = end.coerceIn(start + 1, 1439)
        return start to end
    }

    fun validateEntry(db: Db, day: Int, start: Int, end: Int, ignoreId: String?): Validation {
        if (end <= start) return Validation(false, "End time must be after the start time.")
        val warns = ArrayList<String>()
        for (o in db.timetable[day].orEmpty()) {
            if (o.id == ignoreId) continue
            if (start < o.end && end > o.start) {
                warns.add("Overlap: " + (db.subject(o.sid)?.name ?: "class") + " (" + fmtTime(o.start, true) + "–" + fmtTime(o.end, true) + ")")
            }
        }
        val l = db.settings.lunch
        if (l.on && start < l.end && end > l.start) warns.add("Overlaps the lunch break")
        return Validation(true, null, warns)
    }

    private fun sorted(list: List<Entry>) = list.sortedBy { it.start }

    fun addEntry(db: Db, day: Int, sid: String, start: Int, end: Int, room: String, w: Int): Db {
        val e = Entry(uid(), sid, start, end, room.trim().take(20), weight(w))
        return db.copy(timetable = db.timetable + (day to sorted(db.timetable[day].orEmpty() + e)))
    }

    fun updateEntry(db: Db, day: Int, id: String, sid: String, start: Int, end: Int, room: String, w: Int): Db {
        val list = db.timetable[day].orEmpty()
        if (list.none { it.id == id }) return db
        val next = list.map { if (it.id == id) Entry(id, sid, start, end, room.trim().take(20), weight(w)) else it }
        return db.copy(timetable = db.timetable + (day to sorted(next)))
    }

    fun deleteEntry(db: Db, day: Int, id: String): Db =
        db.copy(timetable = db.timetable + (day to db.timetable[day].orEmpty().filter { it.id != id }))

    fun clearDay(db: Db, day: Int): Db = db.copy(timetable = db.timetable + (day to emptyList()))

    fun copyDay(db: Db, from: Int, to: Int): Db =
        db.copy(timetable = db.timetable + (to to db.timetable[from].orEmpty().map { it.copy(id = uid()) }))

    // ------------------------------------------------------------------ semester projection & planner

    /** Timetable classes still to come from [from] up to the semester end (holidays excluded). */
    fun remaining(db: Db, from: LocalDate, sid: String?): Int? {
        val end = db.settings.semEnd ?: return null
        if (from.isAfter(end)) return 0
        val days = minOf(daysBetween(from, end) + 1, 600)
        var n = 0
        for (i in 0 until days) {
            val d = from.plusDays(i.toLong())
            val rec = db.records[d]
            if (rec != null && rec.holiday.isNotEmpty()) continue
            if (!isWorking(db, d)) continue
            for (e in db.timetable[dow(d)].orEmpty()) {
                if (rec != null && rec.slots.containsKey(e.id)) continue
                if (sid == null || e.sid == sid) n += weight(e.w)
            }
        }
        return n
    }

    fun projection(db: Db, sid: String?, from: LocalDate, targetOverride: Int? = null): Projection? {
        val rem = remaining(db, from, sid) ?: return null
        val sum = summary(db)
        val st = (if (sid != null) sum.per[sid] else sum.overall) ?: return null
        val t = targetOverride ?: st.target
        val total = st.tot + rem
        val maxMiss = Math.floorDiv(100 * (st.att + rem) - t * total, 100)
        val canMiss = maxMiss.coerceIn(0, rem)
        return Projection(
            rem = rem,
            finalIfAll = if (total > 0) (st.att + rem) * 100.0 / total else null,
            finalIfNone = if (total > 0) st.att * 100.0 / total else null,
            reachable = maxMiss >= 0,
            canMiss = canMiss,
            mustAttend = rem - canMiss,
            target = t,
        )
    }

    fun plannerFor(db: Db, date: LocalDate): Planner {
        val plan = dayPlan(db, date)
        val sum = summary(db)
        val counts = LinkedHashMap<String, Int>()
        if (plan.holiday.isEmpty()) for (item in plan.items) if (item.st == null) counts[item.sid] = (counts[item.sid] ?: 0) + item.w
        val rows = counts.mapNotNull { (sid, n) ->
            val st = sum.per[sid] ?: return@mapNotNull null
            PlannerRow(
                sid, n, st.pct, whatIf(st.att, st.tot, 0, n), whatIf(st.att, st.tot, n, 0), st.target,
                st.att * 100 >= st.target * (st.tot + n),
            )
        }
        val n = rows.sumOf { it.n }
        val o = sum.overall
        return Planner(plan, rows, n, whatIf(o.att, o.tot, 0, n), rows.all { it.ok })
    }

    // ------------------------------------------------------------------ calendar & streak

    fun dayCounts(db: Db, date: LocalDate): DayCounts {
        if (isSunday(date)) return DayCounts(0, 0, 0, true)
        val rec = db.records[date] ?: return DayCounts(0, 0, 0, false)
        if (rec.holiday.isNotEmpty()) return DayCounts(0, 0, 0, true)
        var p = 0; var a = 0; var c = 0
        val all = rec.slots.values.map { it.st to it.w } + rec.extras.map { it.st to it.w }
        for ((st, w) in all) {
            if (st == null) continue
            val ww = weight(w)
            when {
                st == Status.P || (st == Status.D && db.settings.dutyCounts) -> p += ww
                st == Status.A -> a += ww
                else -> c += ww
            }
        }
        return DayCounts(p, a, c, false)
    }

    fun dayStatus(db: Db, date: LocalDate): DayStatus? {
        if (isSunday(date)) return DayStatus.HOLIDAY
        val rec = db.records[date] ?: return null
        val c = dayCounts(db, date)
        if (c.holiday) return DayStatus.HOLIDAY
        if (c.p + c.a == 0) return if (c.c > 0) DayStatus.CANCELLED else if (rec.note.isNotEmpty()) DayStatus.NOTE else null
        if (c.a == 0) return DayStatus.FULL
        if (c.p == 0) return DayStatus.NONE
        return DayStatus.PART
    }

    fun streak(db: Db, today: LocalDate): Int {
        var n = 0
        for (i in 0 until 400) {
            val c = dayCounts(db, today.minusDays(i.toLong()))
            if (c.holiday || c.p + c.a == 0) continue
            if (c.a > 0) break
            n++
        }
        return n
    }

    fun rangeStats(db: Db, from: LocalDate, to: LocalDate): RangeStats {
        var p = 0; var a = 0
        for (d in db.records.keys) {
            if (d.isBefore(from) || d.isAfter(to)) continue
            val c = dayCounts(db, d)
            p += c.p; a += c.a
        }
        return RangeStats(p, a)
    }

    /** Which weekday the user misses most (needs a few absences to say anything). */
    fun mostMissedWeekday(db: Db): Pair<Int, Int>? {
        val miss = IntArray(7)
        for ((date, rec) in db.records) {
            if (rec.holiday.isNotEmpty()) continue
            miss[dow(date)] += dayCounts(db, date).a
        }
        val best = miss.indices.maxByOrNull { miss[it] } ?: return null
        return if (miss[best] >= 3) best to miss[best] else null
    }

    fun counts(db: Db): Counts {
        var marks = 0
        for (r in db.records.values) marks += r.slots.size + r.extras.size
        return Counts(db.subjects.size, db.timetable.values.sumOf { it.size }, db.records.size, marks)
    }

    /** True until the user has marked anything: the app then asks when the semester started. */
    fun needsSemesterPrompt(db: Db): Boolean =
        db.settings.semStart == null && !db.settings.semPrompted && db.records.values.none { it.slots.values.any { s -> s.st != null } || it.extras.isNotEmpty() || it.bio != null }

    // ------------------------------------------------------------------ biometric

    fun setBio(db: Db, date: LocalDate, bio: Bio?): Db = editRecord(db, date) { it.copy(bio = bio) }

    fun bioStat(db: Db, from: LocalDate? = null, to: LocalDate? = null): BioStat {
        var p = 0; var a = 0
        for ((d, r) in db.records) {
            if (isSunday(d) || r.holiday.isNotEmpty()) continue
            if (from != null && d.isBefore(from)) continue
            if (to != null && d.isAfter(to)) continue
            val b = r.bio ?: continue
            if (b.present) p++ else a++
        }
        return BioStat(p, a, db.settings.bioTarget)
    }

    // ------------------------------------------------------------------ monthly report

    val MONTH_NAMES = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

    fun monthReport(db: Db, ym: java.time.YearMonth): MonthReport {
        val per = LinkedHashMap<String, Tally>()
        val total = Tally(0, 0)
        val hol = ArrayList<Pair<LocalDate, String>>()
        var days = 0
        var bp = 0; var ba = 0
        for (date in db.records.keys.sorted()) {
            if (java.time.YearMonth.from(date) != ym || isSunday(date)) continue
            val rec = db.records.getValue(date)
            if (rec.holiday.isNotEmpty()) { hol.add(date to rec.holiday); continue }
            var any = false
            fun tally(sid: String, st: Status?, w: Int) {
                if (st == null) return
                any = true
                applyItem(per.getOrPut(sid) { Tally(0, 0) }, st, w, db.settings.dutyCounts)
                applyItem(total, st, w, db.settings.dutyCounts)
            }
            for (s in rec.slots.values) tally(s.sid, s.st, s.w)
            for (e in rec.extras) tally(e.sid, e.st, e.w)
            rec.bio?.let { if (it.present) bp++ else ba++; any = true }
            if (any) days++
        }
        val subs = db.subjects.mapNotNull { s -> per[s.id]?.let { SubjectMonth(s.id, it.p, it.a, it.c, it.d, it.att, it.tot) } }
        return MonthReport(ym, total.att, total.tot, total.p, total.a, total.c, total.d, subs, BioStat(bp, ba, db.settings.bioTarget), hol, days, db.settings.target)
    }

    /** Months from the first record (or semester start) up to [today]'s month, newest first. */
    fun reportMonths(db: Db, today: LocalDate): List<java.time.YearMonth> {
        val first = listOfNotNull(db.records.keys.minOrNull(), db.settings.semStart).minOrNull() ?: return emptyList()
        val out = ArrayList<java.time.YearMonth>()
        var m = java.time.YearMonth.from(today)
        val start = java.time.YearMonth.from(first)
        while (!m.isBefore(start) && out.size < 60) { out.add(m); m = m.minusMonths(1) }
        return out
    }

    fun reportText(db: Db, r: MonthReport): String {
        val s = db.settings
        val sb = StringBuilder()
        sb.append("KEC \u2014 Monthly attendance report\n")
        sb.append(MONTH_NAMES[r.month.monthValue - 1]).append(' ').append(r.month.year).append('\n')
        val who = listOf(s.nick.ifEmpty { s.name }, s.roll.takeIf { it.isNotEmpty() }?.let { "Roll $it" }, s.reg.takeIf { it.isNotEmpty() }?.let { "Reg $it" }, s.branch.ifEmpty { null }).filterNotNull().filter { it.isNotEmpty() }
        if (who.isNotEmpty()) sb.append(who.joinToString(" \u00b7 ")).append('\n')
        if (s.college.isNotEmpty()) sb.append(s.college).append('\n')
        sb.append('\n')
        sb.append("Class attendance: ").append(fmtPct(r.pct)).append(" (").append(r.att).append('/').append(r.tot).append(") \u00b7 target ").append(r.target).append("%\n")
        sb.append("Present ").append(r.p).append(", absent ").append(r.a).append(", cancelled ").append(r.c).append(", duty ").append(r.d).append('\n')
        if (r.bio.total > 0) sb.append("Biometric: ").append(fmtPct(r.bio.pct)).append(" (").append(r.bio.present).append('/').append(r.bio.total).append(" days) \u00b7 target ").append(r.bio.target).append("%\n")
        sb.append("Days with marks: ").append(r.daysMarked).append('\n')
        if (r.subjects.isNotEmpty()) {
            sb.append("\nSubjects\n")
            for (x in r.subjects) {
                val sj = db.subject(x.sid) ?: continue
                sb.append("\u2022 ").append(sj.name).append(": ").append(fmtPct(x.pct)).append(" (").append(x.att).append('/').append(x.tot).append(")\n")
            }
        }
        if (r.holidays.isNotEmpty()) {
            sb.append("\nHolidays\n")
            for ((d, n) in r.holidays) sb.append("\u2022 ").append(d.dayOfMonth).append(' ').append(MONTH_NAMES[d.monthValue - 1].take(3)).append(" \u2014 ").append(n).append('\n')
        }
        return sb.toString().trimEnd()
    }

    // ------------------------------------------------------------------ merge / CSV / sample

    /** Adds [inc] into [base]; for the same subject / slot / day the incoming data wins. Settings stay as in [base]. */
    fun merge(base: Db, inc: Db): Db {
        var subs = base.subjects
        for (s in inc.subjects) {
            val i = subs.indexOfFirst { it.id == s.id }
            subs = if (i >= 0) subs.mapIndexed { idx, x -> if (idx == i) s else x }
            else if (subs.size < MAX_SUBJECTS) subs + s else subs
        }
        val ids = subs.map { it.id }.toSet()
        val tt = LinkedHashMap<Int, List<Entry>>()
        for (d in 0..6) {
            var list = base.timetable[d].orEmpty()
            for (e in inc.timetable[d].orEmpty()) {
                if (e.sid !in ids) continue
                val i = list.indexOfFirst { it.id == e.id }
                list = if (i >= 0) list.mapIndexed { idx, x -> if (idx == i) e else x } else list + e
            }
            tt[d] = sorted(list)
        }
        val recs = base.records.toMutableMap()
        for ((date, r) in inc.records) {
            val cur = recs[date] ?: DayRecord()
            val slots = cur.slots + r.slots.filterValues { it.sid in ids }
            var extras = cur.extras
            for (e in r.extras) {
                if (e.sid !in ids) continue
                val i = extras.indexOfFirst { it.id == e.id }
                extras = if (i >= 0) extras.mapIndexed { idx, x -> if (idx == i) e else x } else extras + e
            }
            val next = cur.copy(
                slots = slots, extras = extras,
                note = r.note.ifEmpty { cur.note }, holiday = r.holiday.ifEmpty { cur.holiday },
                bio = r.bio ?: cur.bio,
            )
            if (next.isEmpty) recs.remove(date) else recs[date] = next
        }
        val gpa = base.gpa + inc.gpa.filter { g -> base.gpa.none { it.id == g.id } }
        val fees = base.fees + inc.fees.filter { f -> base.fees.none { it.id == f.id } }
        return base.copy(
            subjects = subs, timetable = tt, records = recs, gpa = gpa, fees = fees,
            messDays = base.messDays + inc.messDays, menu = inc.menu + base.menu,
        )
    }

    private fun csvCell(v: String): String = if (v.any { it == '"' || it == ',' || it == '\n' }) "\"" + v.replace("\"", "\"\"") + "\"" else v

    fun toCSV(db: Db): String {
        val rows = ArrayList<List<String>>()
        rows.add(listOf("Date", "Day", "Start", "End", "Subject", "Code", "Status", "Classes"))
        val label = mapOf(Status.P to "Present", Status.A to "Absent", Status.C to "Cancelled", Status.D to "Duty/Medical leave")
        for (date in db.records.keys.sorted()) {
            val rec = db.records.getValue(date)
            val day = DAY_SHORT[dow(date)]
            if (rec.holiday.isNotEmpty()) {
                rows.add(listOf(date.toString(), day, "", "", "", "", "Holiday: " + rec.holiday, ""))
                continue
            }
            val items = rec.slots.values.map { Row(it.sid, it.st, it.start, it.end, it.w) } +
                rec.extras.map { Row(it.sid, it.st, it.start, it.end, it.w) }
            rec.bio?.let { b ->
                rows.add(listOf(date.toString(), day, b.inAt?.let { t -> fmtTime(t, true) } ?: "", b.outAt?.let { t -> fmtTime(t, true) } ?: "", "Biometric", "", if (b.present) "Present" else "Absent", ""))
            }
            for (row in items.sortedBy { it.start ?: 0 }) {
                val st = row.st ?: continue
                val s = db.subject(row.sid)
                rows.add(
                    listOf(
                        date.toString(), day,
                        row.start?.let { t -> fmtTime(t, true) } ?: "", row.end?.let { t -> fmtTime(t, true) } ?: "",
                        s?.name ?: "", s?.code ?: "", label.getValue(st), weight(row.w).toString(),
                    ),
                )
            }
        }
        return rows.joinToString("\n") { r -> r.joinToString(",") { csvCell(it) } }
    }

    private data class Row(val sid: String, val st: Status?, val start: Int?, val end: Int?, val w: Int)

    /** Demo data so a new user can try the app. */
    fun sampleData(today: LocalDate): Db {
        var db = Db()
        val names = listOf(
            "Engineering Mathematics" to "MA101", "Engineering Physics" to "PH101", "Basic Electrical Engg" to "EE101",
            "Programming in C" to "CS101", "Communication Skills" to "HS101", "Physics Lab" to "PH191",
        )
        for ((n, c) in names) db = addSubject(db, Subject("", n, c, kind = if (c == "PH191") SubjectKind.LAB else SubjectKind.LECTURE)).first
        val s = db.subjects
        // (subject index, lectures in a row). Lunch 1:20-2:00 PM is skipped automatically.
        val plan = mapOf(
            1 to listOf(0 to 1, 1 to 1, 2 to 1, 3 to 1, 4 to 1),
            2 to listOf(1 to 2, 0 to 1, 3 to 1, 4 to 1),
            3 to listOf(2 to 1, 3 to 1, 0 to 1, 1 to 1, 2 to 1),
            4 to listOf(4 to 1, 2 to 1, 1 to 1, 0 to 1, 3 to 1),
            5 to listOf(3 to 2, 0 to 1, 2 to 1, 1 to 1),
            6 to listOf(5 to 1, 4 to 1, 0 to 1),
        )
        for ((d, subs) in plan) {
            for ((si, count) in subs) {
                val sj = s[si]
                val (start, end) = suggestSlot(db, d, entryLength(db, sj, count))
                db = addEntry(db, d, sj.id, start, end, if (sj.kind == SubjectKind.LAB) "Lab 2" else "R-" + (100 + (si * 7) % 9), entryWeight(sj, count))
            }
        }
        var seed = 7L
        fun rnd(): Double { seed = (seed * 9301 + 49297) % 233280; return seed / 233280.0 }
        for (i in 24 downTo 1) {
            val date = today.minusDays(i.toLong())
            if (!isWorking(db, date)) continue
            if (i == 17 || i == 16) { db = setHoliday(db, date, "Fest break"); continue }
            for (item in dayPlan(db, date).items) {
                val r = rnd()
                db = setStatus(db, date, item, if (r < 0.78) Status.P else if (r < 0.95) Status.A else Status.C)
            }
            val b = rnd()
            db = setBio(db, date, if (b < 0.88) Bio(true, 9 * 60 + 20 + (rnd() * 40).toInt(), 15 * 60 + 30 + (rnd() * 60).toInt()) else Bio(false))
        }
        db = db.copy(
            settings = db.settings.copy(semStart = today.minusDays(40), semEnd = today.plusDays(70)),
            subjects = db.subjects.mapIndexed { i, x -> if (i == 1) x.copy(baseAtt = 6, baseTot = 10) else x },
        )
        return db
    }
}

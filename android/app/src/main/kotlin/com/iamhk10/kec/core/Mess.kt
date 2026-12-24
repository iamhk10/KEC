package com.iamhk10.kec.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Hostel mess: which days used up the paid days, and when the next payment falls due. */
object Mess {
    enum class State { NONE, OK, SOON, DUE }

    const val DEFAULT_TIMES = "450-540,750-840,1020-1080,1170-1260"

    /** Four (start, end) meal windows in minutes since midnight, or null when [s] is not valid. */
    fun parseTimes(s: String): List<Pair<Int, Int>>? {
        val parts = s.split(",")
        if (parts.size != 4) return null
        val out = ArrayList<Pair<Int, Int>>(4)
        for (p in parts) {
            val ab = p.trim().split("-")
            if (ab.size != 2) return null
            val a = ab[0].trim().toIntOrNull() ?: return null
            val b = ab[1].trim().toIntOrNull() ?: return null
            if (a !in 0..1439 || b !in 1..1440 || b <= a) return null
            out.add(a to b)
        }
        return out
    }

    fun times(s: Settings): List<Pair<Int, Int>> = parseTimes(s.messTimes) ?: parseTimes(DEFAULT_TIMES)!!

    fun encodeTimes(list: List<Pair<Int, Int>>): String = list.joinToString(",") { "${it.first}-${it.second}" }

    /** Index (0..3) of the meal that is on now, or the next one to come; after dinner it stays on dinner. */
    fun mealAt(times: List<Pair<Int, Int>>, minute: Int): Int {
        for (i in times.indices) if (minute < times[i].second + 15) return i
        return times.lastIndex
    }

    data class Summary(
        val start: LocalDate,
        val paidDays: Int,
        val usedDays: Int,
        /** paidDays - usedDays; zero or negative once the cover has run out. */
        val remaining: Int,
        /** Last day that is still paid for (null when the plan runs out beyond ~4 years). */
        val coveredUntil: LocalDate?,
        /** The next payment falls due on this day (the first unpaid day). */
        val dueOn: LocalDate?,
        /** Days from today until [dueOn]; negative = overdue. */
        val daysToDue: Int?,
        val state: State,
        val ate: Int,
        val holiday: Int,
        val medical: Int,
        val personal: Int,
    ) {
        val usedFraction: Float get() = if (paidDays <= 0) 0f else (usedDays.toFloat() / paidDays).coerceIn(0f, 1f)
    }

    fun messFees(db: Db): List<FeePayment> = db.fees.filter { it.kind == FeeKind.MESS }

    /** First day a mess payment covers. */
    fun startOf(f: FeePayment, today: LocalDate): LocalDate = f.from ?: f.paidOn ?: today

    /** What counts for [date]: the student's note, or "ate" for an unmarked day up to today when that option is on. */
    fun statusOn(db: Db, date: LocalDate, today: LocalDate, start: LocalDate): MessStatus? =
        db.messDays[date] ?: if (db.settings.messAssumeAte && !date.isAfter(today) && !date.isBefore(start)) MessStatus.ATE else null

    fun consumes(s: Settings, st: MessStatus?): Boolean = when (st) {
        MessStatus.ATE -> true
        MessStatus.HOLIDAY -> s.messCountHoliday
        MessStatus.MEDICAL -> s.messCountMedical
        MessStatus.PERSONAL -> s.messCountPersonal
        null -> false
    }

    fun summary(db: Db, today: LocalDate): Summary? {
        val pays = messFees(db)
        if (pays.isEmpty()) return null
        val start = pays.minOf { startOf(it, today) }
        val paid = pays.sumOf { it.days }
        val s = db.settings

        var used = 0
        var ate = 0; var hol = 0; var med = 0; var per = 0
        var covered: LocalDate? = null
        var d = start
        while (!d.isAfter(today)) {
            val st = statusOn(db, d, today, start)
            when (st) {
                MessStatus.ATE -> ate++
                MessStatus.HOLIDAY -> hol++
                MessStatus.MEDICAL -> med++
                MessStatus.PERSONAL -> per++
                null -> {}
            }
            if (consumes(s, st)) {
                used++
                if (used == paid && covered == null) covered = d
            }
            d = d.plusDays(1)
        }
        val remaining = paid - used

        if (covered == null) {
            // project forward: future days eat unless the student already planned a leave / holiday for them
            var rem = remaining
            var day = today
            var steps = 0
            while (rem > 0 && steps < 1500) {
                day = day.plusDays(1)
                steps++
                val st = db.messDays[day] ?: MessStatus.ATE
                if (consumes(s, st)) rem--
            }
            if (rem <= 0) covered = day
        }
        val due = covered?.plusDays(1)
        val toDue = due?.let { ChronoUnit.DAYS.between(today, it).toInt() }
        val state = when {
            toDue == null -> State.OK
            toDue <= 0 -> State.DUE
            toDue <= s.messRemind -> State.SOON
            else -> State.OK
        }
        return Summary(start, paid, used, remaining, covered, due, toDue, state, ate, hol, med, per)
    }

    /** Sets (or clears, when [st] is null) the status of every day in [from]..[to]. */
    fun markRange(db: Db, from: LocalDate, to: LocalDate, st: MessStatus?): Db {
        val a = if (from.isAfter(to)) to else from
        val b = if (from.isAfter(to)) from else to
        val m = LinkedHashMap(db.messDays)
        var d = a
        var n = 0
        while (!d.isAfter(b) && n < 800) {
            if (st == null) m.remove(d) else m[d] = st
            d = d.plusDays(1); n++
        }
        return db.copy(messDays = m)
    }

    fun menuFor(db: Db, dayIndex: Int): MessMenuDay = db.menu[dayIndex] ?: MessMenuDay()

    fun mealOf(m: MessMenuDay, meal: Int): String = when (meal) { 0 -> m.breakfast; 1 -> m.lunch; 2 -> m.snacks; else -> m.dinner }

    fun withMeal(m: MessMenuDay, meal: Int, text: String): MessMenuDay = when (meal) {
        0 -> m.copy(breakfast = text); 1 -> m.copy(lunch = text); 2 -> m.copy(snacks = text); else -> m.copy(dinner = text)
    }

    fun withMenu(db: Db, dayIndex: Int, day: MessMenuDay): Db =
        db.copy(menu = if (day.isEmpty) db.menu - dayIndex else db.menu + (dayIndex to day))

    /** Weekday index used by the app: 0 = Sunday .. 6 = Saturday. */
    fun dayIndex(d: LocalDate): Int = d.dayOfWeek.value % 7

    fun saveFee(db: Db, fee: FeePayment): Db {
        val clean = fee.copy(utr = Backup.cleanUtr(fee.utr), days = fee.days.coerceIn(1, 400), note = fee.note.trim().take(80), amount = fee.amount?.takeIf { it >= 0 })
        val exists = db.fees.any { it.id == clean.id }
        return db.copy(fees = if (exists) db.fees.map { if (it.id == clean.id) clean else it } else db.fees + clean)
    }

    fun deleteFee(db: Db, id: String): Db = db.copy(fees = db.fees.filter { it.id != id })

    fun fmtMoney(v: Double?): String = when {
        v == null -> ""
        v == Math.floor(v) -> "\u20B9" + String.format(java.util.Locale.US, "%,d", v.toLong())
        else -> "\u20B9" + String.format(java.util.Locale.US, "%,.2f", v)
    }
}

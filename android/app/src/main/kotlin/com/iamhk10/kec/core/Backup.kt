package com.iamhk10.kec.core

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate

data class ImportResult(
    val ok: Boolean,
    val error: String? = null,
    val db: Db? = null,
    val counts: Counts? = null,
    val newer: Boolean = false,
)

/**
 * JSON <-> [Db]. The format is the same as the KEC website's backup, so a backup made on either side
 * imports on the other. [sanitize] turns ANY input into a valid Db (drops orphans, clamps bad values).
 */
object Backup {
    const val APP = "KEC"
    const val VERSION = 1

    private val TIME = Regex("^(\\d{1,2}):(\\d{2})$")
    private val DATE = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val HEX = Regex("^#[0-9a-fA-F]{6}$")

    // ---------------------------------------------------------------- helpers

    private fun str(o: Any?, max: Int): String = if (o is String) o.trim().take(max) else ""

    fun parseTime(o: Any?): Int? {
        if (o !is String) return null
        val m = TIME.matchEntire(o) ?: return null
        val h = m.groupValues[1].toInt()
        val mm = m.groupValues[2].toInt()
        return if (h < 24 && mm < 60) h * 60 + mm else null
    }

    fun timeStr(min: Int): String = String.format("%02d:%02d", min / 60, min % 60)

    fun parseDate(o: Any?): LocalDate? {
        if (o !is String || !DATE.matches(o)) return null
        return try { LocalDate.parse(o) } catch (e: Exception) { null }
    }

    private fun num(o: JSONObject, key: String): Double? {
        if (!o.has(key) || o.isNull(key)) return null
        return when (val v = o.get(key)) {
            is Number -> v.toDouble().takeIf { it.isFinite() }
            is String -> v.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
            else -> null
        }
    }

    private fun round(d: Double): Int = Math.round(d).toInt()

    private fun boolOr(o: JSONObject, key: String, def: Boolean): Boolean =
        if (!o.has(key) || o.isNull(key)) def else (o.opt(key) as? Boolean ?: def)

    // ---------------------------------------------------------------- sanitize (read)

    fun sanitize(raw: JSONObject?): Db {
        if (raw == null) return Db()
        val s = raw.optJSONObject("settings") ?: JSONObject()
        var st = Settings()

        st = st.copy(theme = if (s.optString("theme") == "amoled") ThemeMode.AMOLED else ThemeMode.LIGHT)
        st = st.copy(accent = Accent.of(s.optString("accent")) ?: Accent.INK)
        st = st.copy(target = num(s, "target")?.let { round(it) }?.takeIf { it >= 1 }?.coerceIn(1, 100) ?: 75)

        val l = s.optJSONObject("lunch")
        if (l != null) {
            var lunch = Lunch(on = boolOr(l, "on", true))
            parseTime(l.opt("start"))?.let { lunch = lunch.copy(start = it) }
            parseTime(l.opt("end"))?.let { lunch = lunch.copy(end = it) }
            if (lunch.end <= lunch.start) lunch = Lunch(on = lunch.on)
            st = st.copy(lunch = lunch)
        }

        s.optJSONArray("days")?.let { arr ->
            val ds = (0 until arr.length()).mapNotNull { i ->
                (arr.opt(i) as? Number)?.toDouble()?.takeIf { it == Math.floor(it) && it in 0.0..6.0 }?.toInt()
            }.filter { it != 0 }.distinct().sorted() // Sunday is always off
            if (ds.isNotEmpty()) st = st.copy(days = ds)
        }

        val ss = parseDate(s.opt("semStart"))
        var se = parseDate(s.opt("semEnd"))
        if (ss != null && se != null && se.isBefore(ss)) se = null
        st = st.copy(semStart = ss, semEnd = se)
        st = st.copy(periodLen = num(s, "periodLen")?.let { round(it) }?.coerceIn(20, 180) ?: 50)
        st = st.copy(labLen = num(s, "labLen")?.let { round(it) }?.coerceIn(30, 360) ?: 180)
        st = st.copy(
            dutyCounts = boolOr(s, "dutyCounts", true),
            h24 = s.opt("h24") == true,
            anim = boolOr(s, "anim", true),
            haptics = boolOr(s, "haptics", true),
            name = str(s.opt("name"), 40),
            nick = str(s.opt("nick"), 30),
            roll = str(s.opt("roll"), 24),
            reg = str(s.opt("reg"), 30),
            branch = str(s.opt("branch"), 50),
            college = str(s.opt("college"), 80),
            level = str(s.opt("level"), 8),
            semester = str(s.opt("semester"), 4),
            section = str(s.opt("section"), 8),
            gradeScale = str(s.opt("gradeScale"), 10).takeIf { id -> Gpa.SCALES.any { it.id == id } } ?: "o10",
            pctFactor = num(s, "pctFactor")?.takeIf { it in 5.0..12.0 } ?: 9.5,
            templateId = str(s.opt("templateId"), 60),
            hostel = boolOr(s, "hostel", false),
            serifDigits = boolOr(s, "serifDigits", false),
            messAssumeAte = boolOr(s, "messAssumeAte", true),
            messCountHoliday = boolOr(s, "messCountHoliday", false),
            messCountMedical = boolOr(s, "messCountMedical", false),
            messCountPersonal = boolOr(s, "messCountPersonal", false),
            messPayDays = num(s, "messPayDays")?.let { round(it) }?.coerceIn(1, 400) ?: 180,
            messRemind = num(s, "messRemind")?.let { round(it) }?.coerceIn(0, 60) ?: 7,
            messTimes = str(s.opt("messTimes"), 60).takeIf { Mess.parseTimes(it) != null } ?: Mess.DEFAULT_TIMES,
            bioTarget = num(s, "bioTarget")?.let { round(it) }?.coerceIn(1, 100) ?: 75,
            semPrompted = boolOr(s, "semPrompted", false),
            lastMonthPrompt = str(s.opt("lastMonthPrompt"), 7),
            lastBackup = num(s, "lastBackup")?.toLong()?.takeIf { it > 0 } ?: 0L,
            created = num(s, "created")?.toLong()?.takeIf { it > 0 } ?: System.currentTimeMillis(),
            remindDaily = boolOr(s, "remindDaily", false),
            remindDailyAt = parseTime(s.opt("remindDailyAt")) ?: (17 * 60),
            remindClass = boolOr(s, "remindClass", false),
            remindClassBefore = num(s, "remindClassBefore")?.let { round(it) }?.coerceIn(1, 120) ?: 10,
        )

        // subjects
        val seen = HashSet<String>()
        val subjects = ArrayList<Subject>()
        val subArr = raw.optJSONArray("subjects")
        if (subArr != null) {
            for (i in 0 until subArr.length()) {
                if (subjects.size >= Core.MAX_SUBJECTS) break
                val x = subArr.optJSONObject(i) ?: continue
                val name = str(x.opt("name"), 50)
                if (name.isEmpty()) continue
                var id = str(x.opt("id"), 40).ifEmpty { Core.uid() }
                if (id in seen) id = Core.uid()
                seen.add(id)
                val color = (x.opt("color") as? String)?.takeIf { HEX.matches(it) }
                    ?: Core.SUBJECT_COLORS[subjects.size % Core.SUBJECT_COLORS.size]
                val bt = maxOf(0, Math.floor(num(x, "baseTot") ?: 0.0).toInt())
                val ba = minOf(maxOf(0, Math.floor(num(x, "baseAtt") ?: 0.0).toInt()), bt)
                subjects.add(
                    Subject(
                        id = id, name = name, code = str(x.opt("code"), 14), teacher = str(x.opt("teacher"), 40),
                        color = color, target = num(x, "target")?.let { round(it) }?.takeIf { it >= 1 }?.coerceIn(1, 100),
                        baseAtt = ba, baseTot = bt,
                        kind = if (x.optString("kind") == "lab") SubjectKind.LAB else SubjectKind.LECTURE,
                        labW = num(x, "labW")?.let { round(it) }?.coerceIn(1, 6) ?: 1,
                    ),
                )
            }
        }

        // timetable
        val ttObj = raw.optJSONObject("timetable")
        val entryIds = HashSet<String>()
        val tt = LinkedHashMap<Int, List<Entry>>()
        for (d in 0..6) {
            val arr = ttObj?.optJSONArray(d.toString())
            val list = ArrayList<Entry>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val e = arr.optJSONObject(i) ?: continue
                    val sid = e.opt("sid") as? String ?: continue
                    if (sid !in seen) continue
                    val a = parseTime(e.opt("start")) ?: continue
                    val b = parseTime(e.opt("end")) ?: continue
                    if (b <= a) continue
                    var id = str(e.opt("id"), 40).ifEmpty { Core.uid() }
                    if (id in entryIds) id = Core.uid()
                    entryIds.add(id)
                    list.add(Entry(id, sid, a, b, str(e.opt("room"), 20), Core.weight(num(e, "w")?.toInt())))
                }
            }
            tt[d] = list.sortedBy { it.start }
        }

        // records
        val recs = LinkedHashMap<LocalDate, DayRecord>()
        val recObj = raw.optJSONObject("records")
        if (recObj != null) {
            for (key in recObj.keys()) {
                val date = parseDate(key) ?: continue
                val r = recObj.optJSONObject(key) ?: continue
                val slots = LinkedHashMap<String, Slot>()
                val so = r.optJSONObject("slots")
                if (so != null) {
                    for (k in so.keys()) {
                        if (k.length > 40) continue
                        val it = so.optJSONObject(k) ?: continue
                        val sid = it.opt("sid") as? String ?: continue
                        if (sid !in seen) continue
                        val rawSt = it.opt("st") as? String ?: continue
                        val status = if (rawSt.isEmpty()) null else (Status.of(rawSt) ?: continue)
                        slots[k] = Slot(sid, status, Core.weight(num(it, "w")?.toInt()), parseTime(it.opt("start")), parseTime(it.opt("end")))
                    }
                }
                val extras = ArrayList<Extra>()
                val ea = r.optJSONArray("extras")
                if (ea != null) {
                    for (i in 0 until ea.length()) {
                        val it = ea.optJSONObject(i) ?: continue
                        val sid = it.opt("sid") as? String ?: continue
                        if (sid !in seen) continue
                        val status = Status.of(it.opt("st") as? String) ?: continue
                        extras.add(
                            Extra(
                                str(it.opt("id"), 40).ifEmpty { Core.uid() }, sid, status,
                                Core.weight(num(it, "w")?.toInt()), parseTime(it.opt("start")), parseTime(it.opt("end")),
                            ),
                        )
                    }
                }
                val h = r.opt("holiday")
                val holiday = when {
                    h is String -> str(h, 60)
                    h == true -> "Holiday"
                    else -> ""
                }
                val bj = r.optJSONObject("bio")
                val bio = if (bj != null && bj.has("p")) Bio(bj.optBoolean("p"), parseTime(bj.opt("in")), parseTime(bj.opt("out"))) else null
                val rec = DayRecord(slots, extras, str(r.opt("note"), 300), holiday, bio)
                if (!rec.isEmpty) recs[date] = rec
            }
        }
        return Db(st, subjects, tt, recs, parseGpa(raw.optJSONArray("gpa")), parseFees(raw.optJSONArray("fees")), parseMessDays(raw.optJSONObject("messDays")), parseMenu(raw.optJSONObject("menu")))
    }

    private fun parseGpa(arr: JSONArray?): List<GpaSem> {
        if (arr == null) return emptyList()
        val out = ArrayList<GpaSem>()
        val ids = HashSet<String>()
        for (i in 0 until minOf(arr.length(), 24)) {
            val o = arr.optJSONObject(i) ?: continue
            var id = str(o.opt("id"), 40).ifEmpty { Core.uid() }
            if (!ids.add(id)) { id = Core.uid(); ids.add(id) }
            val courses = ArrayList<GpaCourse>()
            val ca = o.optJSONArray("courses")
            if (ca != null) for (j in 0 until minOf(ca.length(), 40)) {
                val c = ca.optJSONObject(j) ?: continue
                courses.add(
                    GpaCourse(
                        id = str(c.opt("id"), 40).ifEmpty { Core.uid() }, name = str(c.opt("name"), 60),
                        credits = (num(c, "credits") ?: 0.0).coerceIn(0.0, 40.0), grade = str(c.opt("grade"), 6),
                        gp = (num(c, "gp") ?: 0.0).coerceIn(0.0, 100.0), graded = boolOr(c, "graded", false),
                    ),
                )
            }
            out.add(
                GpaSem(
                    id, str(o.opt("name"), 40).ifEmpty { "Semester ${i + 1}" }, courses,
                    num(o, "quickSgpa")?.coerceIn(0.0, 100.0), num(o, "quickCredits")?.coerceIn(0.0, 400.0),
                ),
            )
        }
        return out
    }

    /** UTR / reference numbers: letters and digits only, 6-30 characters; anything else is dropped. */
    fun cleanUtr(raw: String): String = raw.filter { it.isLetterOrDigit() }.uppercase().take(30)

    private fun parseFees(arr: JSONArray?): List<FeePayment> {
        if (arr == null) return emptyList()
        val out = ArrayList<FeePayment>()
        val ids = HashSet<String>()
        for (i in 0 until minOf(arr.length(), 200)) {
            val o = arr.optJSONObject(i) ?: continue
            var id = str(o.opt("id"), 40).ifEmpty { Core.uid() }
            if (!ids.add(id)) { id = Core.uid(); ids.add(id) }
            val kind = FeeKind.entries.firstOrNull { it.name.equals(str(o.opt("kind"), 12), true) } ?: FeeKind.MESS
            out.add(
                FeePayment(
                    id, kind, num(o, "amount")?.takeIf { it >= 0 }?.coerceAtMost(10_000_000.0), cleanUtr(str(o.opt("utr"), 40)),
                    parseDate(o.opt("paidOn")), parseDate(o.opt("from")), num(o, "days")?.let { round(it) }?.coerceIn(1, 400) ?: 180,
                    str(o.opt("note"), 80),
                ),
            )
        }
        return out
    }

    private fun feesJson(list: List<FeePayment>): JSONArray {
        val arr = JSONArray()
        for (f in list) {
            val o = JSONObject().put("id", f.id).put("kind", f.kind.name.lowercase()).put("utr", f.utr).put("days", f.days).put("note", f.note)
            f.amount?.let { o.put("amount", it) }
            f.paidOn?.let { o.put("paidOn", it.toString()) }
            f.from?.let { o.put("from", it.toString()) }
            arr.put(o)
        }
        return arr
    }

    private fun parseMessDays(o: JSONObject?): Map<LocalDate, MessStatus> {
        if (o == null) return emptyMap()
        val out = LinkedHashMap<LocalDate, MessStatus>()
        for (k in o.keys()) {
            val d = parseDate(k) ?: continue
            val st = MessStatus.entries.firstOrNull { it.name.equals(str(o.opt(k), 12), true) } ?: continue
            out[d] = st
            if (out.size >= 4000) break
        }
        return out
    }

    private fun messDaysJson(m: Map<LocalDate, MessStatus>): JSONObject {
        val o = JSONObject()
        for ((d, s) in m.toSortedMap()) o.put(d.toString(), s.name.lowercase())
        return o
    }

    private fun parseMenu(o: JSONObject?): Map<Int, MessMenuDay> {
        if (o == null) return emptyMap()
        val out = LinkedHashMap<Int, MessMenuDay>()
        for (k in o.keys()) {
            val d = k.toIntOrNull()?.takeIf { it in 0..6 } ?: continue
            val m = o.optJSONObject(k) ?: continue
            val day = MessMenuDay(str(m.opt("b"), 120), str(m.opt("l"), 120), str(m.opt("s"), 120), str(m.opt("d"), 120))
            if (!day.isEmpty) out[d] = day
        }
        return out
    }

    private fun menuJson(m: Map<Int, MessMenuDay>): JSONObject {
        val o = JSONObject()
        for ((d, x) in m.toSortedMap()) if (!x.isEmpty) o.put(d.toString(), JSONObject().put("b", x.breakfast).put("l", x.lunch).put("s", x.snacks).put("d", x.dinner))
        return o
    }

    private fun gpaJson(list: List<GpaSem>): JSONArray {
        val arr = JSONArray()
        for (g in list) {
            val cs = JSONArray()
            for (c in g.courses) cs.put(JSONObject().put("id", c.id).put("name", c.name).put("credits", c.credits).put("grade", c.grade).put("gp", c.gp).put("graded", c.graded))
            val o = JSONObject().put("id", g.id).put("name", g.name).put("courses", cs)
            g.quickSgpa?.let { o.put("quickSgpa", it) }
            g.quickCredits?.let { o.put("quickCredits", it) }
            arr.put(o)
        }
        return arr
    }

    // ---------------------------------------------------------------- write

    fun toJson(db: Db): JSONObject {
        val s = db.settings
        val settings = JSONObject()
            .put("theme", if (s.theme == ThemeMode.AMOLED) "amoled" else "light")
            .put("accent", s.accent.id)
            .put("target", s.target)
            .put("lunch", JSONObject().put("on", s.lunch.on).put("start", timeStr(s.lunch.start)).put("end", timeStr(s.lunch.end)))
            .put("days", JSONArray(s.days))
            .put("semStart", s.semStart?.toString() ?: "")
            .put("semEnd", s.semEnd?.toString() ?: "")
            .put("periodLen", s.periodLen)
            .put("labLen", s.labLen)
            .put("dutyCounts", s.dutyCounts)
            .put("h24", s.h24)
            .put("anim", s.anim)
            .put("haptics", s.haptics)
            .put("name", s.name)
            .put("nick", s.nick)
            .put("roll", s.roll)
            .put("reg", s.reg)
            .put("branch", s.branch)
            .put("college", s.college)
            .put("level", s.level)
            .put("semester", s.semester)
            .put("section", s.section)
            .put("gradeScale", s.gradeScale)
            .put("pctFactor", s.pctFactor)
            .put("templateId", s.templateId)
            .put("hostel", s.hostel)
            .put("serifDigits", s.serifDigits)
            .put("messAssumeAte", s.messAssumeAte)
            .put("messCountHoliday", s.messCountHoliday)
            .put("messCountMedical", s.messCountMedical)
            .put("messCountPersonal", s.messCountPersonal)
            .put("messPayDays", s.messPayDays)
            .put("messRemind", s.messRemind)
            .put("messTimes", s.messTimes)
            .put("bioTarget", s.bioTarget)
            .put("semPrompted", s.semPrompted)
            .put("lastMonthPrompt", s.lastMonthPrompt)
            .put("lastBackup", s.lastBackup)
            .put("created", s.created)
            .put("remindDaily", s.remindDaily)
            .put("remindDailyAt", timeStr(s.remindDailyAt))
            .put("remindClass", s.remindClass)
            .put("remindClassBefore", s.remindClassBefore)

        val subjects = JSONArray()
        for (x in db.subjects) {
            subjects.put(
                JSONObject().put("id", x.id).put("name", x.name).put("code", x.code).put("teacher", x.teacher)
                    .put("color", x.color).put("target", x.target ?: JSONObject.NULL)
                    .put("baseAtt", x.baseAtt).put("baseTot", x.baseTot)
                    .put("kind", if (x.kind == SubjectKind.LAB) "lab" else "lecture").put("labW", x.labW),
            )
        }

        val tt = JSONObject()
        for (d in 0..6) {
            val arr = JSONArray()
            for (e in db.timetable[d].orEmpty()) {
                arr.put(
                    JSONObject().put("id", e.id).put("sid", e.sid).put("start", timeStr(e.start)).put("end", timeStr(e.end))
                        .put("room", e.room).put("w", e.w),
                )
            }
            tt.put(d.toString(), arr)
        }

        val records = JSONObject()
        for (date in db.records.keys.sorted()) {
            val r = db.records.getValue(date)
            val slots = JSONObject()
            for ((k, v) in r.slots) {
                slots.put(
                    k,
                    JSONObject().put("sid", v.sid).put("st", v.st?.code ?: "").put("w", v.w)
                        .put("start", v.start?.let { timeStr(it) } ?: "").put("end", v.end?.let { timeStr(it) } ?: ""),
                )
            }
            val extras = JSONArray()
            for (e in r.extras) {
                extras.put(
                    JSONObject().put("id", e.id).put("sid", e.sid).put("st", e.st.code).put("w", e.w)
                        .put("start", e.start?.let { timeStr(it) } ?: "").put("end", e.end?.let { timeStr(it) } ?: ""),
                )
            }
            val rj = JSONObject().put("slots", slots).put("extras", extras).put("note", r.note).put("holiday", r.holiday)
            r.bio?.let { b -> rj.put("bio", JSONObject().put("p", b.present).put("in", b.inAt?.let { t -> timeStr(t) } ?: "").put("out", b.outAt?.let { t -> timeStr(t) } ?: "")) }
            records.put(date.toString(), rj)
        }

        return JSONObject().put("app", APP).put("v", VERSION).put("settings", settings)
            .put("subjects", subjects).put("timetable", tt).put("records", records).put("gpa", gpaJson(db.gpa)).put("fees", feesJson(db.fees)).put("messDays", messDaysJson(db.messDays)).put("menu", menuJson(db.menu))
    }

    /** Compact JSON used for the app's own storage. */
    fun toStorage(db: Db): String = toJson(db).toString()

    /** Pretty JSON for the user-facing backup file (same envelope as the website's backup). */
    fun export(db: Db): String =
        JSONObject().put("app", APP).put("v", VERSION).put("exportedAt", Instant.now().toString()).put("data", toJson(db)).toString(1)

    fun parseImport(text: String): ImportResult {
        val j = try { JSONObject(text.trim()) } catch (e: Exception) { return ImportResult(false, "That isn't valid JSON.") }
        val src = j.optJSONObject("data") ?: j
        val looksRight = src.optJSONArray("subjects") != null || src.optJSONObject("timetable") != null || src.optJSONObject("records") != null
        if (!looksRight || (j.has("app") && j.optString("app") != APP)) return ImportResult(false, "That doesn't look like a KEC backup.")
        val db = sanitize(src)
        return ImportResult(true, null, db, Core.counts(db), j.optInt("v", 0) > VERSION)
    }
}

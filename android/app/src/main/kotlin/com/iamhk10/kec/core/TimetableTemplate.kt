package com.iamhk10.kec.core

import org.json.JSONObject

/**
 * Ready-made timetables shipped inside the app (the .json files in assets/timetables). A student picks a branch and the
 * subjects + weekly timetable are filled in; everything stays editable afterwards.
 * The file format is documented in assets/timetables/README.md.
 */
data class TplSubject(val key: String, val name: String, val code: String, val teacher: String, val kind: SubjectKind, val labW: Int)
data class TplEntry(val subject: String, val start: Int, val end: Int, val room: String, val lectures: Int?)

data class Template(
    val id: String,
    val level: String,
    val branch: String,
    val semester: String,
    val title: String,
    val note: String,
    val lunch: Lunch?,
    val subjects: List<TplSubject>,
    /** Weekday 1..6 (Monday..Saturday) -> classes. */
    val days: Map<Int, List<TplEntry>>,
) {
    val classCount: Int get() = days.values.sumOf { it.size }
}

object Templates {
    class ParseResult(val template: Template?, val errors: List<String>)

    private fun time(o: Any?): Int? = Backup.parseTime(o)

    fun parse(text: String): ParseResult {
        val errors = ArrayList<String>()
        val j = try { JSONObject(text) } catch (e: Exception) { return ParseResult(null, listOf("Not valid JSON: ${e.message}")) }
        val id = j.optString("id").trim()
        if (id.isEmpty()) errors.add("Missing \"id\"")
        val title = j.optString("title").trim()
        if (title.isEmpty()) errors.add("Missing \"title\"")
        val branch = j.optString("branch").trim()
        if (branch.isEmpty()) errors.add("Missing \"branch\"")
        val level = j.optString("level").trim().ifEmpty { "engg" }
        if (Branches.level(level) == null) errors.add("Unknown level \"$level\" (use engg, poly, iti, iit or other)")

        var lunch: Lunch? = null
        j.optJSONObject("lunch")?.let { l ->
            val a = time(l.opt("start")); val b = time(l.opt("end"))
            if (a == null || b == null || b <= a) errors.add("lunch needs start and end as HH:mm with end after start") else lunch = Lunch(true, a, b)
        }

        val subjects = ArrayList<TplSubject>()
        val keys = HashSet<String>()
        val sa = j.optJSONArray("subjects")
        if (sa == null || sa.length() == 0) errors.add("No subjects")
        else for (i in 0 until sa.length()) {
            val o = sa.optJSONObject(i) ?: continue
            val key = o.optString("key").trim()
            val name = o.optString("name").trim()
            if (key.isEmpty() || name.isEmpty()) { errors.add("Subject #${i + 1} needs \"key\" and \"name\""); continue }
            if (!keys.add(key)) errors.add("Duplicate subject key \"$key\"")
            val kind = if (o.optString("kind").equals("lab", true)) SubjectKind.LAB else SubjectKind.LECTURE
            subjects.add(TplSubject(key, name.take(50), o.optString("code").trim().take(14), o.optString("teacher").trim().take(40), kind, Core.weight(o.optInt("labW", 1))))
        }

        val days = LinkedHashMap<Int, List<TplEntry>>()
        val tt = j.optJSONObject("timetable")
        if (tt == null) errors.add("Missing \"timetable\"")
        else for (k in tt.keys()) {
            val d = k.toIntOrNull()
            if (d == null || d !in 1..6) { errors.add("Timetable day \"$k\" must be 1 (Mon) to 6 (Sat); Sunday is always a holiday"); continue }
            val arr = tt.optJSONArray(k) ?: continue
            val list = ArrayList<TplEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val sub = o.optString("subject").trim()
                val a = time(o.opt("start")); val b = time(o.opt("end"))
                if (sub !in keys) { errors.add("Day $d: unknown subject \"$sub\""); continue }
                if (a == null || b == null || b <= a) { errors.add("Day $d, $sub: start/end must be HH:mm with end after start"); continue }
                val n = if (o.has("lectures")) o.optInt("lectures", 1).coerceIn(1, 6) else null
                list.add(TplEntry(sub, a, b, o.optString("room").trim().take(20), n))
            }
            list.sortBy { it.start }
            for (i in 1 until list.size) if (list[i].start < list[i - 1].end) errors.add("Day $d: ${list[i - 1].subject} and ${list[i].subject} overlap")
            if (lunch != null) for (e in list) if (e.start < lunch!!.end && e.end > lunch!!.start) errors.add("Day $d: ${e.subject} runs into the lunch break")
            days[d] = list
        }
        if (errors.isNotEmpty()) return ParseResult(null, errors)
        return ParseResult(Template(id, level, branch, j.optString("semester").trim().take(4), title.take(60), j.optString("note").trim().take(200), lunch, subjects, days), emptyList())
    }

    /** Is this template for the chosen level / branch? (case-insensitive) */
    fun matches(t: Template, level: String, branch: String): Boolean =
        t.branch.equals(branch.trim(), true) && (level.isEmpty() || t.level == level)

    /**
     * Fills [db] with the template: its subjects and weekly timetable replace the current ones (marks of the old
     * subjects are removed; holidays, notes and biometric records stay). Settings other than the lunch time are kept.
     */
    fun apply(db: Db, t: Template): Db {
        var base = db
        for (s in db.subjects) base = Core.deleteSubject(base, s.id)
        val period = db.settings.periodLen
        val idByKey = HashMap<String, String>()
        val subjects = ArrayList<Subject>()
        for ((i, s) in t.subjects.withIndex()) {
            if (subjects.size >= Core.MAX_SUBJECTS) break
            val id = Core.uid()
            idByKey[s.key] = id
            subjects.add(Subject(id, s.name, s.code, s.teacher, Core.SUBJECT_COLORS[i % Core.SUBJECT_COLORS.size], null, 0, 0, s.kind, s.labW))
        }
        val tt = LinkedHashMap<Int, List<Entry>>()
        for (d in 0..6) {
            tt[d] = t.days[d].orEmpty().mapNotNull { e ->
                val sid = idByKey[e.subject] ?: return@mapNotNull null
                val sj = subjects.first { it.id == sid }
                val w = if (sj.kind == SubjectKind.LAB) sj.labW
                else e.lectures ?: Math.round((e.end - e.start).toDouble() / period).toInt().coerceIn(1, 6)
                Entry(Core.uid(), sid, e.start, e.end, e.room, w)
            }
        }
        val s = base.settings
        val st = s.copy(
            lunch = t.lunch ?: s.lunch, branch = t.branch, level = t.level,
            semester = t.semester.ifEmpty { s.semester }, templateId = t.id,
            days = (s.days + t.days.filterValues { it.isNotEmpty() }.keys).filter { it != 0 }.distinct().sorted(),
        )
        return base.copy(settings = st, subjects = subjects, timetable = tt)
    }
}

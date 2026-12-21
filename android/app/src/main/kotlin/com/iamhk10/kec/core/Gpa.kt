package com.iamhk10.kec.core

/** SGPA / CGPA maths and the grade scales offered by the calculator. */
object Gpa {
    data class GradeOpt(val label: String, val points: Double)
    /** [grades] empty = "custom": the user types the grade points of each course. */
    data class Scale(val id: String, val name: String, val max: Double, val grades: List<GradeOpt>)

    val SCALES: List<Scale> = listOf(
        Scale("o10", "10-point \u00b7 O A+ A B+ B C P F", 10.0, listOf("O" to 10.0, "A+" to 9.0, "A" to 8.0, "B+" to 7.0, "B" to 6.0, "C" to 5.0, "P" to 4.0, "F" to 0.0).map { GradeOpt(it.first, it.second) }),
        Scale("oe10", "10-point \u00b7 O E A B C D F", 10.0, listOf("O" to 10.0, "E" to 9.0, "A" to 8.0, "B" to 7.0, "C" to 6.0, "D" to 5.0, "F" to 0.0).map { GradeOpt(it.first, it.second) }),
        Scale("iit10", "10-point \u00b7 AA AB BB BC CC CD DD FF", 10.0, listOf("AA" to 10.0, "AB" to 9.0, "BB" to 8.0, "BC" to 7.0, "CC" to 6.0, "CD" to 5.0, "DD" to 4.0, "FF" to 0.0).map { GradeOpt(it.first, it.second) }),
        Scale("four", "4-point \u00b7 A B C D F", 4.0, listOf("A" to 4.0, "B" to 3.0, "C" to 2.0, "D" to 1.0, "F" to 0.0).map { GradeOpt(it.first, it.second) }),
        Scale("custom", "Custom \u00b7 type the grade points", 10.0, emptyList()),
    )

    fun scale(id: String): Scale = SCALES.firstOrNull { it.id == id } ?: SCALES[0]

    /** Credits that count: only courses with a grade chosen / points typed. */
    fun credits(g: GpaSem): Double =
        if (g.courses.isEmpty()) (g.quickCredits ?: 0.0) else g.courses.filter { it.graded && it.credits > 0 }.sumOf { it.credits }

    /** Weight of a semester in the CGPA. Quick semesters without credits count as one unit. */
    private fun weight(g: GpaSem): Double {
        val c = credits(g)
        return if (c > 0) c else if (g.courses.isEmpty() && g.quickSgpa != null) 1.0 else 0.0
    }

    fun sgpa(g: GpaSem): Double? {
        if (g.courses.isEmpty()) return g.quickSgpa
        val done = g.courses.filter { it.graded && it.credits > 0 }
        val cr = done.sumOf { it.credits }
        return if (cr > 0) done.sumOf { it.credits * it.gp } / cr else null
    }

    fun cgpa(list: List<GpaSem>): Double? {
        var num = 0.0
        var den = 0.0
        for (g in list) {
            val s = sgpa(g) ?: continue
            val w = weight(g)
            if (w <= 0) continue
            num += s * w
            den += w
        }
        return if (den > 0) num / den else null
    }

    fun totalCredits(list: List<GpaSem>): Double = list.sumOf { credits(it) }

    fun percent(cgpa: Double?, factor: Double): Double? = cgpa?.let { it * factor }

    /** SGPA needed in the next semester ([nextCredits]) to reach [target] CGPA. */
    fun neededSgpa(cgpa: Double, creditsDone: Double, nextCredits: Double, target: Double): Double? {
        if (nextCredits <= 0) return null
        return (target * (creditsDone + nextCredits) - cgpa * creditsDone) / nextCredits
    }

    /** CGPA after one more semester with [sgpa] over [nextCredits]. */
    fun cgpaAfter(cgpa: Double, creditsDone: Double, nextCredits: Double, sgpa: Double): Double? {
        val den = creditsDone + nextCredits
        return if (den > 0) (cgpa * creditsDone + sgpa * nextCredits) / den else null
    }

    fun fmt(v: Double?, digits: Int = 2): String = if (v == null) "\u2014" else String.format(java.util.Locale.US, "%.${digits}f", v)

    /** Credits like 3 or 2.5 without a trailing ".0". */
    fun fmtCredits(v: Double): String = if (v == Math.floor(v)) v.toInt().toString() else String.format(java.util.Locale.US, "%.1f", v)
}

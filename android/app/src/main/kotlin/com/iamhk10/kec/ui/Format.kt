package com.iamhk10.kec.ui

import androidx.compose.ui.graphics.Color
import com.iamhk10.kec.core.Advice
import com.iamhk10.kec.core.AdviceState
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.ui.components.Tone
import java.time.LocalDate

val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
val MONTHS_LONG = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

fun dateLong(d: LocalDate) = "${Core.DAY_NAMES[Core.dow(d)]}, ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]} ${d.year}"
fun dateShort(d: LocalDate) = "${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"
fun dateMid(d: LocalDate) = "${Core.DAY_SHORT[Core.dow(d)]}, ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"

fun plural(n: Int, one: String, many: String = one + "s") = "$n " + if (n == 1) one else many

fun greeting(hour: Int): String = when {
    hour < 5 -> "Good night"
    hour < 12 -> "Good morning"
    hour < 17 -> "Good afternoon"
    else -> "Good evening"
}

fun adviceText(a: Advice): String = when (a.state) {
    AdviceState.NONE -> "No classes counted yet"
    AdviceState.SAFE -> "Can skip " + plural(a.bunk, "class", "classes")
    AdviceState.EDGE -> "At target \u2014 don't skip any"
    AdviceState.LOW -> if (a.need == null) "Target is 100% \u2014 can't recover"
    else "Attend the next " + plural(a.need, "class", "classes") + " in a row"
}

fun adviceTone(a: Advice): Tone = when (a.state) {
    AdviceState.SAFE -> Tone.OK
    AdviceState.EDGE -> Tone.WARN
    AdviceState.LOW -> Tone.BAD
    AdviceState.NONE -> Tone.NEUTRAL
}

fun timeRange(start: Int?, end: Int?, h24: Boolean): String {
    if (start == null) return ""
    return Core.fmtTime(start, h24) + if (end != null) " – " + Core.fmtTime(end, h24) else ""
}

fun parseColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (e: Exception) {
    Color(0xFF8A826F)
}

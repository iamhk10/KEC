package com.iamhk10.kec.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val GLYPHS: Map<Char, List<String>> = mapOf(
    '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    '2' to listOf("01110", "10001", "00001", "00010", "00100", "01000", "11111"),
    '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
    '6' to listOf("00110", "01000", "10000", "11110", "10001", "10001", "01110"),
    '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    '9' to listOf("01110", "10001", "10001", "01111", "00001", "00010", "01100"),
    '.' to listOf("0", "0", "0", "0", "0", "0", "1"),
    ':' to listOf("0", "0", "1", "0", "1", "0", "0"),
    '-' to listOf("00000", "00000", "00000", "11111", "00000", "00000", "00000"),
    '%' to listOf("11001", "11010", "00010", "00100", "01000", "01011", "10011"),
    ' ' to listOf("00", "00", "00", "00", "00", "00", "00"),
    'A' to listOf("01110", "10001", "10001", "11111", "10001", "10001", "10001"),
    'C' to listOf("01110", "10001", "10000", "10000", "10000", "10001", "01110"),
    'D' to listOf("11110", "10001", "10001", "10001", "10001", "10001", "11110"),
    'E' to listOf("11111", "10000", "10000", "11110", "10000", "10000", "11111"),
    'I' to listOf("01110", "00100", "00100", "00100", "00100", "00100", "01110"),
    'L' to listOf("10000", "10000", "10000", "10000", "10000", "10000", "11111"),
    'N' to listOf("10001", "11001", "10101", "10011", "10001", "10001", "10001"),
    'O' to listOf("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
    'P' to listOf("11110", "10001", "10001", "11110", "10000", "10000", "10000"),
    'V' to listOf("10001", "10001", "10001", "10001", "10001", "01010", "00100"),
    'W' to listOf("10001", "10001", "10001", "10101", "10101", "11011", "10001"),
)

/** LED-style dot-matrix text (digits, a few symbols and letters). Unlit dots stay faintly visible. */
@Composable
fun DotText(text: String, color: Color, dot: Dp = 5.dp, modifier: Modifier = Modifier, unlit: Float = 0.13f) {
    val glyphs = text.uppercase().map { GLYPHS[it] ?: GLYPHS['-']!! }
    val cols = glyphs.sumOf { it[0].length } + (glyphs.size - 1).coerceAtLeast(0)
    Canvas(modifier.size(dot * cols.coerceAtLeast(1), dot * 7)) {
        val p = dot.toPx()
        val r = p * 0.36f
        var x = 0
        for (g in glyphs) {
            for (row in 0 until 7) for (col in g[row].indices) {
                val lit = g[row][col] == '1'
                drawCircle(if (lit) color else color.copy(alpha = unlit), r, Offset((x + col + 0.5f) * p, (row + 0.5f) * p))
            }
            x += g[0].length + 1
        }
    }
}

/** Progress made of thin ticks, with a taller marker at the head (and a dim one at [marker], e.g. the target). */
@Composable
fun TickBar(fraction: Float, color: Color, modifier: Modifier = Modifier, ticks: Int = 56, marker: Float? = null, height: Dp = 24.dp) {
    val f = animatedFloat(fraction.coerceIn(0f, 1f), 900)
    Canvas(modifier.fillMaxWidth().height(height)) {
        val gap = size.width / ticks
        val w = gap * 0.36f
        for (i in 0 until ticks) {
            val x = gap * (i + 0.5f)
            val lit = (i + 0.5f) / ticks <= f
            val h = size.height * if (lit) 0.62f else 0.5f
            drawLine(color.copy(alpha = if (lit) 0.95f else 0.3f), Offset(x, (size.height - h) / 2), Offset(x, (size.height + h) / 2), strokeWidth = w, cap = StrokeCap.Round)
        }
        if (marker != null) {
            val mx = size.width * marker.coerceIn(0f, 1f)
            drawLine(color.copy(alpha = 0.55f), Offset(mx, size.height * 0.08f), Offset(mx, size.height * 0.92f), strokeWidth = w * 0.6f, cap = StrokeCap.Round)
        }
        val hx = (size.width * f).coerceIn(w, size.width - w)
        drawLine(color, Offset(hx, 0f), Offset(hx, size.height), strokeWidth = w * 2.1f, cap = StrokeCap.Round)
    }
}

/** Whether big numbers are drawn as bold serif text (user setting) instead of LED dots. */
val LocalSerifDigits = compositionLocalOf { false }

/** A big number in the user's chosen style: LED dots, or bold serif text. [unit] (e.g. "%") is drawn smaller next to it. */
@Composable
fun BigNumber(text: String, color: Color, dot: Dp = 5.dp, modifier: Modifier = Modifier, unit: String? = null) {
    if (LocalSerifDigits.current) {
        Row(modifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text, color = color, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, fontSize = (dot.value * 9.5f).sp, lineHeight = (dot.value * 10.5f).sp, maxLines = 1)
            if (unit != null) Text(unit, color = color.copy(alpha = 0.85f), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = (dot.value * 4.5f).sp, modifier = Modifier.padding(bottom = (dot.value * 1.2f).dp))
        }
    } else {
        Row(modifier, verticalAlignment = Alignment.Bottom) {
            DotText(text, color, dot)
            if (unit != null) DotText(unit, color.copy(alpha = 0.85f), dot * 0.55f, Modifier.padding(start = dot * 1.5f, bottom = dot * 0.4f))
        }
    }
}

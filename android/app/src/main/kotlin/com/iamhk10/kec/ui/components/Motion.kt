package com.iamhk10.kec.ui.components

import android.app.TimePickerDialog
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.ui.theme.KecTheme

/** Fade + slide-up entrance, staggered by [index]. Does nothing when animations are off. */
fun Modifier.staggerIn(index: Int, maxStagger: Int = 8): Modifier = composed {
    val on = LocalAnim.current
    val p = remember { Animatable(if (on) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (on && p.value < 1f) p.animateTo(1f, tween(420, delayMillis = minOf(index, maxStagger) * 55, easing = FastOutSlowInEasing))
    }
    graphicsLayer {
        alpha = p.value
        translationY = (1f - p.value) * 28.dp.toPx()
    }
}

/** Gentle "breathing" glow for things that need attention (risky, unmarked). */
fun Modifier.pulse(active: Boolean = true, low: Float = 0.55f): Modifier = composed {
    if (!active || !LocalAnim.current) this else {
        val t = rememberInfiniteTransition(label = "pulse")
        val a by t.animateFloat(1f, low, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse-a")
        graphicsLayer { alpha = a }
    }
}

/** Slow vertical float (lunch icon). */
fun Modifier.bob(amplitude: Dp = 3.dp): Modifier = composed {
    if (!LocalAnim.current) this else {
        val t = rememberInfiniteTransition(label = "bob")
        val y by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob-y")
        graphicsLayer { translationY = y * amplitude.toPx() }
    }
}

/** Slow rotation (holiday sun). */
fun Modifier.slowSpin(durationMs: Int = 14000): Modifier = composed {
    if (!LocalAnim.current) this else {
        val t = rememberInfiniteTransition(label = "spin")
        val r by t.animateFloat(0f, 360f, infiniteRepeatable(tween(durationMs, easing = LinearEasing)), label = "spin-r")
        graphicsLayer { rotationZ = r }
    }
}

/** Animated count-up for numbers; returns the current value. */
@Composable
fun animatedFloat(target: Float, durationMs: Int = 700): Float {
    val on = LocalAnim.current
    val v by animateFloatAsState(target, if (on) tween(durationMs, easing = FastOutSlowInEasing) else tween(0), label = "count")
    return v
}

@Composable
fun CountUpText(value: Int, style: androidx.compose.ui.text.TextStyle, color: Color, modifier: Modifier = Modifier, suffix: String = "") {
    val v = animatedFloat(value.toFloat())
    Text("${v.toInt().coerceAtLeast(0)}$suffix", style = style, color = color, modifier = modifier, maxLines = 1)
}

/** Round profile picture, or the initials on a gold ring when there is no photo. */
@Composable
fun Avatar(photo: ImageBitmap?, initials: String, size: Dp, modifier: Modifier = Modifier, ring: Color? = null) {
    val c = KecTheme.c
    val ringColor = ring ?: c.gold
    Box(
        modifier.size(size).clip(CircleShape).border(2.dp, ringColor, CircleShape).padding(3.dp).clip(CircleShape)
            .background(Brush.linearGradient(listOf(c.gold.copy(alpha = 0.9f), c.acc))),
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) Image(photo, null, Modifier.size(size), contentScale = ContentScale.Crop)
        else Text(initials.take(2).uppercase().ifEmpty { "K" }, style = MaterialTheme.typography.titleLarge.copy(fontSize = (size.value * 0.36f).sp), color = Color.White)
    }
}

/** Compact tappable time (e.g. biometric in / out). Long-press the clear icon to unset. */
@Composable
fun TimeChip(label: String, minutes: Int?, h24: Boolean, onPick: (Int) -> Unit, onClear: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val c = KecTheme.c
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier.clip(shape).background(c.surface2).border(1.dp, c.line, shape)
            .clickable {
                val theme = if (c.dark) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert
                val m = minutes ?: (9 * 60 + 30)
                TimePickerDialog(ctx, theme, { _, h, mm -> onPick(h * 60 + mm) }, m / 60, m % 60, h24).show()
            }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(KIcons.Clock, null, Modifier.size(15.dp), tint = c.acc)
        Spacer(Modifier.width(7.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.ink3)
        Spacer(Modifier.width(6.dp))
        Text(minutes?.let { Core.fmtTime(it, h24) } ?: "Add", style = MaterialTheme.typography.titleSmall, color = if (minutes != null) c.ink else c.acc)
        if (minutes != null && onClear != null) {
            Spacer(Modifier.width(6.dp))
            Icon(KIcons.X, "Clear", Modifier.size(14.dp).clickable(onClick = onClear), tint = c.ink3)
        }
    }
}

/** The app logo (same artwork as the launcher icon): attendance ring with a tick on a navy gradient. */
@Composable
fun KecLogo(size: Dp, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier.size(size).clip(RoundedCornerShape(size * 0.24f))) {
        val w = this.size.width
        drawRect(
            Brush.linearGradient(listOf(Color(0xFF0B1F3A), Color(0xFF2B5189)), androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Offset(w, w)),
        )
        val u = w / 108f * 1.3f
        val ctr = w / 2f
        val r = 24f * u
        val sw = 6f * u
        drawCircle(Color(0x33FFFFFF), r, androidx.compose.ui.geometry.Offset(ctr, ctr), style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
        drawArc(
            Color(0xFFF2B84B), -90f, 270f, false, androidx.compose.ui.geometry.Offset(ctr - r, ctr - r), androidx.compose.ui.geometry.Size(2 * r, 2 * r),
            style = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round),
        )
        fun pt(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(ctr + (x - 54f) * u, ctr + (y - 54f) * u)
        val tick = androidx.compose.ui.graphics.Path().apply { moveTo(pt(43f, 55f).x, pt(43f, 55f).y); lineTo(pt(51f, 63f).x, pt(51f, 63f).y); lineTo(pt(66f, 46f).x, pt(66f, 46f).y) }
        drawPath(
            tick, Color.White,
            style = androidx.compose.ui.graphics.drawscope.Stroke(6.5f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round),
        )
    }
}

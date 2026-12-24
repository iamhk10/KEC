package com.iamhk10.kec.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.iamhk10.kec.core.Dish
import com.iamhk10.kec.core.DishKind
import com.iamhk10.kec.ui.theme.KecTheme

private val Ink = Color(0xFF5C4033)
private val Cream = Color(0xFFFFF3D6)
private val Gold = Color(0xFFE9A23B)
private val GoldLight = Color(0xFFF6C873)
private val Brown = Color(0xFF9A5B22)

/** Small pen that draws in a 100 x 100 box scaled to the canvas. */
private class Pen(val ds: DrawScope, val u: Float) {
    fun circle(x: Float, y: Float, r: Float, c: Color) = ds.drawCircle(c, r * u, Offset(x * u, y * u))
    fun oval(l: Float, t: Float, w: Float, h: Float, c: Color) = ds.drawOval(c, Offset(l * u, t * u), Size(w * u, h * u))
    fun rect(l: Float, t: Float, w: Float, h: Float, rad: Float, c: Color) =
        ds.drawRoundRect(c, Offset(l * u, t * u), Size(w * u, h * u), CornerRadius(rad * u))
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, c: Color) =
        ds.drawLine(c, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), w * u, StrokeCap.Round)
    fun poly(c: Color, vararg pts: Float) {
        val p = Path()
        p.moveTo(pts[0] * u, pts[1] * u)
        var i = 2
        while (i < pts.size) { p.lineTo(pts[i] * u, pts[i + 1] * u); i += 2 }
        p.close()
        ds.drawPath(p, c)
    }
    fun bowl(c: Color, top: Float = 50f) {
        val p = Path()
        p.moveTo(10f * u, top * u); p.lineTo(90f * u, top * u)
        p.cubicTo(90f * u, (top + 34f) * u, 68f * u, 90f * u, 50f * u, 90f * u)
        p.cubicTo(32f * u, 90f * u, 10f * u, (top + 34f) * u, 10f * u, top * u)
        p.close()
        ds.drawPath(p, c)
        line(8f, top, 92f, top, 5f, c)
    }
    fun wave(x1: Float, y: Float, x2: Float, c: Color, w: Float = 3f, amp: Float = 4f) {
        val p = Path()
        val mid = (x1 + x2) / 2
        val q1 = (x1 + mid) / 2
        val q2 = (mid + x2) / 2
        p.moveTo(x1 * u, y * u)
        p.cubicTo(q1 * u, (y - amp * 2) * u, q1 * u, (y - amp * 2) * u, mid * u, y * u)
        p.cubicTo(q2 * u, (y + amp * 2) * u, q2 * u, (y + amp * 2) * u, x2 * u, y * u)
        ds.drawPath(p, c, style = Stroke(w * u, cap = StrokeCap.Round))
    }
    fun steam(x: Float, y: Float, c: Color) {
        val p = Path()
        p.moveTo(x * u, y * u)
        p.cubicTo((x - 7f) * u, (y - 6f) * u, (x + 7f) * u, (y - 12f) * u, x * u, (y - 18f) * u)
        ds.drawPath(p, c, style = Stroke(3.2f * u, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawDish(kind: DishKind) {
    val u = size.minDimension / 100f
    val g = Pen(this, u)
    when (kind) {
        DishKind.PANEER -> {
            val edge = Color(0xFFE2B25A)
            g.rect(30f, 14f, 38f, 38f, 9f, edge); g.rect(33f, 17f, 32f, 32f, 7f, Cream)
            g.rect(10f, 48f, 38f, 38f, 9f, edge); g.rect(13f, 51f, 32f, 32f, 7f, Cream)
            g.rect(52f, 48f, 38f, 38f, 9f, edge); g.rect(55f, 51f, 32f, 32f, 7f, Cream)
            listOf(44f to 30f, 54f to 38f, 26f to 66f, 36f to 72f, 70f to 64f, 76f to 74f).forEach { g.circle(it.first, it.second, 2.4f, Color(0xFFF0D8A0)) }
            g.circle(76f, 22f, 6f, Color(0xFF37B24D)); g.circle(84f, 28f, 4f, Color(0xFF2F9E44))
        }
        DishKind.CHICKEN -> rotate(38f, Offset(50f * u, 50f * u)) {
            g.rect(44f, 52f, 12f, 38f, 5f, Color(0xFFF1E7D0))
            g.circle(43f, 90f, 7f, Color(0xFFF1E7D0)); g.circle(57f, 90f, 7f, Color(0xFFF1E7D0))
            g.oval(20f, 8f, 60f, 56f, Color(0xFFB4561B))
            g.oval(27f, 14f, 40f, 34f, Color(0xFFD9822B))
            g.oval(33f, 18f, 18f, 12f, Color(0xFFF0AE5A))
        }
        DishKind.FISH -> {
            g.poly(Color(0xFF1C7ED6), 70f, 50f, 94f, 28f, 94f, 72f)
            g.poly(Color(0xFF1C7ED6), 36f, 34f, 52f, 14f, 62f, 38f)
            g.oval(8f, 28f, 70f, 44f, Color(0xFF4DABF7))
            g.oval(16f, 48f, 52f, 18f, Color(0xFFA5D8FF))
            g.line(52f, 36f, 52f, 64f, 3f, Color(0xFF1C7ED6)); g.line(62f, 38f, 62f, 62f, 3f, Color(0xFF1C7ED6))
            g.circle(26f, 46f, 6f, Color.White); g.circle(27f, 46f, 3f, Color(0xFF212529))
        }
        DishKind.EGG -> {
            g.oval(10f, 18f, 80f, 66f, Color(0xFFDEE2E6))
            g.oval(12f, 16f, 76f, 62f, Color.White)
            g.circle(30f, 70f, 14f, Color.White); g.circle(72f, 30f, 13f, Color.White)
            g.circle(50f, 48f, 19f, Color(0xFFFFA94D)); g.circle(50f, 48f, 15f, Color(0xFFFFC43D))
            g.circle(44f, 42f, 5f, Color(0xFFFFE08A))
        }
        DishKind.PURI -> {
            g.circle(50f, 54f, 38f, Color(0xFFC77B1E)); g.circle(50f, 50f, 38f, Gold)
            g.circle(44f, 44f, 26f, GoldLight)
            g.oval(24f, 26f, 22f, 12f, Color(0xFFFBE2A6))
            listOf(66f to 62f, 58f to 74f, 74f to 46f, 36f to 68f).forEach { g.circle(it.first, it.second, 3f, Color(0xFFB8691A)) }
        }
        DishKind.ROTI -> {
            g.circle(50f, 52f, 40f, Color(0xFFCB9A55)); g.circle(50f, 50f, 40f, Color(0xFFE9C384))
            g.circle(50f, 50f, 32f, Color(0xFFF1D29A))
            listOf(34f to 40f, 60f to 34f, 66f to 58f, 40f to 64f, 52f to 50f, 76f to 44f, 28f to 56f).forEach { g.circle(it.first, it.second, 4.4f, Color(0xFFB57A35)) }
        }
        DishKind.PARATHA -> {
            g.poly(Color(0xFFB98234), 50f, 8f, 94f, 84f, 6f, 84f)
            g.poly(Color(0xFFE2B15C), 50f, 16f, 86f, 78f, 14f, 78f)
            g.line(26f, 62f, 74f, 62f, 3f, Color(0xFFC08A3E)); g.line(36f, 44f, 64f, 44f, 3f, Color(0xFFC08A3E))
            g.circle(50f, 30f, 3f, Color(0xFFB57A35)); g.circle(40f, 70f, 3f, Color(0xFFB57A35)); g.circle(62f, 70f, 3f, Color(0xFFB57A35))
        }
        DishKind.RICE -> {
            g.oval(16f, 18f, 68f, 54f, Color(0xFFDEE2E6)); g.oval(18f, 16f, 64f, 52f, Color.White)
            listOf(36f to 34f, 50f to 26f, 62f to 38f, 44f to 46f, 30f to 50f, 58f to 52f).forEach { g.line(it.first, it.second, it.first + 6f, it.second + 3f, 2.6f, Color(0xFFCED4DA)) }
            g.bowl(Color(0xFF4C6EF5), 52f)
            g.line(22f, 66f, 78f, 66f, 3f, Color(0xFF748FFC))
        }
        DishKind.DAL -> {
            g.bowl(Color(0xFFD9480F), 44f)
            g.oval(11f, 34f, 78f, 24f, Color(0xFFE67700)); g.oval(14f, 35f, 72f, 19f, Color(0xFFFFD43B))
            listOf(34f to 44f, 52f to 41f, 66f to 46f, 44f to 48f).forEach { g.circle(it.first, it.second, 2.6f, Color(0xFFF59F00)) }
            g.circle(60f, 42f, 3f, Color(0xFF2F9E44))
        }
        DishKind.RICE_DAL -> {
            g.bowl(Color(0xFF4C6EF5), 48f)
            g.oval(46f, 36f, 42f, 20f, Color(0xFFFFD43B)); g.oval(52f, 41f, 8f, 5f, Color(0xFFF59F00))
            g.oval(12f, 20f, 46f, 36f, Color(0xFFDEE2E6)); g.oval(14f, 18f, 42f, 34f, Color.White)
            g.line(26f, 34f, 32f, 37f, 2.6f, Color(0xFFCED4DA)); g.line(38f, 28f, 44f, 31f, 2.6f, Color(0xFFCED4DA))
        }
        DishKind.CHOLE -> {
            g.bowl(Color(0xFFC92A2A), 44f)
            g.oval(11f, 33f, 78f, 26f, Color(0xFF8A4B14))
            listOf(26f to 44f, 38f to 40f, 50f to 45f, 62f to 40f, 74f to 44f, 44f to 51f, 58f to 50f, 32f to 50f).forEach { g.circle(it.first, it.second, 5.4f, Color(0xFFD9A441)) }
            g.circle(62f, 36f, 3f, Color(0xFF2F9E44))
        }
        DishKind.BHATURE -> {
            g.oval(4f, 16f, 66f, 46f, Color(0xFFC77B1E)); g.oval(4f, 12f, 66f, 46f, Gold); g.oval(12f, 18f, 46f, 22f, GoldLight)
            g.oval(30f, 44f, 66f, 46f, Color(0xFFC77B1E)); g.oval(30f, 40f, 66f, 46f, Gold); g.oval(38f, 46f, 46f, 22f, GoldLight)
            listOf(60f to 24f, 22f to 44f, 74f to 72f, 50f to 78f).forEach { g.circle(it.first, it.second, 2.8f, Color(0xFFB8691A)) }
        }
        DishKind.ALOO -> {
            g.oval(10f, 24f, 80f, 56f, Color(0xFF9C6B3A)); g.oval(12f, 22f, 76f, 52f, Color(0xFFD2A56B))
            g.oval(22f, 28f, 30f, 14f, Color(0xFFE8C99A))
            listOf(60f to 40f, 40f to 56f, 70f to 58f, 28f to 52f).forEach { g.circle(it.first, it.second, 3f, Color(0xFF8A5A2B)) }
        }
        DishKind.SABZI -> {
            g.bowl(Color(0xFF2F9E44), 44f)
            g.oval(11f, 33f, 78f, 26f, Color(0xFFE8590C))
            g.circle(30f, 44f, 6f, Color(0xFF51CF66)); g.circle(46f, 40f, 6f, Color(0xFFFFD43B)); g.circle(62f, 45f, 6.5f, Color(0xFF51CF66)); g.circle(74f, 40f, 4.5f, Color(0xFFFFA94D)); g.circle(44f, 50f, 5f, Color(0xFFFFD8A8))
        }
        DishKind.SAMOSA -> {
            g.poly(Color(0xFFB8691A), 50f, 8f, 94f, 86f, 6f, 86f)
            g.poly(Color(0xFFE0A030), 50f, 18f, 84f, 80f, 16f, 80f)
            g.poly(Color(0xFFF2C46A), 50f, 28f, 66f, 62f, 34f, 62f)
            g.line(24f, 78f, 76f, 78f, 3f, Color(0xFFB8691A))
        }
        DishKind.TEA -> {
            g.oval(8f, 72f, 84f, 16f, Color(0xFFCED4DA)); g.oval(10f, 70f, 80f, 14f, Color(0xFFF1F3F5))
            g.circle(76f, 52f, 11f, Color(0xFFADB5BD)); g.circle(76f, 52f, 6.5f, Color(0xFFF8F9FA))
            val p = Path(); p.moveTo(18f * u, 38f * u); p.lineTo(78f * u, 38f * u); p.cubicTo(78f * u, 76f * u, 62f * u, 78f * u, 48f * u, 78f * u); p.cubicTo(34f * u, 78f * u, 18f * u, 76f * u, 18f * u, 38f * u); p.close()
            drawPath(p, Color(0xFFF8F9FA))
            g.oval(18f, 33f, 60f, 12f, Color(0xFF9C5A1F)); g.oval(22f, 35f, 52f, 7f, Color(0xFFC98A4B))
            g.steam(38f, 28f, Color(0xFFADB5BD)); g.steam(56f, 28f, Color(0xFFADB5BD))
        }
        DishKind.MILK -> {
            g.poly(Color(0xFFA5D8FF), 22f, 16f, 78f, 16f, 70f, 90f, 30f, 90f)
            g.poly(Color.White, 26f, 30f, 74f, 30f, 68f, 86f, 32f, 86f)
            g.line(30f, 40f, 34f, 78f, 3f, Color(0xFFE7F5FF))
            g.rect(20f, 12f, 60f, 8f, 4f, Color(0xFF74C0FC))
        }
        DishKind.SWEET -> {
            g.bowl(Color(0xFFF08C00), 52f)
            g.circle(34f, 44f, 17f, Color(0xFF5C2E0B)); g.circle(66f, 44f, 17f, Color(0xFF5C2E0B))
            g.circle(30f, 38f, 6f, Color(0xFF9C5A1F)); g.circle(62f, 38f, 6f, Color(0xFF9C5A1F))
            g.oval(12f, 52f, 76f, 12f, Color(0xFFFFC078))
        }
        DishKind.SALAD -> {
            g.oval(8f, 52f, 84f, 38f, Color(0xFFF1F3F5)); g.oval(12f, 50f, 76f, 32f, Color(0xFFDEE2E6))
            g.oval(14f, 26f, 40f, 34f, Color(0xFF51CF66)); g.oval(40f, 22f, 44f, 34f, Color(0xFF2F9E44)); g.oval(26f, 34f, 34f, 26f, Color(0xFF8CE99A))
            g.circle(66f, 58f, 13f, Color(0xFFE03131)); g.circle(62f, 54f, 4f, Color(0xFFFF8787))
            g.circle(30f, 62f, 10f, Color(0xFFB2F2BB)); g.circle(30f, 62f, 5f, Color(0xFF69DB7C))
        }
        DishKind.CURD -> {
            g.oval(16f, 24f, 68f, 34f, Color.White); g.oval(16f, 24f, 68f, 34f, Color(0xFFE9ECEF))
            g.oval(18f, 22f, 64f, 30f, Color.White)
            g.bowl(Color(0xFF7950F2), 46f)
            g.circle(40f, 34f, 3f, Color(0xFF51CF66)); g.circle(54f, 38f, 2.6f, Color(0xFF51CF66)); g.circle(64f, 32f, 3f, Color(0xFF2F9E44))
        }
        DishKind.NOODLES -> {
            g.wave(14f, 30f, 86f, Color(0xFFFFD43B), 5f, 6f); g.wave(14f, 40f, 86f, Color(0xFFFCC419), 5f, 6f)
            g.bowl(Color(0xFFF76707), 46f)
            g.line(60f, 6f, 82f, 40f, 3f, Color(0xFF8B5A2B)); g.line(70f, 4f, 90f, 36f, 3f, Color(0xFF8B5A2B))
        }
        DishKind.BREAD -> {
            val p = Path()
            p.moveTo(22f * u, 86f * u); p.lineTo(22f * u, 44f * u)
            p.cubicTo(6f * u, 38f * u, 8f * u, 12f * u, 34f * u, 14f * u); p.lineTo(66f * u, 14f * u)
            p.cubicTo(92f * u, 12f * u, 94f * u, 38f * u, 78f * u, 44f * u); p.lineTo(78f * u, 86f * u); p.close()
            drawPath(p, Color(0xFFB9772B))
            val q = Path()
            q.moveTo(28f * u, 80f * u); q.lineTo(28f * u, 40f * u)
            q.cubicTo(16f * u, 34f * u, 16f * u, 20f * u, 34f * u, 20f * u); q.lineTo(66f * u, 20f * u)
            q.cubicTo(84f * u, 20f * u, 84f * u, 34f * u, 72f * u, 40f * u); q.lineTo(72f * u, 80f * u); q.close()
            drawPath(q, Color(0xFFFFE8B8))
            g.circle(44f, 46f, 2.4f, Color(0xFFF0CD8C)); g.circle(58f, 58f, 2.4f, Color(0xFFF0CD8C)); g.circle(46f, 68f, 2.4f, Color(0xFFF0CD8C))
        }
        DishKind.POHA -> {
            g.circle(50f, 54f, 40f, Color(0xFFCED4DA)); g.circle(50f, 52f, 38f, Color(0xFFF8F9FA))
            g.oval(20f, 28f, 60f, 40f, Color(0xFFFFD43B)); g.oval(30f, 32f, 28f, 14f, Color(0xFFFFE066))
            listOf(34f to 52f, 50f to 58f, 62f to 46f, 44f to 40f).forEach { g.circle(it.first, it.second, 3.2f, Color(0xFFB5651D)) }
            g.circle(70f, 66f, 5f, Color(0xFF51CF66)); g.circle(30f, 38f, 3f, Color(0xFF2F9E44))
        }
        DishKind.DOSA -> {
            val p = Path()
            p.moveTo(8f * u, 74f * u); p.cubicTo(24f * u, 14f * u, 70f * u, 10f * u, 92f * u, 30f * u)
            p.cubicTo(70f * u, 36f * u, 40f * u, 56f * u, 8f * u, 74f * u); p.close()
            drawPath(p, Color(0xFFD9962F))
            val q = Path()
            q.moveTo(16f * u, 70f * u); q.cubicTo(30f * u, 24f * u, 62f * u, 20f * u, 84f * u, 30f * u)
            q.cubicTo(62f * u, 38f * u, 40f * u, 54f * u, 16f * u, 70f * u); q.close()
            drawPath(q, Color(0xFFF0C165))
            g.circle(40f, 40f, 3f, Color(0xFFB8691A)); g.circle(58f, 32f, 3f, Color(0xFFB8691A)); g.circle(28f, 54f, 3f, Color(0xFFB8691A))
            g.circle(80f, 74f, 12f, Color(0xFFF1F3F5)); g.circle(80f, 74f, 8f, Color(0xFF69DB7C))
        }
        DishKind.OTHER -> {
            g.circle(50f, 50f, 40f, Color(0xFFADB5BD)); g.circle(50f, 50f, 36f, Color(0xFFF1F3F5)); g.circle(50f, 50f, 25f, Color(0xFFE9ECEF))
            g.line(30f, 34f, 30f, 66f, 3.4f, Color(0xFF868E96)); g.line(24f, 34f, 24f, 46f, 3f, Color(0xFF868E96)); g.line(36f, 34f, 36f, 46f, 3f, Color(0xFF868E96))
            g.line(70f, 34f, 70f, 66f, 3.4f, Color(0xFF868E96)); g.oval(66f, 32f, 8f, 18f, Color(0xFF868E96))
        }
    }
}

/** The coloured picture for a kind of dish (paneer cubes, drumstick, fish, puri...). */
@Composable
fun DishIcon(kind: DishKind, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawDish(kind) }
}

/** Green square = vegetarian, red = non-vegetarian (the usual food label in India). */
@Composable
fun VegMark(veg: Boolean, size: Dp = 11.dp, modifier: Modifier = Modifier) {
    val col = if (veg) Color(0xFF2F9E44) else Color(0xFFD9480F)
    Box(modifier.size(size).clip(RoundedCornerShape(2.dp)).background(Color.White).border(1.2.dp, col, RoundedCornerShape(2.dp)), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size * 0.45f).clip(if (veg) CircleShape else RoundedCornerShape(1.dp)).background(col))
    }
}

/** A dish as a chip: its picture, veg mark and name. */
@Composable
fun DishChip(name: String, modifier: Modifier = Modifier, onRemove: (() -> Unit)? = null, onClick: (() -> Unit)? = null) {
    val c = KecTheme.c
    val kind = Dish.kindOf(name)
    Row(
        modifier.clip(CircleShape).background(c.surface2).border(1.dp, c.line, CircleShape)
            .then(if (onClick != null) Modifier.bounceClick(onClick = onClick) else Modifier)
            .padding(start = 5.dp, end = if (onRemove != null) 4.dp else 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(c.surface), contentAlignment = Alignment.Center) { DishIcon(kind, 24.dp) }
        Text(name, style = MaterialTheme.typography.labelLarge, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 2.dp))
        VegMark(kind.veg)
        if (onRemove != null) {
            Box(Modifier.size(26.dp).clip(CircleShape).bounceClick(onClick = onRemove), contentAlignment = Alignment.Center) {
                Icon(KIcons.X, "Remove $name", Modifier.size(14.dp), tint = c.ink3)
            }
        }
    }
}

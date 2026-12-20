package com.iamhk10.kec.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.ui.theme.KecTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Whether animations are enabled (user setting). */
val LocalAnim = compositionLocalOf { true }

/** Whether haptic feedback is enabled (user setting). */
val LocalHaptics = compositionLocalOf { true }

enum class Tone { NEUTRAL, OK, BAD, WARN, ACC, DUTY }

@Composable
fun toneColor(t: Tone): Color {
    val c = KecTheme.c
    return when (t) {
        Tone.NEUTRAL -> c.ink2
        Tone.OK -> c.ok
        Tone.BAD -> c.bad
        Tone.WARN -> c.warn
        Tone.ACC -> c.acc
        Tone.DUTY -> c.duty
    }
}

@Composable
fun <T> animSpec(ms: Int = 300) = if (LocalAnim.current) tween<T>(ms, easing = FastOutSlowInEasing) else snap()

@Composable
fun rememberHaptic(): (Boolean) -> Unit {
    val h = LocalHapticFeedback.current
    val on = LocalHaptics.current
    return { strong -> if (on) h.performHapticFeedback(if (strong) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove) }
}

// ------------------------------------------------------------------ modifiers

fun Modifier.bounceClick(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val animate = LocalAnim.current
    val sc by animateFloatAsState(
        targetValue = if (pressed && enabled && animate) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "bounce",
    )
    this
        .graphicsLayer { scaleX = sc; scaleY = sc }
        .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
}

// ------------------------------------------------------------------ surfaces

@Composable
fun KCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(16.dp),
    inset: Boolean = false,
    accent: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = KecTheme.c
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .then(if (c.dark) Modifier else Modifier.shadow(3.dp, shape, ambientColor = c.ink.copy(alpha = 0.10f), spotColor = c.ink.copy(alpha = 0.10f)))
            .clip(shape)
            .background(if (inset) c.surface2 else c.surface)
            .border(BorderStroke(1.dp, if (accent != null) accent.copy(alpha = 0.5f) else c.line), shape)
            .padding(padding),
        content = content,
    )
}

@Composable
fun SectionTitle(text: String, trailing: (@Composable () -> Unit)? = null, modifier: Modifier = Modifier) {
    val c = KecTheme.c
    Row(modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.ink2)
        Box(Modifier.weight(1f).padding(horizontal = 12.dp).height(1.dp).background(c.line2))
        trailing?.invoke()
    }
}

@Composable
fun KChip(text: String, tone: Tone = Tone.NEUTRAL, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    val c = KecTheme.c
    val col = toneColor(tone)
    val bg = if (tone == Tone.NEUTRAL) c.surface2 else col.copy(alpha = 0.12f)
    val border = if (tone == Tone.NEUTRAL) c.line else col.copy(alpha = 0.35f)
    Row(
        modifier.clip(CircleShape).background(bg).border(1.dp, border, CircleShape).padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(13.dp), tint = col)
        Text(text, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), color = col, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

enum class BtnKind { PRIMARY, OUTLINE, GHOST, DANGER, DANGER_OUTLINE, TONAL }

@Composable
fun KButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: BtnKind = BtnKind.OUTLINE,
    icon: ImageVector? = null,
    small: Boolean = false,
    enabled: Boolean = true,
) {
    val c = KecTheme.c
    val bg: Color
    val fg: Color
    val bd: Color?
    when (kind) {
        BtnKind.PRIMARY -> { bg = c.acc; fg = c.onAcc; bd = null }
        BtnKind.OUTLINE -> { bg = c.surface; fg = c.ink; bd = c.line2 }
        BtnKind.GHOST -> { bg = Color.Transparent; fg = c.ink; bd = c.line2 }
        BtnKind.DANGER -> { bg = c.bad; fg = Color.White; bd = null }
        BtnKind.DANGER_OUTLINE -> { bg = Color.Transparent; fg = c.bad; bd = c.bad.copy(alpha = 0.5f) }
        BtnKind.TONAL -> { bg = c.accSoft; fg = c.acc; bd = null }
    }
    val shape = RoundedCornerShape(if (small) 11.dp else 14.dp)
    Row(
        modifier
            .height(if (small) 36.dp else 46.dp)
            .clip(shape)
            .background(if (enabled) bg else bg.copy(alpha = 0.4f))
            .then(if (bd != null) Modifier.border(1.5.dp, bd, shape) else Modifier)
            .bounceClick(enabled, onClick)
            .padding(horizontal = if (small) 12.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(if (small) 16.dp else 18.dp), tint = fg)
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = if (small) 13.sp else 15.sp), color = fg, maxLines = 1)
    }
}

@Composable
fun KIconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = KecTheme.c.ink2, size: Dp = 42.dp) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(13.dp)).bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(22.dp), tint = tint)
    }
}

// ------------------------------------------------------------------ inputs

@Composable
fun KTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    minLines: Int = 1,
) {
    val c = KecTheme.c
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = c.ink3) } },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(14.dp),
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = c.surface2, unfocusedContainerColor = c.surface2,
            focusedIndicatorColor = c.acc, unfocusedIndicatorColor = c.line,
            focusedLabelColor = c.acc, unfocusedLabelColor = c.ink3,
            cursorColor = c.acc, focusedTextColor = c.ink, unfocusedTextColor = c.ink,
        ),
    )
}

@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<ImageVector?>? = null,
) {
    val c = KecTheme.c
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface2).border(1.dp, c.line, RoundedCornerShape(16.dp)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            val bg by animateColorAsState(if (on) c.surface else Color.Transparent, animSpec(220), label = "seg-bg")
            val fg by animateColorAsState(if (on) c.acc else c.ink2, animSpec(220), label = "seg-fg")
            Row(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp)).background(bg)
                    .then(if (on) Modifier.border(1.dp, c.line2, RoundedCornerShape(12.dp)) else Modifier)
                    .bounceClick { onSelect(i) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                val ic = icons?.getOrNull(i)
                if (ic != null) { Icon(ic, null, Modifier.size(16.dp), tint = fg); Spacer(Modifier.width(6.dp)) }
                Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp), color = fg, maxLines = 1)
            }
        }
    }
}

@Composable
fun Stepper(value: Int, min: Int, max: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier, step: Int = 1, unit: String? = null) {
    val c = KecTheme.c
    var text by remember(value) { mutableStateOf(value.toString()) }
    fun commit(n: Int) { onChange(n.coerceIn(min, max)) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        StepBtn(KIcons.Minus, "Decrease") { commit(value - step) }
        BasicTextField(
            value = text,
            onValueChange = { raw ->
                val digits = raw.filter { it.isDigit() }.take(4)
                text = digits
                digits.toIntOrNull()?.let { if (it in min..max) onChange(it) }
            },
            modifier = Modifier
                .width(58.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(c.surface2)
                .border(1.dp, c.line, RoundedCornerShape(11.dp))
                .onFocusChanged { if (!it.isFocused) { commit(text.toIntOrNull() ?: value); text = value.toString() } },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(color = c.ink, textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            cursorBrush = Brush.linearGradient(listOf(c.acc, c.acc)),
            decorationBox = { inner -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { inner() } },
        )
        StepBtn(KIcons.Plus, "Increase") { commit(value + step) }
        if (unit != null) Text(unit, color = c.ink3, modifier = Modifier.padding(start = 2.dp))
    }
}

@Composable
private fun StepBtn(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = KecTheme.c
    Box(
        Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(c.surface2).border(1.dp, c.line, RoundedCornerShape(11.dp)).bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(18.dp), tint = c.ink2) }
}

@Composable
fun SwitchRow(title: String, hint: String?, checked: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    val c = KecTheme.c
    Row(
        modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.ink)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = c.ink3)
        }
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White, checkedTrackColor = c.acc, checkedBorderColor = c.acc,
                uncheckedThumbColor = Color.White, uncheckedTrackColor = c.line2, uncheckedBorderColor = c.line2,
            ),
        )
    }
}

@Composable
fun RowField(title: String, hint: String?, modifier: Modifier = Modifier, control: @Composable () -> Unit) {
    val c = KecTheme.c
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.ink)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = c.ink3)
        }
        control()
    }
}

/** Tappable field that opens the framework date picker. */
@Composable
fun DateField(label: String, date: LocalDate?, onChange: (LocalDate?) -> Unit, modifier: Modifier = Modifier, allowClear: Boolean = false, min: LocalDate? = null) {
    val ctx = LocalContext.current
    val c = KecTheme.c
    val dark = c.dark
    val shape = RoundedCornerShape(14.dp)
    Column(modifier) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.ink2, modifier = Modifier.padding(bottom = 6.dp))
        Row(
            Modifier.fillMaxWidth().height(50.dp).clip(shape).background(c.surface2).border(1.dp, c.line, shape)
                .clickable {
                    val d = date ?: LocalDate.now()
                    val theme = if (dark) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert
                    val dlg = DatePickerDialog(ctx, theme, { _, y, m, day -> onChange(LocalDate.of(y, m + 1, day)) }, d.year, d.monthValue - 1, d.dayOfMonth)
                    if (min != null) dlg.datePicker.minDate = min.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    dlg.show()
                }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(KIcons.Cal, null, Modifier.size(18.dp), tint = c.acc)
            Spacer(Modifier.width(10.dp))
            Text(
                date?.let { "${it.dayOfMonth} ${com.iamhk10.kec.ui.MONTHS[it.monthValue - 1]} ${it.year}" } ?: "Not set",
                style = MaterialTheme.typography.bodyLarge, color = if (date == null) c.ink3 else c.ink, modifier = Modifier.weight(1f),
            )
            if (allowClear && date != null) {
                Icon(KIcons.X, "Clear", Modifier.size(18.dp).clickable { onChange(null) }, tint = c.ink3)
            }
        }
    }
}

/** Tappable field that opens the framework time picker. Values are minutes since midnight. */
@Composable
fun TimeField(label: String, minutes: Int, h24: Boolean, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val c = KecTheme.c
    val shape = RoundedCornerShape(14.dp)
    Column(modifier) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.ink2, modifier = Modifier.padding(bottom = 6.dp))
        Row(
            Modifier.fillMaxWidth().height(50.dp).clip(shape).background(c.surface2).border(1.dp, c.line, shape)
                .clickable {
                    val theme = if (c.dark) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert
                    TimePickerDialog(ctx, theme, { _, h, m -> onChange(h * 60 + m) }, minutes / 60, minutes % 60, h24).show()
                }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(KIcons.Clock, null, Modifier.size(18.dp), tint = c.acc)
            Spacer(Modifier.width(10.dp))
            Text(Core.fmtTime(minutes, h24), style = MaterialTheme.typography.bodyLarge, color = c.ink)
        }
    }
}

// ------------------------------------------------------------------ data viz

@Composable
fun Ring(
    pct: Double?,
    target: Int,
    size: Dp,
    stroke: Dp,
    modifier: Modifier = Modifier,
    caption: String? = null,
    numberSize: Int = 22,
    track: Color? = null,
    fill: Color? = null,
    textColor: Color? = null,
) {
    val c = KecTheme.c
    val goal = (pct ?: 0.0).toFloat().coerceIn(0f, 100f)
    val anim by animateFloatAsState(goal, animSpec(900), label = "ring")
    val color = fill ?: when {
        pct == null -> c.line2
        pct >= target -> c.ok
        pct >= target - 5 -> c.warn
        else -> c.bad
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val tl = Offset(sw / 2, sw / 2)
            val sz = Size(this.size.width - sw, this.size.height - sw)
            drawArc(track ?: c.line, -90f, 360f, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
            if (anim > 0f) drawArc(color, -90f, 360f * anim / 100f, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
            // target tick
            val ang = Math.toRadians(target * 3.6 - 90.0)
            val r = sz.width / 2
            val cx = this.size.width / 2
            val cy = this.size.height / 2
            val r1 = r - sw / 2 - 2.dp.toPx()
            val r2 = r + sw / 2 + 2.dp.toPx()
            drawLine(
                (textColor ?: c.ink).copy(alpha = 0.55f),
                Offset(cx + (r1 * cos(ang)).toFloat(), cy + (r1 * sin(ang)).toFloat()),
                Offset(cx + (r2 * cos(ang)).toFloat(), cy + (r2 * sin(ang)).toFloat()),
                strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val txt = if (pct == null) "—" else if (abs(anim - goal) < 0.0005f) Core.fmtPct(pct) else Core.fmtPct(anim.toDouble())
            Text(txt, style = MaterialTheme.typography.titleLarge.copy(fontSize = numberSize.sp, lineHeight = (numberSize + 4).sp, fontWeight = FontWeight.Bold), color = textColor ?: c.ink, maxLines = 1)
            if (caption != null) Text(caption, style = MaterialTheme.typography.bodySmall, color = (textColor ?: c.ink3).copy(alpha = if (textColor != null) 0.7f else 1f), maxLines = 1)
        }
    }
}

@Composable
fun Sparkline(values: List<Double>, target: Int, modifier: Modifier = Modifier) {
    val c = KecTheme.c
    if (values.size < 2) return
    val lo = (minOf(values.min(), target.toDouble()) - 8).coerceAtLeast(0.0)
    val hi = (maxOf(values.max(), target.toDouble()) + 4).coerceAtMost(100.0)
    Canvas(modifier.fillMaxWidth().height(84.dp)) {
        val w = size.width
        val h = size.height
        fun x(i: Int) = 4f + (i.toFloat() / (values.size - 1)) * (w - 8f)
        fun y(v: Double) = (h - 6f - ((v - lo) / (hi - lo).coerceAtLeast(1.0)).toFloat() * (h - 12f))
        val line = Path()
        values.forEachIndexed { i, v -> if (i == 0) line.moveTo(x(i), y(v)) else line.lineTo(x(i), y(v)) }
        val area = Path().apply {
            addPath(line)
            lineTo(x(values.size - 1), h)
            lineTo(x(0), h)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(c.acc.copy(alpha = 0.25f), c.acc.copy(alpha = 0.0f))))
        val ty = y(target.toDouble())
        drawLine(c.ink3.copy(alpha = 0.7f), Offset(0f, ty), Offset(w, ty), strokeWidth = 1.2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
        drawPath(line, c.acc, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun EmptyState(title: String, text: String, modifier: Modifier = Modifier, actions: (@Composable () -> Unit)? = null) {
    val c = KecTheme.c
    Column(modifier.fillMaxWidth().padding(vertical = 30.dp, horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(68.dp).clip(CircleShape).background(c.accSoft), contentAlignment = Alignment.Center) {
            Icon(KIcons.Book, null, Modifier.size(32.dp), tint = c.acc)
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = c.ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = c.ink2, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 320.dp))
        if (actions != null) { Spacer(Modifier.height(16.dp)); actions() }
    }
}

@Composable
fun Banner(
    title: String,
    text: String?,
    icon: ImageVector,
    tone: Tone,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val c = KecTheme.c
    val col = toneColor(tone)
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.fillMaxWidth().clip(shape)
            .background(if (tone == Tone.NEUTRAL) c.surface else col.copy(alpha = 0.09f))
            .border(1.dp, if (tone == Tone.NEUTRAL) c.line else col.copy(alpha = 0.4f), shape)
            .then(if (onClick != null) Modifier.bounceClick(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = col)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.ink)
            if (text != null) Text(text, style = MaterialTheme.typography.bodySmall, color = c.ink2)
        }
        trailing?.invoke(this)
    }
}

// ------------------------------------------------------------------ bottom sheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KSheet(
    title: String?,
    onDismiss: () -> Unit,
    footer: (@Composable RowScope.(close: () -> Unit) -> Unit)? = null,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val c = KecTheme.c
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { state.hide() }.invokeOnCompletion { onDismiss() } }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = c.surface,
        contentColor = c.ink,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = c.line2) },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) {
            if (title != null) {
                Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleLarge, color = c.ink, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    KIconButton(KIcons.X, "Close", close)
                }
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) { content(close) }
            if (footer != null) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { footer(close) }
            }
        }
    }
}

@Composable
fun MenuItem(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit, tone: Tone = Tone.ACC, selected: Boolean = false, trailing: ImageVector? = null) {
    val c = KecTheme.c
    val col = toneColor(tone)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (selected) c.accSoft else Color.Transparent)
            .bounceClick(onClick = onClick).padding(horizontal = 6.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = col)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (tone == Tone.BAD) c.bad else c.ink)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.ink3)
        }
        if (trailing != null) Icon(trailing, null, Modifier.size(18.dp), tint = c.ink3)
    }
}

fun Modifier.dashedTop(color: Color): Modifier = drawBehind {
    drawLine(color, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
}

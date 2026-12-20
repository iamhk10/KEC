package com.iamhk10.kec.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import com.iamhk10.kec.core.Accent
import com.iamhk10.kec.core.ThemeMode

@Immutable
class KecColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val line: Color,
    val line2: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
    val ok: Color,
    val bad: Color,
    val warn: Color,
    val duty: Color,
    val acc: Color,
    val onAcc: Color,
    val dark: Boolean,
) {
    val accSoft: Color get() = acc.copy(alpha = if (dark) 0.18f else 0.12f)
}

val LocalKec = staticCompositionLocalOf<KecColors> { error("KecTheme missing") }

object KecTheme {
    val c: KecColors
        @Composable @ReadOnlyComposable get() = LocalKec.current
}

fun accentColor(accent: Accent, amoled: Boolean): Color = when (accent) {
    Accent.INK -> if (amoled) Color(0xFF8DB1EA) else Color(0xFF1F3A5F)
    Accent.MAROON -> if (amoled) Color(0xFFEE8294) else Color(0xFF8A1C2B)
    Accent.FOREST -> if (amoled) Color(0xFF66CC9F) else Color(0xFF1F5D46)
    Accent.SAFFRON -> if (amoled) Color(0xFFF2A553) else Color(0xFFB45309)
    Accent.PLUM -> if (amoled) Color(0xFFCF92DE) else Color(0xFF6B2D7A)
}

fun colorsFor(theme: ThemeMode, accent: Accent): KecColors {
    val amoled = theme == ThemeMode.AMOLED
    val acc = accentColor(accent, amoled)
    return if (!amoled) {
        KecColors(
            bg = Color(0xFFF5F0E4), surface = Color(0xFFFFFCF5), surface2 = Color(0xFFF0E9D9),
            line = Color(0xFFE0D6C0), line2 = Color(0xFFCDBF9F),
            ink = Color(0xFF1D1B16), ink2 = Color(0xFF5A5446), ink3 = Color(0xFF8A826F),
            ok = Color(0xFF2D7A4D), bad = Color(0xFFB23A30), warn = Color(0xFFA8700F), duty = Color(0xFF2F5FA8),
            acc = acc, onAcc = Color.White, dark = false,
        )
    } else {
        KecColors(
            bg = Color(0xFF000000), surface = Color(0xFF0B0B0A), surface2 = Color(0xFF151513),
            line = Color(0xFF242421), line2 = Color(0xFF35342F),
            ink = Color(0xFFEFE9DB), ink2 = Color(0xFFAAA395), ink3 = Color(0xFF6F6A5E),
            ok = Color(0xFF5CC687), bad = Color(0xFFF0705F), warn = Color(0xFFE6A94C), duty = Color(0xFF77A3EE),
            acc = acc, onAcc = Color.Black, dark = true,
        )
    }
}

/** The one and only typeface family: serif. */
val Serif = FontFamily.Serif

private fun st(size: Int, weight: FontWeight = FontWeight.Normal, line: Int = size + 6, spacing: Double = 0.0) =
    TextStyle(fontFamily = Serif, fontSize = size.sp, fontWeight = weight, lineHeight = line.sp, letterSpacing = spacing.sp)

val SerifTypography = Typography(
    displayLarge = st(48, FontWeight.SemiBold, 54, -1.0),
    displayMedium = st(38, FontWeight.SemiBold, 44, -0.6),
    displaySmall = st(30, FontWeight.SemiBold, 36, -0.4),
    headlineLarge = st(28, FontWeight.SemiBold, 34),
    headlineMedium = st(24, FontWeight.SemiBold, 30),
    headlineSmall = st(21, FontWeight.SemiBold, 27),
    titleLarge = st(20, FontWeight.SemiBold, 26),
    titleMedium = st(17, FontWeight.SemiBold, 23),
    titleSmall = st(15, FontWeight.SemiBold, 20),
    bodyLarge = st(16, FontWeight.Normal, 23),
    bodyMedium = st(14, FontWeight.Normal, 20),
    bodySmall = st(12, FontWeight.Normal, 17),
    labelLarge = st(15, FontWeight.SemiBold, 20),
    labelMedium = st(13, FontWeight.SemiBold, 18, 0.2),
    labelSmall = st(11, FontWeight.SemiBold, 15, 0.6),
)

@Composable
fun KecApp(theme: ThemeMode, accent: Accent, content: @Composable () -> Unit) {
    val c = colorsFor(theme, accent)
    val scheme = if (c.dark) {
        darkColorScheme(
            primary = c.acc, onPrimary = c.onAcc, secondary = c.acc, background = c.bg, onBackground = c.ink,
            surface = c.surface, onSurface = c.ink, surfaceVariant = c.surface2, onSurfaceVariant = c.ink2,
            outline = c.line2, outlineVariant = c.line, error = c.bad, surfaceContainer = c.surface,
            surfaceContainerHigh = c.surface, surfaceContainerHighest = c.surface2, surfaceContainerLow = c.surface,
            surfaceContainerLowest = c.bg, inverseSurface = c.ink, inverseOnSurface = c.bg, inversePrimary = c.acc,
        )
    } else {
        lightColorScheme(
            primary = c.acc, onPrimary = c.onAcc, secondary = c.acc, background = c.bg, onBackground = c.ink,
            surface = c.surface, onSurface = c.ink, surfaceVariant = c.surface2, onSurfaceVariant = c.ink2,
            outline = c.line2, outlineVariant = c.line, error = c.bad, surfaceContainer = c.surface,
            surfaceContainerHigh = c.surface, surfaceContainerHighest = c.surface2, surfaceContainerLow = c.surface,
            surfaceContainerLowest = c.bg, inverseSurface = c.ink, inverseOnSurface = c.bg, inversePrimary = c.acc,
        )
    }
    CompositionLocalProvider(LocalKec provides c) {
        MaterialTheme(colorScheme = scheme, typography = SerifTypography, content = content)
    }
}

package com.example.lifeos.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.lifeos.R

enum class ThemeMode(val key: String, val label: String) {
    CLASSIC("classic", "Classic"),
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System");

    companion object {
        fun fromKey(raw: String?): ThemeMode = entries.firstOrNull { it.key == raw } ?: CLASSIC
    }
}

@Immutable
data class LifeosPalette(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val line: Color,
    val text: Color,
    val sub: Color,
    val muted: Color,
    val accent: Color,
    val accentDim: Color,
    val onAccent: Color,
    val warn: Color,
    val bad: Color,
    val info: Color,
    val card: Color,
    val cardLine: Color,
    val badText: Color,
    val badBg: Color,
    val accentSoft: Color,
    val focusBg: Color,
    val warnLine: Color,
    val heat0: Color,
    val heat1: Color,
    val heat2: Color,
    val heat3: Color,
    val heat4: Color,
)

val ClassicPalette = LifeosPalette(
    isDark = true,
    bg = Color(0xFF06100C),
    surface = Color(0xFF0D1C15),
    surface2 = Color(0xFF12271D),
    line = Color(0xFF1F3A2C),
    text = Color(0xFFE9F6EF),
    sub = Color(0xFFBCD5C7),
    muted = Color(0xFF8CAE9D),
    accent = Color(0xFF3EE6A0),
    accentDim = Color(0xFF16875A),
    onAccent = Color(0xFF04130D),
    warn = Color(0xFFF2C14E),
    bad = Color(0xFFFF7A6B),
    info = Color(0xFF7CC7FF),
    card = Color(0xFF10251A),
    cardLine = Color(0xFF28513A),
    badText = Color(0xFFFF9B9B),
    badBg = Color(0xFF351D25),
    accentSoft = Color(0xFF0F2A1F),
    focusBg = Color(0xFF173426),
    warnLine = Color(0xFF5A4A1B),
    heat0 = Color(0xFF14281F),
    heat1 = Color(0xFF17583D),
    heat2 = Color(0xFF1F8A5E),
    heat3 = Color(0xFF2FC283),
    heat4 = Color(0xFF3EE6A0),
)

val DarkPalette = LifeosPalette(
    isDark = true,
    bg = Color(0xFF0B1017),
    surface = Color(0xFF141C26),
    surface2 = Color(0xFF202B38),
    line = Color(0xFF344252),
    text = Color(0xFFF2F6FB),
    sub = Color(0xFFC5D0DC),
    muted = Color(0xFFA4B2C1),
    accent = Color(0xFF69DCB0),
    accentDim = Color(0xFF318B6C),
    onAccent = Color(0xFF07150F),
    warn = Color(0xFFF4C76B),
    bad = Color(0xFFFF8178),
    info = Color(0xFF83C8FF),
    card = Color(0xFF17212D),
    cardLine = Color(0xFF3B4B5D),
    badText = Color(0xFFFFAAA5),
    badBg = Color(0xFF3B2025),
    accentSoft = Color(0xFF17372E),
    focusBg = Color(0xFF1C302B),
    warnLine = Color(0xFF66542B),
    heat0 = Color(0xFF1D2934),
    heat1 = Color(0xFF285B4B),
    heat2 = Color(0xFF368A6D),
    heat3 = Color(0xFF4DB58D),
    heat4 = Color(0xFF69DCB0),
)

val LightPalette = LifeosPalette(
    isDark = false,
    bg = Color(0xFFF3F8F5),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFE7F0EB),
    line = Color(0xFFCDD8D3),
    text = Color(0xFF10231A),
    sub = Color(0xFF37503F),
    muted = Color(0xFF587265),
    accent = Color(0xFF0B7A52),
    accentDim = Color(0xFF7CC9A6),
    onAccent = Color(0xFFFFFFFF),
    warn = Color(0xFF9A6700),
    bad = Color(0xFFC4372A),
    info = Color(0xFF1A64A8),
    card = Color(0xFFFFFFFF),
    cardLine = Color(0xFFCDDBD3),
    badText = Color(0xFFB3261E),
    badBg = Color(0xFFFDECEB),
    accentSoft = Color(0xFFDCF3E7),
    focusBg = Color(0xFFEEF8F2),
    warnLine = Color(0xFFE0C06A),
    heat0 = Color(0xFFE3EDE7),
    heat1 = Color(0xFFB4E0C9),
    heat2 = Color(0xFF6FC79C),
    heat3 = Color(0xFF2FA273),
    heat4 = Color(0xFF0B7A52),
)

val LocalLifeosColors = staticCompositionLocalOf { ClassicPalette }

val PlusJakartaFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val NewsreaderFontFamily = FontFamily(
    Font(R.font.newsreader, FontWeight.Normal),
    Font(R.font.newsreader, FontWeight.Medium),
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
)

private val LifeosTypography = Typography(
    headlineLarge = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    headlineMedium = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 25.sp),
    titleMedium = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.8.sp),
)

@Composable
fun LifeosTheme(
    mode: ThemeMode = ThemeMode.CLASSIC,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val palette = when (mode) {
        ThemeMode.CLASSIC -> ClassicPalette
        ThemeMode.DARK -> DarkPalette
        ThemeMode.LIGHT -> LightPalette
        ThemeMode.SYSTEM -> if (systemDark) DarkPalette else LightPalette
    }

    val context = LocalContext.current
    val baseScheme = if (mode == ThemeMode.SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.text,
            secondary = palette.info,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surface2,
            onSurfaceVariant = palette.sub,
            outline = palette.line,
            error = palette.bad,
            errorContainer = palette.badBg,
            onErrorContainer = palette.badText,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.text,
            secondary = palette.info,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surface2,
            onSurfaceVariant = palette.sub,
            outline = palette.line,
            error = palette.bad,
            errorContainer = palette.badBg,
            onErrorContainer = palette.badText,
        )
    }

    CompositionLocalProvider(LocalLifeosColors provides palette) {
        MaterialTheme(
            colorScheme = baseScheme,
            typography = LifeosTypography,
            content = content,
        )
    }
}

package com.example.lifeos.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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

enum class AccentTheme(
    val key: String,
    val label: String,
    val darkAccent: Color,
    val lightAccent: Color,
) {
    EMERALD("emerald", "Emerald", Color(0xFF3EE6A0), Color(0xFF0B7A52)),
    COBALT("cobalt", "Cobalt", Color(0xFF64A9FF), Color(0xFF1A5FD0)),
    AMBER("amber", "Amber", Color(0xFFF6B94D), Color(0xFFB26A00)),
    VIOLET("violet", "Violet", Color(0xFFB594FF), Color(0xFF6A3CD1)),
    CORAL("coral", "Coral", Color(0xFFFF8275), Color(0xFFC23A2E));

    companion object {
        fun fromKey(raw: String?): AccentTheme = entries.firstOrNull { it.key == raw } ?: EMERALD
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
    val surfaceElevated: Color = surface2,
    val lineSubtle: Color = line.copy(alpha = 0.55f),
    val secondary: Color = info,
    val secondarySoft: Color = if (isDark) Color(0xFF162739) else Color(0xFFE6F1FC),
    val warnBg: Color = if (isDark) Color(0xFF2D2411) else Color(0xFFFEF6DF),
    val infoBg: Color = if (isDark) Color(0xFF15273B) else Color(0xFFE9F3FD),
    val chartPalette: List<Color> = listOf(accent, info, warn, Color(0xFFB594FF), bad),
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
    surfaceElevated = Color(0xFF142D21),
    lineSubtle = Color(0xFF193024),
    secondary = Color(0xFF7CC7FF),
    secondarySoft = Color(0xFF132735),
    warnBg = Color(0xFF2A220F),
    infoBg = Color(0xFF132635),
    chartPalette = listOf(
        Color(0xFF3EE6A0),
        Color(0xFF7CC7FF),
        Color(0xFFF2C14E),
        Color(0xFFB594FF),
        Color(0xFFFF7A6B),
    ),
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
    surfaceElevated = Color(0xFF1C2734),
    lineSubtle = Color(0xFF263342),
    secondary = Color(0xFF83C8FF),
    secondarySoft = Color(0xFF192B3D),
    warnBg = Color(0xFF2F2614),
    infoBg = Color(0xFF182A3B),
    chartPalette = listOf(
        Color(0xFF69DCB0),
        Color(0xFF83C8FF),
        Color(0xFFF4C76B),
        Color(0xFFB99BFF),
        Color(0xFFFF8178),
    ),
)

val LightPalette = LifeosPalette(
    isDark = false,
    bg = Color(0xFFF4F7F5),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFEAF1EC),
    line = Color(0xFFD0DDD6),
    text = Color(0xFF10231A),
    sub = Color(0xFF354E40),
    muted = Color(0xFF567063),
    accent = Color(0xFF0B7A52),
    accentDim = Color(0xFF7CC9A6),
    onAccent = Color(0xFFFFFFFF),
    warn = Color(0xFF9A6700),
    bad = Color(0xFFC4372A),
    info = Color(0xFF1A64A8),
    card = Color(0xFFFFFFFF),
    cardLine = Color(0xFFCEDCD4),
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
    surfaceElevated = Color(0xFFFAFDFB),
    lineSubtle = Color(0xFFE2EBE6),
    secondary = Color(0xFF1A64A8),
    secondarySoft = Color(0xFFE7F1FC),
    warnBg = Color(0xFFFEF6DC),
    infoBg = Color(0xFFE8F2FC),
    chartPalette = listOf(
        Color(0xFF0B7A52),
        Color(0xFF1A64A8),
        Color(0xFFB26A00),
        Color(0xFF6A3CD1),
        Color(0xFFC4372A),
    ),
)

fun LifeosPalette.withAccent(accentTheme: AccentTheme): LifeosPalette {
    if (accentTheme == AccentTheme.EMERALD) return this
    val primary = if (isDark) accentTheme.darkAccent else accentTheme.lightAccent
    val dim = if (isDark) lerp(surface, primary, 0.50f) else lerp(surface, primary, 0.45f)
    val soft = if (isDark) lerp(surface, primary, 0.16f) else lerp(Color.White, primary, 0.13f)
    val focus = if (isDark) lerp(surface, primary, 0.22f) else lerp(Color.White, primary, 0.08f)
    val onPrimary = if (isDark) Color(0xFF090D12) else Color.White
    val distinctSecondary = if (accentTheme == AccentTheme.COBALT) {
        if (isDark) Color(0xFF3EE6A0) else Color(0xFF0B7A52)
    } else {
        info
    }
    return copy(
        accent = primary,
        accentDim = dim,
        onAccent = onPrimary,
        accentSoft = soft,
        focusBg = focus,
        secondary = distinctSecondary,
        heat1 = lerp(heat0, primary, 0.30f),
        heat2 = lerp(heat0, primary, 0.55f),
        heat3 = lerp(heat0, primary, 0.78f),
        heat4 = primary,
        chartPalette = (listOf(primary, distinctSecondary, warn, AccentTheme.VIOLET.let { if (isDark) it.darkAccent else it.lightAccent }, bad)).distinct(),
    )
}

val LocalLifeosColors = staticCompositionLocalOf { ClassicPalette }
val LocalReducedMotion = staticCompositionLocalOf { false }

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

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

val LifeosShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

private val LifeosTypography = Typography(
    displayMedium = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.5).sp),
    displaySmall = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.3).sp),
    headlineLarge = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Bold, fontSize = 25.sp, lineHeight = 31.sp, letterSpacing = (-0.2).sp),
    headlineMedium = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 27.sp),
    headlineSmall = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    titleLarge = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 25.sp),
    titleMedium = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.7.sp),
)

@Composable
fun LifeosTheme(
    mode: ThemeMode = ThemeMode.CLASSIC,
    accent: AccentTheme = AccentTheme.EMERALD,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val basePalette = when (mode) {
        ThemeMode.CLASSIC -> ClassicPalette
        ThemeMode.DARK -> DarkPalette
        ThemeMode.LIGHT -> LightPalette
        ThemeMode.SYSTEM -> if (systemDark) DarkPalette else LightPalette
    }
    val palette = basePalette.withAccent(accent)

    val context = LocalContext.current
    val baseScheme = if (mode == ThemeMode.SYSTEM && accent == AccentTheme.EMERALD && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.text,
            secondary = palette.secondary,
            secondaryContainer = palette.secondarySoft,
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
            secondary = palette.secondary,
            secondaryContainer = palette.secondarySoft,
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

    CompositionLocalProvider(
        LocalLifeosColors provides palette,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = baseScheme,
            typography = LifeosTypography,
            shapes = LifeosShapes,
            content = content,
        )
    }
}

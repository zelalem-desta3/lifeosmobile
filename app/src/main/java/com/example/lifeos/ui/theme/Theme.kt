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
    DARK("dark", "Obsidian"),
    CLASSIC("classic", "Stealth"),
    LIGHT("light", "Ice Light"),
    SYSTEM("system", "System");

    companion object {
        fun fromKey(raw: String?): ThemeMode = entries.firstOrNull { it.key == raw } ?: DARK
    }
}

enum class AccentTheme(
    val key: String,
    val label: String,
    val darkAccent: Color,
    val lightAccent: Color,
) {
    CYAN("cyan", "Electric Cyan", Color(0xFF22D3EE), Color(0xFF0284C7)),
    EMERALD("emerald", "Emerald", Color(0xFF34D399), Color(0xFF059669)),
    COBALT("cobalt", "Cobalt", Color(0xFF60A5FA), Color(0xFF2563EB)),
    AMBER("amber", "Amber", Color(0xFFFBBF24), Color(0xFFD97706)),
    VIOLET("violet", "Violet", Color(0xFFA78BFA), Color(0xFF7C3AED)),
    CORAL("coral", "Coral", Color(0xFFFB7185), Color(0xFFE11D48));

    companion object {
        fun fromKey(raw: String?): AccentTheme = entries.firstOrNull { it.key == raw } ?: CYAN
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
    val secondarySoft: Color = if (isDark) Color(0xFF0F2537) else Color(0xFFE6F4FA),
    val warnBg: Color = if (isDark) Color(0xFF2B210E) else Color(0xFFFEF6DF),
    val infoBg: Color = if (isDark) Color(0xFF10223A) else Color(0xFFE8F2FE),
    val heroStart: Color = bg,
    val heroEnd: Color = surface,
    val glassSurface: Color = surface.copy(alpha = 0.88f),
    val glow: Color = accent.copy(alpha = if (isDark) 0.28f else 0.14f),
    val chartPalette: List<Color> = listOf(accent, secondary, info, Color(0xFFA78BFA), warn, bad),
)

/**
 * Signature LIFEOS X Dark Palette:
 * Deep midnight navy & charcoal obsidian layered surfaces with selective Electric Cyan accents.
 */
val DarkPalette = LifeosPalette(
    isDark = true,
    bg = Color(0xFF060912),
    surface = Color(0xFF0B1120),
    surface2 = Color(0xFF121C32),
    line = Color(0xFF1F2F4D),
    text = Color(0xFFF1F5F9),
    sub = Color(0xFFCBD5E1),
    muted = Color(0xFF8395B0),
    accent = Color(0xFF22D3EE),
    accentDim = Color(0xFF0E7490),
    onAccent = Color(0xFF04141D),
    warn = Color(0xFFFBBF24),
    bad = Color(0xFFFB7185),
    info = Color(0xFF60A5FA),
    card = Color(0xFF0D1526),
    cardLine = Color(0xFF283C60),
    badText = Color(0xFFFDA4AF),
    badBg = Color(0xFF331520),
    accentSoft = Color(0xFF0D283A),
    focusBg = Color(0xFF0A1D2F),
    warnLine = Color(0xFF6B4F16),
    heat0 = Color(0xFF131E33),
    heat1 = Color(0xFF124159),
    heat2 = Color(0xFF0F6B88),
    heat3 = Color(0xFF149DC0),
    heat4 = Color(0xFF22D3EE),
    surfaceElevated = Color(0xFF15223B),
    lineSubtle = Color(0xFF17243C),
    secondary = Color(0xFF34D399),
    secondarySoft = Color(0xFF0E2926),
    warnBg = Color(0xFF281F0C),
    infoBg = Color(0xFF11223B),
    heroStart = Color(0xFF081020),
    heroEnd = Color(0xFF0D1B30),
    glassSurface = Color(0xEB0B1222),
    glow = Color(0x4722D3EE),
    chartPalette = listOf(
        Color(0xFF22D3EE),
        Color(0xFF34D399),
        Color(0xFF60A5FA),
        Color(0xFFA78BFA),
        Color(0xFFFBBF24),
        Color(0xFFFB7185),
    ),
)

/**
 * Stealth Charcoal Palette (classic stealth teal-emerald on carbon slate).
 */
val ClassicPalette = LifeosPalette(
    isDark = true,
    bg = Color(0xFF070B0E),
    surface = Color(0xFF0E141A),
    surface2 = Color(0xFF151F27),
    line = Color(0xFF243440),
    text = Color(0xFFEDF4F8),
    sub = Color(0xFFC2D0DA),
    muted = Color(0xFF8B9BA8),
    accent = Color(0xFF2DD4BF),
    accentDim = Color(0xFF0F766E),
    onAccent = Color(0xFF041413),
    warn = Color(0xFFF2C14E),
    bad = Color(0xFFFF7A6B),
    info = Color(0xFF38BDF8),
    card = Color(0xFF10181F),
    cardLine = Color(0xFF2C424F),
    badText = Color(0xFFFFA59E),
    badBg = Color(0xFF361B20),
    accentSoft = Color(0xFF0E2B2A),
    focusBg = Color(0xFF112428),
    warnLine = Color(0xFF5A4A1B),
    heat0 = Color(0xFF142127),
    heat1 = Color(0xFF134B49),
    heat2 = Color(0xFF167B74),
    heat3 = Color(0xFF20AC9E),
    heat4 = Color(0xFF2DD4BF),
    surfaceElevated = Color(0xFF17222B),
    lineSubtle = Color(0xFF1A2630),
    secondary = Color(0xFF38BDF8),
    secondarySoft = Color(0xFF112536),
    warnBg = Color(0xFF2A210E),
    infoBg = Color(0xFF122638),
    heroStart = Color(0xFF0B1318),
    heroEnd = Color(0xFF111E26),
    glassSurface = Color(0xEB0E151B),
    glow = Color(0x402DD4BF),
    chartPalette = listOf(
        Color(0xFF2DD4BF),
        Color(0xFF38BDF8),
        Color(0xFFF2C14E),
        Color(0xFFA78BFA),
        Color(0xFFFF7A6B),
    ),
)

/**
 * Crisp Ice-Slate Light Palette with precision cyan-cobalt contrast.
 */
val LightPalette = LifeosPalette(
    isDark = false,
    bg = Color(0xFFF2F6FB),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFE7EFF8),
    line = Color(0xFFD0DCEB),
    text = Color(0xFF0B1526),
    sub = Color(0xFF33445E),
    muted = Color(0xFF5D6F8A),
    accent = Color(0xFF0284C7),
    accentDim = Color(0xFF7DD3FC),
    onAccent = Color(0xFFFFFFFF),
    warn = Color(0xFFB45309),
    bad = Color(0xFFDC2626),
    info = Color(0xFF0891B2),
    card = Color(0xFFFFFFFF),
    cardLine = Color(0xFFC7D7E8),
    badText = Color(0xFFB91C1C),
    badBg = Color(0xFFFEECEE),
    accentSoft = Color(0xFFE0F2FE),
    focusBg = Color(0xFFF0F9FF),
    warnLine = Color(0xFFFCD34D),
    heat0 = Color(0xFFE2EBF5),
    heat1 = Color(0xFFBAE6FD),
    heat2 = Color(0xFF7DD3FC),
    heat3 = Color(0xFF38BDF8),
    heat4 = Color(0xFF0284C7),
    surfaceElevated = Color(0xFFFAFCFF),
    lineSubtle = Color(0xFFE1EAF4),
    secondary = Color(0xFF059669),
    secondarySoft = Color(0xFFD1FAE5),
    warnBg = Color(0xFFFEF3C7),
    infoBg = Color(0xFFE0F7FA),
    heroStart = Color(0xFF0B1526),
    heroEnd = Color(0xFF132642),
    glassSurface = Color(0xF5FFFFFF),
    glow = Color(0x240284C7),
    chartPalette = listOf(
        Color(0xFF0284C7),
        Color(0xFF059669),
        Color(0xFFD97706),
        Color(0xFF7C3AED),
        Color(0xFFE11D48),
    ),
)

fun LifeosPalette.withAccent(accentTheme: AccentTheme): LifeosPalette {
    if (accentTheme == AccentTheme.CYAN) return this
    val primary = if (isDark) accentTheme.darkAccent else accentTheme.lightAccent
    val dim = if (isDark) lerp(surface, primary, 0.52f) else lerp(surface, primary, 0.45f)
    val soft = if (isDark) lerp(surface, primary, 0.16f) else lerp(Color.White, primary, 0.13f)
    val focus = if (isDark) lerp(surface, primary, 0.22f) else lerp(Color.White, primary, 0.08f)
    val onPrimary = if (isDark) Color(0xFF060B12) else Color.White
    val distinctSecondary = if (accentTheme == AccentTheme.COBALT || accentTheme == AccentTheme.EMERALD) {
        if (isDark) Color(0xFF22D3EE) else Color(0xFF0284C7)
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
        glow = primary.copy(alpha = if (isDark) 0.28f else 0.14f),
        heat1 = lerp(heat0, primary, 0.30f),
        heat2 = lerp(heat0, primary, 0.55f),
        heat3 = lerp(heat0, primary, 0.78f),
        heat4 = primary,
        chartPalette = listOf(
            primary,
            distinctSecondary,
            warn,
            if (isDark) AccentTheme.VIOLET.darkAccent else AccentTheme.VIOLET.lightAccent,
            bad,
        ).distinct(),
    )
}

val LocalLifeosColors = staticCompositionLocalOf { DarkPalette }
val LocalReducedMotion = staticCompositionLocalOf { false }

val SpaceGroteskFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold),
)

val InterFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold),
)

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
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

private val LifeosTypography = Typography(
    displayMedium = TextStyle(fontFamily = SpaceGroteskFamily, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.6).sp),
    displaySmall = TextStyle(fontFamily = SpaceGroteskFamily, fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 33.sp, letterSpacing = (-0.4).sp),
    headlineLarge = TextStyle(fontFamily = SpaceGroteskFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontFamily = SpaceGroteskFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontFamily = SpaceGroteskFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    titleLarge = TextStyle(fontFamily = SpaceGroteskFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = (-0.1).sp),
    titleMedium = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 21.sp),
    titleSmall = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp),
    bodyLarge = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Medium, fontSize = 10.5.sp, lineHeight = 14.sp, letterSpacing = 0.85.sp),
)

@Composable
fun LifeosTheme(
    mode: ThemeMode = ThemeMode.DARK,
    accent: AccentTheme = AccentTheme.CYAN,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val basePalette = when (mode) {
        ThemeMode.DARK -> DarkPalette
        ThemeMode.CLASSIC -> ClassicPalette
        ThemeMode.LIGHT -> LightPalette
        ThemeMode.SYSTEM -> if (systemDark) DarkPalette else LightPalette
    }
    val palette = basePalette.withAccent(accent)

    val context = LocalContext.current
    val baseScheme = if (mode == ThemeMode.SYSTEM && accent == AccentTheme.CYAN && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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

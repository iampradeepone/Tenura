package com.tenura.app.ui.theme

import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tenura.app.R
import com.tenura.app.domain.RentStatus

/** All colours the app uses, for one theme. Names describe their job, not their hue. */
@Immutable
data class Palette(
    val isDark: Boolean,
    /** Headers, primary buttons, selected chips (always with white text on top). */
    val teal: Color,
    /** Text on brass. */
    val tealDeep: Color,
    /** Teal used as text/icon colour on cards and backgrounds. */
    val tealLink: Color,
    val tealTint: Color,
    val brass: Color,
    val brassText: Color,
    val brassTint: Color,
    val background: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val segment: Color,
    val outline: Color,
    val successText: Color,
    val successTint: Color,
    val dangerText: Color,
    val dangerTint: Color,
    val chatBackground: Color,
    val chatBubble: Color,
)

val LightPalette = Palette(
    isDark = false,
    teal = Color(0xFF0E4A57),
    tealDeep = Color(0xFF0B2E36),
    tealLink = Color(0xFF0E5363),
    tealTint = Color(0xFFE2F0F1),
    brass = Color(0xFFE9AE62),
    brassText = Color(0xFF9A5B12),
    brassTint = Color(0xFFFBF0DF),
    background = Color(0xFFF4F8F8),
    card = Color(0xFFFFFFFF),
    ink = Color(0xFF13201F),
    muted = Color(0xFF5D6B6C),
    line = Color(0xFFEDF2F2),
    segment = Color(0xFFE2ECEC),
    outline = Color(0xFFCFDCDD),
    successText = Color(0xFF1F7A50),
    successTint = Color(0xFFE3F4EA),
    dangerText = Color(0xFFB63E14),
    dangerTint = Color(0xFFFDEBE4),
    chatBackground = Color(0xFFEFE7DA),
    chatBubble = Color(0xFFDCF8C6),
)

/** Deep teal-black night palette: same brand, easy on the eyes, contrast ≥ 4.5:1 for text. */
val DarkPalette = Palette(
    isDark = true,
    teal = Color(0xFF134E5A),
    tealDeep = Color(0xFF0B2E36),
    tealLink = Color(0xFF7CCFDB),
    tealTint = Color(0xFF183A41),
    brass = Color(0xFFE9AE62),
    brassText = Color(0xFFF0C27E),
    brassTint = Color(0xFF3B2F1D),
    background = Color(0xFF0B1416),
    card = Color(0xFF152427),
    ink = Color(0xFFE6EFEF),
    muted = Color(0xFF9DB0B1),
    line = Color(0xFF21363A),
    segment = Color(0xFF1C2E32),
    outline = Color(0xFF36535A),
    successText = Color(0xFF6FD3A0),
    successTint = Color(0xFF173A2B),
    dangerText = Color(0xFFFF9C78),
    dangerTint = Color(0xFF47231A),
    chatBackground = Color(0xFF1F2C2E),
    chatBubble = Color(0xFF144D3E),
)

/**
 * Brand colours used throughout the UI. They read from the current palette, which is snapshot
 * state: switching theme recomposes and redraws every screen automatically.
 */
object Brand {
    var palette: Palette by mutableStateOf(LightPalette)

    val isDark: Boolean get() = palette.isDark
    val Teal: Color get() = palette.teal
    val TealDeep: Color get() = palette.tealDeep
    val TealLink: Color get() = palette.tealLink
    val TealTint: Color get() = palette.tealTint
    val Brass: Color get() = palette.brass
    val BrassText: Color get() = palette.brassText
    val BrassTint: Color get() = palette.brassTint
    val Background: Color get() = palette.background
    val Card: Color get() = palette.card
    val Ink: Color get() = palette.ink
    val Muted: Color get() = palette.muted
    val Line: Color get() = palette.line
    val Segment: Color get() = palette.segment
    val Outline: Color get() = palette.outline
    val SuccessText: Color get() = palette.successText
    val SuccessTint: Color get() = palette.successTint
    val DangerText: Color get() = palette.dangerText
    val DangerTint: Color get() = palette.dangerTint
    val ChatBackground: Color get() = palette.chatBackground
    val ChatBubble: Color get() = palette.chatBubble

    /**
     * Selected controls on cards (switch tracks, checkboxes, progress, chart bars). Deep teal in the light theme;
     * in the dark theme deep teal disappears against the cards, so the brighter teal is used instead.
     */
    val Control: Color get() = if (palette.isDark) palette.tealLink else palette.teal
    /** Content drawn on top of [Control] (check marks, selected day numbers). */
    val OnControl: Color get() = if (palette.isDark) palette.tealDeep else Color.White
}

/** Each status has a bright colour (dots, bars), a text colour and a tint, tuned for each theme. */
data class StatusColors(val dot: Color, val text: Color, val tint: Color)

fun statusColors(status: RentStatus): StatusColors = if (Brand.isDark) when (status) {
    RentStatus.PAID -> StatusColors(Color(0xFF2E9E6A), Color(0xFF6FD3A0), Color(0xFF173A2B))
    RentStatus.DUE_SOON -> StatusColors(Color(0xFF8C8A99), Color(0xFFC3C1CF), Color(0xFF2A2A33))
    RentStatus.PART_PAID -> StatusColors(Color(0xFFE0A21B), Color(0xFFF2C45E), Color(0xFF3D3015))
    RentStatus.OVERDUE -> StatusColors(Color(0xFFE2572B), Color(0xFFFF9C78), Color(0xFF47231A))
    RentStatus.VACANT -> StatusColors(Color(0xFF5F7477), Color(0xFF9DB0B1), Color(0xFF1C2E32))
} else when (status) {
    RentStatus.PAID -> StatusColors(Color(0xFF2E9E6A), Color(0xFF1F7A50), Color(0xFFE3F4EA))
    RentStatus.DUE_SOON -> StatusColors(Color(0xFF8C8A99), Color(0xFF5E5C6B), Color(0xFFEFEEF3))
    RentStatus.PART_PAID -> StatusColors(Color(0xFFE0A21B), Color(0xFF8A5C06), Color(0xFFFCF2DC))
    RentStatus.OVERDUE -> StatusColors(Color(0xFFE2572B), Color(0xFFB63E14), Color(0xFFFDEBE4))
    RentStatus.VACANT -> StatusColors(Color(0xFF9FB1B3), Color(0xFF5D6B6C), Color(0xFFEEF2F2))
}

private fun scheme(p: Palette) = if (p.isDark) darkColorScheme(
    primary = p.tealLink, onPrimary = p.tealDeep,
    primaryContainer = p.teal, onPrimaryContainer = Color.White,
    secondary = p.brass, onSecondary = p.tealDeep,
    secondaryContainer = p.brassTint, onSecondaryContainer = p.brassText,
    background = p.background, onBackground = p.ink,
    surface = p.card, onSurface = p.ink,
    surfaceVariant = p.segment, onSurfaceVariant = p.muted,
    surfaceContainerLow = p.card, surfaceContainer = p.card, surfaceContainerHigh = p.card,
    outline = p.outline, error = p.dangerText,
) else lightColorScheme(
    primary = p.teal, onPrimary = Color.White,
    primaryContainer = p.tealTint, onPrimaryContainer = p.tealDeep,
    secondary = p.brass, onSecondary = p.tealDeep,
    secondaryContainer = p.brassTint, onSecondaryContainer = p.brassText,
    background = p.background, onBackground = p.ink,
    surface = p.card, onSurface = p.ink,
    surfaceVariant = p.segment, onSurfaceVariant = p.muted,
    surfaceContainerLow = p.card, surfaceContainer = p.card, surfaceContainerHigh = p.card,
    outline = p.outline, error = p.dangerText,
)

/** Plus Jakarta Sans (SIL Open Font License), bundled in res/font. Includes the ₹ glyph. */
val AppFont = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_extrabold, FontWeight.ExtraBold),
)

private val typography = Typography(
    displaySmall = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, fontSize = 36.sp, letterSpacing = (-1).sp),
    headlineMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp),
    titleLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 16.sp),
    titleSmall = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 14.sp),
    bodyLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    bodySmall = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Medium, fontSize = 12.sp),
    labelLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 14.sp),
    labelMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 12.sp),
    labelSmall = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 11.sp),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * @param dark use the night palette.
 * @param scale display size (1.0 / 0.9 / 0.85): shrinks layout and text together.
 */
/**
 * Whether the hero-card scenes may animate. UI tests turn it off (looping animations never let a test settle);
 * the scenes also stay still when the phone's "Remove animations" setting is on.
 */
val LocalSceneMotion = androidx.compose.runtime.staticCompositionLocalOf { true }

@Composable
fun TenuraTheme(dark: Boolean = false, scale: Float = 1f, sceneMotion: Boolean = true, content: @Composable () -> Unit) {
    val palette = if (dark) DarkPalette else LightPalette
    if (Brand.palette != palette) Brand.palette = palette
    val base = LocalDensity.current
    // A smaller display size shrinks what you see, never what you can hit: touch areas stay at 48 real dp.
    val viewConfiguration = LocalViewConfiguration.current
    val touch = remember(viewConfiguration, scale) {
        object : ViewConfiguration by viewConfiguration {
            override val minimumTouchTargetSize = DpSize(48.dp / scale, 48.dp / scale)
        }
    }
    CompositionLocalProvider(
        LocalDensity provides Density(base.density * scale, base.fontScale), LocalSceneMotion provides sceneMotion,
        LocalViewConfiguration provides touch,
    ) {
        MaterialTheme(colorScheme = scheme(palette), typography = typography, shapes = shapes) {
            // Default colour for any text/icon that doesn't set one (e.g. screens outside the Scaffold).
            CompositionLocalProvider(LocalContentColor provides palette.ink, content = content)
        }
    }
}

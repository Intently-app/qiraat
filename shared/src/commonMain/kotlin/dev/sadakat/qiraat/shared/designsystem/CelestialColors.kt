package dev.sadakat.qiraat.shared.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import dev.sadakat.qiraat.shared.designsystem.arches.ArchesColors

/**
 * The sky behind everything: a gradient from [top] to [bottom], [nebula] clouds, the arches' [glow]
 * low in the frame, and [star] dust. Alphas are part of the tokens: they set how strongly each
 * layer shows. [additive] lights the layers onto the sky (night: they glow); otherwise they are mixed
 * into it (dawn), because adding light to a pale sky only pushes it toward white.
 */
@Immutable
data class SkyColors(
    val top: Color,
    val bottom: Color,
    val nebula: Color,
    val glow: Color,
    val star: Color,
    val additive: Boolean,
)

/**
 * Celestial's colours. Night (dark) is indigo to deep green lit by mushaf gold; dawn (light) is the
 * same sky at first light: warm parchment, with bright paper cards that lift off it on a soft shadow.
 *
 * Content sits on [glass] cards edged with [glassEdge] and lifted by [cardShadow]; [ink] and
 * [inkMuted] are text on them and on the sky; [accent] is gold, for what is active, and [onAccent]
 * is text on it. [track] is the unfilled part of sliders and rings, and dividers. [arabicUpcoming] is
 * the Arabic not yet recited. [focus] is behind the ayah being recited, and [fadedAlpha] is how far
 * the other ayahs fade while it plays.
 */
@Immutable
data class CelestialColors(
    val isNight: Boolean,
    val sky: SkyColors,
    val arches: ArchesColors,
    val ink: Color,
    val inkMuted: Color,
    val inkFaint: Color,
    val accent: Color,
    /** The lit end of gold gradients (the play button, progress). */
    val accentBright: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val glass: Color,
    val glassStrong: Color,
    val glassEdge: Color,
    val glassHighlight: Color,
    /** What floats over content (the tab bar, the mini player): glass dense enough to read over text. */
    val chrome: Color,
    val scrim: Color,
    val arabic: Color,
    val arabicUpcoming: Color,
    val track: Color,
    val cardShadow: Color,
    val focus: Color,
    val fadedAlpha: Float,
)

/** The colour sets. */
object CelestialPalette {

    private val Gold = Color(0xFFE3BC6A)
    private val GoldBright = Color(0xFFF2D08A)
    private val Paper = Color(0xFFF4ECDD)
    private val Ink = Color(0xFF1D1A16)
    private val NightArabic = Color(0xFFF7EEDB)
    private val NightInkFaint = Color(0xFF8A8577)
    private val DawnArabic = Color(0xFF1B1712)

    val night = CelestialColors(
        isNight = true,
        sky = SkyColors(
            top = Color(0xFF0A1036),
            bottom = Color(0xFF07251F),
            nebula = Color(0x405B6BE0),
            glow = Color(0x40E8B860),
            star = Color(0xFFFFF4DC),
            additive = true,
        ),
        arches = ArchesColors(
            line = GoldBright,
            ripple = Color(0xFFB98E4A),
            core = Color(0xFFFFF8E7),
            glow = Color(0xFFF0B85A),
            spark = Color(0xFFFFE2A8),
            additive = true,
        ),
        ink = Paper,
        inkMuted = Color(0xFFBDB6A8),
        inkFaint = NightInkFaint,
        accent = Gold,
        accentBright = GoldBright,
        accentSoft = Color(0x33E3BC6A),
        onAccent = Color(0xFF1A1405),
        glass = Color(0x14FFFFFF),
        glassStrong = Color(0x29FFFFFF),
        glassEdge = Color(0x24FFFFFF),
        glassHighlight = Color(0x4DF2D08A),
        chrome = Color(0xF0121A33),
        scrim = Color(0xB3050816),
        arabic = NightArabic,
        arabicUpcoming = NightArabic.copy(alpha = 0.42f),
        track = NightInkFaint.copy(alpha = 0.3f),
        cardShadow = Color.Transparent,
        focus = Color(0x33E3BC6A),
        fadedAlpha = 0.36f,
    )

    val dawn = CelestialColors(
        isNight = false,
        sky = SkyColors(
            top = Color(0xFFEADCC2),
            bottom = Color(0xFFF1E8D8),
            nebula = Color(0x33C9A46E),
            glow = Color(0x40E6B867),
            star = Color(0x80A8762A),
            additive = false,
        ),
        arches = ArchesColors(
            line = Color(0xFFA87422),
            ripple = Color(0xFFCFAE78),
            core = Color(0xFFFFD27A),
            glow = Color(0xFFF2B65C),
            spark = Color(0xFFD08A22),
            additive = false,
        ),
        ink = Ink,
        inkMuted = Color(0xFF4A4236),
        inkFaint = Color(0xFF655C4D),
        accent = Color(0xFF7A500C),
        accentBright = Color(0xFFA87422),
        accentSoft = Color(0x297A500C),
        onAccent = Color(0xFFFFF8EC),
        glass = Color(0xFFFFFBF3),
        glassStrong = Color(0xFFFFFBF3),
        glassEdge = Color(0xFFD9C49C),
        glassHighlight = Color(0xFFFFFFFF),
        chrome = Color(0xFAFFFBF3),
        scrim = Color(0x80F1E8D8),
        arabic = DawnArabic,
        arabicUpcoming = DawnArabic.copy(alpha = 0.6f),
        track = Color(0xFFD8CBB2),
        cardShadow = Color(0x33704A10),
        focus = Color(0xCCFFFBF3),
        fadedAlpha = 0.55f,
    )
}

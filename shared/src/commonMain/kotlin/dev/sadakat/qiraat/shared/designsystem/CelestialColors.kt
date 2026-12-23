package dev.sadakat.qiraat.shared.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import dev.sadakat.qiraat.core.domain.model.TajweedRule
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

/** What a letter is coloured by the rule of tajweed it is read with; every one reads on the sky and on focus. */
@Immutable
data class TajweedColors(
    val silent: Color,
    val madd2: Color,
    val madd246: Color,
    val madd45: Color,
    val madd6: Color,
    val ghunnah: Color,
    val idgham: Color,
    val ikhfa: Color,
    val iqlab: Color,
    val qalqalah: Color,
) {
    fun of(rule: TajweedRule): Color = when (rule) {
        TajweedRule.SILENT -> silent
        TajweedRule.MADD_2 -> madd2
        TajweedRule.MADD_2_4_6 -> madd246
        TajweedRule.MADD_4_5 -> madd45
        TajweedRule.MADD_6 -> madd6
        TajweedRule.GHUNNAH -> ghunnah
        TajweedRule.IDGHAM -> idgham
        TajweedRule.IKHFA -> ikhfa
        TajweedRule.IQLAB -> iqlab
        TajweedRule.QALQALAH -> qalqalah
    }
}

/**
 * Celestial's colours. Night (dark) is indigo to deep green lit by mushaf gold; dawn (light) is the
 * same sky at first light: warm parchment, with bright paper cards that lift off it on a soft shadow.
 * The values are in [CelestialPalette], generated from design/tokens.json.
 *
 * Content sits on [glass] cards edged with [glassEdge] and lifted by [cardShadow]; [ink] and
 * [inkMuted] are text on them and on the sky; [accent] is gold, for what is active, and [onAccent]
 * is text on it. [track] is the unfilled part of sliders and rings, and dividers;
 * [mark] is for small dots and handles, [starOutline] for the star around a number. [arabicUpcoming] is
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
    /** A word's meaning under its Arabic: gold that reads on [focus] under the arches' light. */
    val wordMeaning: Color,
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
    val mark: Color,
    val starOutline: Color,
    val cardShadow: Color,
    val focus: Color,
    val tajweed: TajweedColors,
    val fadedAlpha: Float,
)

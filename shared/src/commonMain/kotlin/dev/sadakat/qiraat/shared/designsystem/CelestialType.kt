package dev.sadakat.qiraat.shared.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.fraunces_medium
import dev.sadakat.qiraat.shared.resources.manrope_bold
import dev.sadakat.qiraat.shared.resources.manrope_regular
import dev.sadakat.qiraat.shared.resources.manrope_semibold
import org.jetbrains.compose.resources.Font

/**
 * Celestial's Latin type: Fraunces, a soft old-style serif, for names and titles, so a surah's name
 * reads like a heading in a book; Manrope, a clear humanist sans, for everything that is UI. Both
 * are bundled, so the type is the same on every phone.
 */
@Immutable
data class CelestialType(
    /** The biggest names: the surah on the continue card and the full player. */
    val display: TextStyle,
    /** Screen titles. */
    val headline: TextStyle,
    /** Names in rows and cards. */
    val title: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    /** Small capitals over a section ("CONTINUE LISTENING"); uppercase the text itself. */
    val eyebrow: TextStyle,
    val caption: TextStyle,
)

/** The bundled families, loaded from the shared resources. */
@Composable
internal fun celestialType(): CelestialType {
    val serif = FontFamily(Font(Res.font.fraunces_medium, FontWeight.Medium))
    val sans = FontFamily(
        Font(Res.font.manrope_regular, FontWeight.Normal),
        Font(Res.font.manrope_semibold, FontWeight.SemiBold),
        Font(Res.font.manrope_bold, FontWeight.Bold),
    )
    return celestialType(serif, sans)
}

/** The scale in [serif] and [sans] (tests pass stand-ins). */
internal fun celestialType(serif: FontFamily, sans: FontFamily): CelestialType {
    fun LatinValue.style() = TextStyle(
        fontFamily = if (this.serif) serif else sans,
        fontWeight = FontWeight(weight),
        fontSize = size,
        lineHeight = lineHeight,
        letterSpacing = letterSpacing,
    )
    return with(LatinValues) {
        CelestialType(
            display = display.style(),
            headline = headline.style(),
            title = title.style(),
            body = body.style(),
            label = label.style(),
            eyebrow = eyebrow.style(),
            caption = caption.style(),
        )
    }
}

/** The scale's sizes for what a phone draws in fonts of its own: a widget. */
object CelestialTextSizes {
    val display: TextUnit = LatinValues.display.size
    val title: TextUnit = LatinValues.title.size
    val body: TextUnit = LatinValues.body.size
    val label: TextUnit = LatinValues.label.size
    val caption: TextUnit = LatinValues.caption.size

    /** The Quran's sizes, largest first. */
    val quran: List<TextUnit> = with(QuranValues) { listOf(display.size, body.size, title.size, label.size) }
}

/** One Latin style's numbers, as design/tokens.json gives them ([LatinValues]). */
internal class LatinValue(
    val serif: Boolean,
    val weight: Int,
    val size: TextUnit,
    val lineHeight: TextUnit,
    val letterSpacing: TextUnit = TextUnit.Unspecified,
)

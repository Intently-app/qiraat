package dev.sadakat.qiraat.shared.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

/**
 * WCAG 2 contrast of the text colours on what they are drawn on, at night and at dawn, over the top and
 * the bottom of the sky: 4.5:1. Not here: Arabic words still to come, quiet on purpose, and the light end
 * of dawn's gold (issue 29).
 */
class CelestialContrastTest {

    private val palettes = mapOf("night" to CelestialPalette.night, "dawn" to CelestialPalette.dawn)

    @Test
    fun `interface text is readable on the sky, cards and floating bars`() = assertReadable { c ->
        val text = mapOf("ink" to c.ink, "inkMuted" to c.inkMuted, "inkFaint" to c.inkFaint, "accent" to c.accent)
        val surfaces = mapOf("sky" to Color.Transparent, "glass" to c.glass, "chrome" to c.chrome)
        text to surfaces
    }

    @Test
    fun `text on the recited ayah is readable`() = assertReadable { c ->
        mapOf("arabic" to c.arabic, "ink" to c.ink, "inkMuted" to c.inkMuted, "accent" to c.accent) to
            mapOf("focus" to c.focus)
    }

    @Test
    fun `text on gold is readable`() = assertReadable { c ->
        mapOf("onAccent" to c.onAccent) to mapOf("accent" to c.accent)
    }

    private fun assertReadable(pairs: (CelestialColors) -> Pair<Map<String, Color>, Map<String, Color>>) {
        val failures = palettes.flatMap { (theme, colors) ->
            val (texts, surfaces) = pairs(colors)
            val skies = mapOf("top" to colors.sky.top, "bottom" to colors.sky.bottom)
            texts.flatMap { (text, ink) ->
                surfaces.flatMap { (surface, fill) ->
                    skies.mapNotNull { (end, sky) ->
                        val ratio = contrast(ink, fill.compositeOver(sky))
                        "$theme: $text on $surface at the $end of the sky is $ratio".takeIf { ratio < READABLE }
                    }
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun contrast(a: Color, b: Color): Float {
        val (x, y) = a.luminance() to b.luminance()
        return (max(x, y) + 0.05f) / (min(x, y) + 0.05f)
    }

    private companion object {
        const val READABLE = 4.5f
    }
}

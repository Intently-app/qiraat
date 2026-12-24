package dev.sadakat.qiraat.shared.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import dev.sadakat.qiraat.core.domain.model.TajweedRule
import dev.sadakat.qiraat.shared.designsystem.effects.SKY_SHADER
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WCAG 2 contrast of the text colours on what they are drawn on, at night and at dawn, over the top and
 * the bottom of the sky, and under its lights, the arches' glow and the drifting nebula: 4.5:1. Not here:
 * Arabic words still to come, quiet on purpose, and stars.
 * Under the glow only `ink` and `wordMeaning` may be on the recited ayah. `inkFaint` can't be read
 * under the lights; `DesignSystemArchitectureTest` lists where text may use it.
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
    fun `text is readable under the glow and the nebula at full strength`() {
        assertReadable(lit = true) { c ->
            mapOf("ink" to c.ink, "inkMuted" to c.inkMuted, "accent" to c.accent) to
                mapOf("sky" to Color.Transparent, "glass" to c.glass, "chrome" to c.chrome)
        }
        assertReadable(lit = true) { c ->
            mapOf("ink" to c.ink, "wordMeaning" to c.wordMeaning) to
                mapOf("focus" to c.focus)
        }
    }

    /** [lit] repeats the shader's steps, so it can only be trusted while the shader still takes this one. */
    @Test
    fun `the sky's shader thins the nebula out under the glow`() {
        assertTrue("color = layer(color, nebula, wisps * (1.0 - warm));" in SKY_SHADER)
    }

    @Test
    fun `text on the recited ayah is readable`() = assertReadable { c ->
        mapOf("arabic" to c.arabic, "ink" to c.ink, "inkMuted" to c.inkMuted, "accent" to c.accent) to
            mapOf("focus" to c.focus)
    }

    @Test
    fun `tajweed colours are readable, also under the lights and on the recited ayah`() {
        for (lit in listOf(false, true)) {
            assertReadable(lit) { c ->
                TajweedRule.entries.associate { it.name to c.tajweed.of(it) } to
                    mapOf("sky" to Color.Transparent, "focus" to c.focus, "chrome" to c.chrome)
            }
        }
    }

    @Test
    fun `text on gold is readable`() = assertReadable { c ->
        mapOf("onAccent" to c.onAccent) to mapOf("accent" to c.accent, "accentBright" to c.accentBright)
    }

    private fun assertReadable(
        lit: Boolean = false,
        pairs: (CelestialColors) -> Pair<Map<String, Color>, Map<String, Color>>,
    ) {
        val failures = palettes.flatMap { (theme, colors) ->
            val (texts, surfaces) = pairs(colors)
            val skies = if (lit) colors.sky.lit() else listOf(0f, 1f).associate { "$it" to colors.sky.at(it) }
            texts.flatMap { (text, ink) ->
                surfaces.flatMap { (surface, fill) ->
                    skies.mapNotNull { (place, sky) ->
                        val ratio = contrast(ink, fill.compositeOver(sky))
                        "$theme: $text on $surface at $place of the sky is $ratio".takeIf { ratio < READABLE }
                    }
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private companion object {
        const val READABLE = 4.5f
    }
}

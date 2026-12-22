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
 * the bottom of the sky, and where the arches' glow is centred: 4.5:1. Not here: the sky's drifting nebula,
 * muted text on a card in the very middle of the glow, Arabic words still to come, quiet on purpose, and
 * the light end of dawn's gold (issue 29).
 */
class CelestialContrastTest {

    private val palettes = mapOf("night" to CelestialPalette.night, "dawn" to CelestialPalette.dawn)

    @Test
    fun `interface text is readable on the sky, cards and floating bars`() = assertReadable { c ->
        val text = mapOf("ink" to c.ink, "inkMuted" to c.inkMuted, "inkFaint" to c.inkFaint, "accent" to c.accent)
        val surfaces = mapOf("sky" to Color.Transparent, "glass" to c.glass, "chrome" to c.chrome)
        text to surfaces
    }

    /** Screens centre the glow from the top edge down to [LOWEST_GLOW]; text can meet it anywhere there. */
    @Test
    fun `text is readable where the glow is brightest`() {
        assertReadable(inGlow = true) { c ->
            mapOf("ink" to c.ink, "inkMuted" to c.inkMuted, "accent" to c.accent) to
                mapOf("sky" to Color.Transparent, "chrome" to c.chrome)
        }
        assertReadable(inGlow = true) { c -> mapOf("ink" to c.ink) to mapOf("glass" to c.glass, "focus" to c.focus) }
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

    private fun assertReadable(
        inGlow: Boolean = false,
        pairs: (CelestialColors) -> Pair<Map<String, Color>, Map<String, Color>>,
    ) {
        val failures = palettes.flatMap { (theme, colors) ->
            val (texts, surfaces) = pairs(colors)
            val heights = if (inGlow) listOf(0f, LOWEST_GLOW) else listOf(0f, 1f)
            val skies = heights.associateWith { y ->
                colors.sky.at(y).let { if (inGlow) colors.sky.glowOn(it) else it }
            }
            texts.flatMap { (text, ink) ->
                surfaces.flatMap { (surface, fill) ->
                    skies.mapNotNull { (height, sky) ->
                        val ratio = contrast(ink, fill.compositeOver(sky))
                        "$theme: $text on $surface at $height of the sky is $ratio".takeIf { ratio < READABLE }
                    }
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    /** The sky's gradient at [y] of its height, mixed as its shader does. */
    private fun SkyColors.at(y: Float): Color {
        val t = y * y * (3f - 2f * y)
        fun mix(a: Float, b: Float) = a + (b - a) * t
        return Color(mix(top.red, bottom.red), mix(top.green, bottom.green), mix(top.blue, bottom.blue))
    }

    /** The glow at its full strength on [base], as the sky's shader lays it. */
    private fun SkyColors.glowOn(base: Color) = if (additive) {
        Color(
            red = (base.red + glow.red * glow.alpha).coerceAtMost(1f),
            green = (base.green + glow.green * glow.alpha).coerceAtMost(1f),
            blue = (base.blue + glow.blue * glow.alpha).coerceAtMost(1f),
        )
    } else {
        glow.compositeOver(base)
    }

    private fun contrast(a: Color, b: Color): Float {
        val (x, y) = a.luminance() to b.luminance()
        return (max(x, y) + 0.05f) / (min(x, y) + 0.05f)
    }

    private companion object {
        const val READABLE = 4.5f

        /** Reels, the lowest `glowCenter` any screen gives `CelestialSky`. */
        const val LOWEST_GLOW = 0.55f
    }
}

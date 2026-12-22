package dev.sadakat.qiraat.shared.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import dev.sadakat.qiraat.shared.designsystem.effects.SKY_SHADER
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * WCAG 2 contrast of the text colours on what they are drawn on, at night and at dawn, over the top and
 * the bottom of the sky, and under its lights, the arches' glow and the drifting nebula: 4.5:1. Not here:
 * Arabic words still to come, quiet on purpose, the light end of dawn's gold (issue 29), and stars.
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
    fun `text on gold is readable`() = assertReadable { c ->
        mapOf("onAccent" to c.onAccent) to mapOf("accent" to c.accent)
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

    /** The sky's gradient at [y] of its height, mixed as its shader does. */
    private fun SkyColors.at(y: Float): Color {
        val t = y * y * (3f - 2f * y)
        fun mix(a: Float, b: Float) = a + (b - a) * t
        return Color(mix(top.red, bottom.red), mix(top.green, bottom.green), mix(top.blue, bottom.blue))
    }

    /**
     * The sky at every height and distance from the glow, under the nebula's thickest cloud: [SKY_SHADER]'s
     * own steps, without the stars. No screen centres the glow lower than [LOWEST_GLOW], so below that it fades.
     */
    private fun SkyColors.lit(): Map<String, Color> = buildMap {
        for (y in steps()) {
            val below = max(0f, y - LOWEST_GLOW)
            val brightest = exp(-below * below * 16f)
            for (step in steps()) {
                val warm = step * brightest
                put("$y, glow $warm", layer(layer(at(y), nebula, 1f - warm), glow, warm))
            }
        }
    }

    private fun steps() = (0..STEPS).map { it / STEPS.toFloat() }

    private fun SkyColors.layer(base: Color, light: Color, strength: Float): Color {
        val k = light.alpha * strength
        if (!additive) return light.copy(alpha = k).compositeOver(base)
        return Color(
            red = (base.red + light.red * k).coerceAtMost(1f),
            green = (base.green + light.green * k).coerceAtMost(1f),
            blue = (base.blue + light.blue * k).coerceAtMost(1f),
        )
    }

    private fun contrast(a: Color, b: Color): Float {
        val (x, y) = a.luminance() to b.luminance()
        return (max(x, y) + 0.05f) / (min(x, y) + 0.05f)
    }

    private companion object {
        const val READABLE = 4.5f

        /** Reels, the lowest `glowCenter` any screen gives `CelestialSky`. */
        const val LOWEST_GLOW = 0.55f
        const val STEPS = 20
    }
}

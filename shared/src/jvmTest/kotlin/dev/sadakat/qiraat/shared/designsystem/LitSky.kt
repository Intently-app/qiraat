package dev.sadakat.qiraat.shared.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import dev.sadakat.qiraat.shared.designsystem.effects.SKY_SHADER
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/** The sky's gradient at [y] of its height, mixed as its shader does. */
internal fun SkyColors.at(y: Float): Color {
    val t = y * y * (3f - 2f * y)
    fun mix(a: Float, b: Float) = a + (b - a) * t
    return Color(mix(top.red, bottom.red), mix(top.green, bottom.green), mix(top.blue, bottom.blue))
}

/**
 * The sky at every height and distance from the glow, under the nebula's thickest cloud: [SKY_SHADER]'s
 * own steps, without the stars. No screen centres the glow lower than [LOWEST_GLOW], so below that it fades.
 */
internal fun SkyColors.lit(): Map<String, Color> = buildMap {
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

/** WCAG 2's contrast of two opaque colours. */
internal fun contrast(a: Color, b: Color): Float {
    val (x, y) = a.luminance() to b.luminance()
    return (max(x, y) + 0.05f) / (min(x, y) + 0.05f)
}

/** Reels, the lowest `glowCenter` any screen gives `CelestialSky`. */
private const val LOWEST_GLOW = 0.55f
private const val STEPS = 20

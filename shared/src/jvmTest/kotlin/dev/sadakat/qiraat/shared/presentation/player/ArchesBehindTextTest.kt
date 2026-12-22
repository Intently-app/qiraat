package dev.sadakat.qiraat.shared.presentation.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.shared.designsystem.CelestialPalette
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import dev.sadakat.qiraat.shared.designsystem.arches.ArchesMotion
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The player's text runs across the arches, whose light `CelestialContrastTest` doesn't know. This draws
 * them at the voice's loudest, on the sky at its brightest, and looks for the point hardest to read on.
 */
@OptIn(ExperimentalTestApi::class)
class ArchesBehindTextTest {

    @Test
    fun `the translation and the word's meaning are readable across the arches`() {
        for ((theme, colors) in mapOf("night" to CelestialPalette.night, "dawn" to CelestialPalette.dawn)) {
            val drawn = archesOn(theme == "night")
            val translation = drawn.minOf { contrast(colors.ink, it) }
            val meaning = drawn.minOf { contrast(colors.wordMeaning, colors.chrome.compositeOver(it)) }

            assertTrue("$theme: the arches are drawn", drawn.size > 1)
            assertTrue("$theme: the translation is $translation", translation >= READABLE)
            assertTrue("$theme: the word's meaning is $meaning", meaning >= READABLE)
        }
    }

    /** Every colour in the arches as they move, over the sky under its full glow. */
    private fun archesOn(night: Boolean): Set<Color> = buildSet {
        for (time in listOf(0f, 1.3f, 3.2f, 5.7f)) {
            runDesktopComposeUiTest {
                setContent {
                    CelestialTheme(night = night, clock = { time }) {
                        Box(Modifier.size(420.dp).background(litSky(night))) {
                            ArchesBehindText({ ArchesMotion(time, energy = 1f) }, Modifier.size(420.dp))
                        }
                    }
                }
                val pixels = onRoot().captureToImage().toPixelMap()
                for (x in 0 until 420) for (y in 0 until 420) add(pixels[x, y])
            }
        }
    }

    private fun litSky(night: Boolean): Color {
        val sky = (if (night) CelestialPalette.night else CelestialPalette.dawn).sky
        if (!sky.additive) return sky.glow.compositeOver(sky.top)
        fun lit(base: Float, light: Float) = (base + light * sky.glow.alpha).coerceAtMost(1f)
        return Color(
            lit(sky.top.red, sky.glow.red),
            lit(sky.top.green, sky.glow.green),
            lit(sky.top.blue, sky.glow.blue),
        )
    }

    private fun contrast(a: Color, b: Color): Float {
        val (x, y) = a.luminance() to b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }

    private companion object {
        const val READABLE = 4.5f
    }
}

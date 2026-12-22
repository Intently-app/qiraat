package dev.sadakat.qiraat.shared.presentation.components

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
import dev.sadakat.qiraat.shared.designsystem.contrast
import dev.sadakat.qiraat.shared.designsystem.lit
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The player's and the Reels' text runs across the arches, whose light `CelestialContrastTest` doesn't know.
 * This draws them at the voice's loudest, on the sky at its hardest to read on, and measures every point.
 */
@OptIn(ExperimentalTestApi::class)
class ArchesBehindTextTest {

    private val palettes = mapOf(true to CelestialPalette.night, false to CelestialPalette.dawn)

    @Test
    fun `ink, and gold on a floating pane, are readable across the player's arches`() =
        palettes.forEach { (night, colors) ->
            val drawn = archesOn(night, ArchesStrength.BEHIND_INK)
            assertReadable("ink, night=$night", drawn) { contrast(colors.ink, it) }
            assertReadable("meaning, night=$night", drawn) {
                contrast(colors.wordMeaning, colors.chrome.compositeOver(it))
            }
        }

    @Test
    fun `ink and bare word meanings are readable across the Reels' arches`() = palettes.forEach { (night, colors) ->
        val drawn = archesOn(night, ArchesStrength.BEHIND_MEANINGS)
        assertReadable("ink, night=$night", drawn) { contrast(colors.ink, it) }
        assertReadable("meaning, night=$night", drawn) { contrast(colors.wordMeaning, it) }
    }

    private fun assertReadable(text: String, drawn: Set<Color>, ratio: (Color) -> Float) {
        assertTrue("the arches are drawn", drawn.size > 1)
        val lowest = drawn.minOf(ratio)
        assertTrue("$text is $lowest", lowest >= READABLE)
    }

    /** Every colour in the arches as they move, over the sky's brightest at night and darkest at dawn. */
    private fun archesOn(night: Boolean, strength: ArchesStrength): Set<Color> = buildSet {
        val lit = palettes.getValue(night).sky.lit().values
        val sky = if (night) lit.maxBy { it.luminance() } else lit.minBy { it.luminance() }
        for (time in listOf(0f, 1.3f, 3.2f, 5.7f)) {
            runDesktopComposeUiTest {
                setContent {
                    CelestialTheme(night = night, clock = { time }) {
                        Box(Modifier.size(SIDE.dp).background(sky)) {
                            ArchesBehindText({ ArchesMotion(time, energy = 1f) }, strength, Modifier.size(SIDE.dp))
                        }
                    }
                }
                val pixels = onRoot().captureToImage().toPixelMap()
                for (x in 0 until SIDE) for (y in 0 until SIDE) add(pixels[x, y])
            }
        }
    }

    private companion object {
        const val READABLE = 4.5f
        const val SIDE = 420
    }
}

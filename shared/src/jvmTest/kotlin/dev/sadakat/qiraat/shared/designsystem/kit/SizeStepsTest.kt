package dev.sadakat.qiraat.shared.designsystem.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The letters of the Arabic size picker, as drawn in their circles. */
@OptIn(ExperimentalTestApi::class)
class SizeStepsTest {

    @Test
    fun `every letter is whole and centred at night`() = assertLettersFit(night = true, fontScale = 1f)

    @Test
    fun `every letter is whole and centred at dawn`() = assertLettersFit(night = false, fontScale = 1f)

    @Test
    fun `the largest system font size doesn't cut the letters`() = assertLettersFit(night = true, fontScale = 2f)

    private fun assertLettersFit(night: Boolean, fontScale: Float) = runDesktopComposeUiTest {
        val steps = List(5) { "Size $it" }
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(SCALE, fontScale)) {
                CelestialTheme(night = night, clock = { 0f }) {
                    Box(Modifier.background(Color.Gray)) { SizeSteps(steps, selected = 1, onSelect = {}) }
                }
            }
        }

        val heights = steps.map { step ->
            val letter = letterIn(onNodeWithContentDescription(step).captureToImage().toPixelMap())
            assertTrue("$step is off centre: $letter", abs(letter.offX) <= OFF && abs(letter.offY) <= OFF)
            letter.height
        }
        // Its ink is 0.93 em tall in Amiri Quran: anything shorter is cut.
        heights.forEachIndexed { step, height ->
            assertEquals("height of letter $step", INK_EM * (14 + step * 4) * SCALE, height.toFloat(), 2f)
        }
    }

    private data class Letter(val offX: Float, val offY: Float, val height: Int)

    /** The pixels inside the circle that aren't its fill, which the point near its left edge shows. */
    private fun letterIn(pixels: PixelMap): Letter {
        val middle = pixels.width / 2f
        val fill = pixels[pixels.width / 12, pixels.height / 2]
        val ink = (0 until pixels.height).flatMap { y -> (0 until pixels.width).map { it to y } }.filter { (x, y) ->
            val (dx, dy) = x - middle to y - middle
            dx * dx + dy * dy < (middle - 2) * (middle - 2) && pixels[x, y].differsFrom(fill)
        }
        val (left, right) = ink.minOf { it.first } to ink.maxOf { it.first } + 1
        val (top, bottom) = ink.minOf { it.second } to ink.maxOf { it.second } + 1
        return Letter((left + right) / 2f - middle, (top + bottom) / 2f - middle, bottom - top)
    }

    private fun Color.differsFrom(other: Color) =
        abs(red - other.red) + abs(green - other.green) + abs(blue - other.blue) > 0.3f

    private companion object {
        const val SCALE = 2f
        const val OFF = 2f
        const val INK_EM = 0.932f
    }
}

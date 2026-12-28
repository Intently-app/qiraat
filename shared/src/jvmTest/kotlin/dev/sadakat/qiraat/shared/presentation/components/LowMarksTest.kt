package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import dev.sadakat.qiraat.shared.designsystem.QuranType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@OptIn(ExperimentalTestApi::class)
class LowMarksTest {

    /** Draws every word there is in the Quran, a few seconds' work, and looks how far below its line it reaches. */
    @Test
    fun `no word's marks hang lower than the room left for them`() = runDesktopComposeUiTest {
        lateinit var measurer: TextMeasurer
        lateinit var quran: QuranType
        setContent {
            CelestialTheme(night = true, reduceMotion = true, clock = { 0f }) {
                measurer = rememberTextMeasurer(cacheSize = 0)
                quran = Celestial.quran
            }
        }
        waitForIdle()

        val words = wordsOfTheQuran()
        assertTrue("only ${words.size} words read", words.size > 19_000)
        val depths = words.associateWith { measurer.reachBelowLine(it, quran.display) }
        val room = MARKS_BELOW_EM * quran.display.fontSize.value
        assertEquals("words that reach lower than $room", emptyMap<String, Int>(), depths.filterValues { it > room })
        assertTrue("the small meem hangs low, or this measures nothing", depths.getValue("عَلِيمٌۭ") > room / 2)
    }

    /** How many pixels below its own line [word] still has ink, where a pixel is an sp. */
    private fun TextMeasurer.reachBelowLine(word: String, style: TextStyle): Int {
        val density = Density(1f)
        val line = measure(word, style, density = density)
        val width = line.size.width + 2 * EDGE
        val height = line.size.height + 2 * EDGE
        val image = ImageBitmap(width, height)
        val size = Size(width.toFloat(), height.toFloat())
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), size) {
            drawText(line, Color.White, Offset(EDGE.toFloat(), EDGE.toFloat()))
        }
        val pixels = IntArray(width * height)
        image.readPixels(pixels)
        val lowest = pixels.indexOfLast { it ushr ALPHA > FAINT } / width
        return lowest + 1 - EDGE - line.size.height
    }

    private fun wordsOfTheQuran(): Set<String> =
        requireNotNull(File("../core/data/src/androidMain/assets/quran/text").listFiles())
            .flatMap { ARABIC.findAll(it.readText()).toList() }
            .flatMapTo(mutableSetOf()) { it.groupValues[1].split(' ') }

    private companion object {
        val ARABIC = Regex("\"ar\":\"([^\"]+)\"")
        const val EDGE = 40
        const val ALPHA = 24
        const val FAINT = 60
    }
}

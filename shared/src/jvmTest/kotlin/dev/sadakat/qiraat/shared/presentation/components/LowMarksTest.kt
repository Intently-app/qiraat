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
import dev.sadakat.qiraat.shared.designsystem.CelestialType
import dev.sadakat.qiraat.shared.designsystem.QuranType
import dev.sadakat.qiraat.shared.presentation.reader.OVER_THE_NAME
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@OptIn(ExperimentalTestApi::class)
class LowMarksTest {

    /** Draws every word there is in the Quran, a few seconds' work, and looks how far below its line it reaches. */
    @Test
    fun `no word's marks hang lower than the room left for them`() = measuring { measurer, quran ->
        val words = wordsOfTheQuran()
        assertTrue("only ${words.size} words read", words.size > 19_000)
        val depths = words.associateWith { measurer.reachBelowLine(it, quran.display) }
        val room = MARKS_BELOW_EM * quran.display.fontSize.value
        assertEquals("words that reach lower than $room", emptyMap<String, Int>(), depths.filterValues { it > room })
        assertTrue("the small meem hangs low, or this measures nothing", depths.getValue("عَلِيمٌۭ") > room / 2)
    }

    @Test
    fun `no surah's name hangs lower than the room under it in the reader`() = measuring { measurer, quran ->
        val names = NAME.findAll(File("../core/data/src/androidMain/assets/quran/surahs.json").readText())
            .map { it.groupValues[1].removePrefix("سُورَةُ").trim() }.toList()
        assertEquals(114, names.size)
        val depths = names.associateWith { measurer.fineReachBelowLine(it, quran.display) }
        val room = NAMES_BELOW_EM * quran.display.fontSize.value
        assertEquals("names that reach lower than $room", emptyMap<String, Float>(), depths.filterValues { it > room })
        assertTrue("Al-Hajj hangs low, or this measures nothing", depths.getValue(names[AL_HAJJ - 1]) > room / 2)
    }

    @Test
    fun `a meaning under its word, with brackets or without, begins below the word's lowest mark`() =
        measuring { measurer, quran ->
            for (textSize in listOf(SMALLEST_TEXT, 1f, LARGEST_TEXT)) {
                for (arabic in listOf(quran.label, quran.title, quran.title * LARGEST_ARABIC)) {
                    val deepest = measurer.fineReachBelowLine("عَلِيمٌۭ", arabic * textSize)
                    val room = MARKS_BELOW_EM * arabic.fontSize.value * textSize - OVER_THE_MEANING.value
                    for (meaning in listOf("[the]", "(is)", "All-Knowing")) {
                        val letters = room + measurer.spaceOver(meaning, latin.caption * textSize * FINE) / FINE
                        val what = "$meaning at text $textSize, under ${arabic.fontSize}"
                        assertTrue("$what: from $letters, the mark to $deepest", letters >= deepest)
                    }
                }
            }
        }

    @Test
    fun `a surah's English name has the space over it that is counted on`() = measuring { measurer, _ ->
        val space = measurer.spaceOver("Al-Ma'aarij", latin.display * FINE) / FINE
        assertTrue("$space", space >= OVER_THE_NAME.value)
    }

    private operator fun TextStyle.times(by: Float) = copy(fontSize = fontSize * by, lineHeight = lineHeight * by)

    private lateinit var latin: CelestialType

    private fun measuring(test: (TextMeasurer, QuranType) -> Unit) = runDesktopComposeUiTest {
        lateinit var measurer: TextMeasurer
        lateinit var quran: QuranType
        setContent {
            CelestialTheme(night = true, reduceMotion = true, clock = { 0f }) {
                measurer = rememberTextMeasurer(cacheSize = 0)
                quran = Celestial.quran
                latin = Celestial.type
            }
        }
        waitForIdle()
        test(measurer, quran)
    }

    /** How many pixels below its own line [word] still has ink, where a pixel is an sp. */
    private fun TextMeasurer.reachBelowLine(word: String, style: TextStyle): Int =
        inkOf(word, style).let { (rows, height) -> rows.last + 1 - height }

    /** The same in parts of a pixel, less the one that rounding adds. */
    private fun TextMeasurer.fineReachBelowLine(word: String, style: TextStyle): Float =
        (reachBelowLine(word, style * FINE) - 1) / FINE

    /** How many pixels of its line are free above the letters of [text]. */
    private fun TextMeasurer.spaceOver(text: String, style: TextStyle): Int = inkOf(text, style).first.first

    /** From the first row of [text] with ink to the last, from the top of its line, and the line's height. */
    private fun TextMeasurer.inkOf(text: String, style: TextStyle): Pair<IntRange, Int> {
        val density = Density(1f)
        // More than any mark reaches past the line.
        val edge = (style.fontSize.value * 1.2f).toInt()
        val line = measure(text, style, density = density)
        val width = line.size.width + 2 * edge
        val height = line.size.height + 2 * edge
        val image = ImageBitmap(width, height)
        val size = Size(width.toFloat(), height.toFloat())
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), size) {
            drawText(line, Color.White, Offset(edge.toFloat(), edge.toFloat()))
        }
        val pixels = IntArray(width * height)
        image.readPixels(pixels)
        fun inked(pixel: Int) = pixel ushr ALPHA > FAINT
        val rows = pixels.indexOfFirst(::inked) / width - edge..pixels.indexOfLast(::inked) / width - edge
        return rows to line.size.height
    }

    private fun wordsOfTheQuran(): Set<String> =
        requireNotNull(File("../core/data/src/androidMain/assets/quran/text").listFiles())
            .flatMap { ARABIC.findAll(it.readText()).toList() }
            .flatMapTo(mutableSetOf()) { it.groupValues[1].split(' ') }

    private companion object {
        val ARABIC = Regex("\"ar\":\"([^\"]+)\"")
        val NAME = Regex("\"nameArabic\":\"([^\"]+)\"")
        const val AL_HAJJ = 22

        /** As far as the phone's text size and the app's Arabic size go. */
        const val SMALLEST_TEXT = 0.85f
        const val LARGEST_TEXT = 1.3f
        const val LARGEST_ARABIC = 1.75f

        /** Drawn this much larger, to measure parts of a pixel: Linux and the Mac round a whole one differently. */
        const val FINE = 16f
        const val ALPHA = 24
        const val FAINT = 60
    }
}

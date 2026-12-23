package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import org.junit.Assert.assertTrue
import org.junit.Test

/** Letters in colour must be the very letters the text has without it: joined alike, and in the same place. */
@OptIn(ExperimentalTestApi::class)
class TintedTextTest {

    /** Words whose joins break where a colour span begins inside them: 2:26, 1:1, 1:7. */
    private val words = listOf("مَثَلًۭا مَّا", "ٱلرَّحْمَٰنِ", "ٱلضَّآلِّينَ")

    @Test
    fun `colour moves no ink, wherever it begins`() {
        for (word in words) {
            val plain = drawn(word, emptyList()).ink()
            for (start in word.indices) {
                if (word[start] == ' ') continue
                val tinted = drawn(word, listOf(LetterTint(start, start + 1, Color.Red))).ink()
                val moved = plain.indices.count { plain[it] != tinted[it] }
                // Along a mask's edge the soft pixels may differ; a broken join moves whole letters.
                assertTrue("$word at $start: $moved of ${plain.count { it }}", moved <= plain.count { it } / SOFT_EDGE)
            }
        }
    }

    @Test
    fun `a small alef is coloured without its letter`() {
        val word = words[1]
        val alef = word.indexOf('\u0670')
        val pixels = drawn(word, listOf(LetterTint(alef, alef + 1, Color.Red)))
        val red = pixels.rowsWith { it.red > 0.6f && it.green < 0.3f }
        val white = pixels.rowsWith { it.red > 0.6f && it.green > 0.6f }
        assertTrue("the small alef stands highest", red.first() < white.first())
        assertTrue("and none of the letters below it", red.last() < (white.first() + white.last()) / 2)
    }

    private fun drawn(word: String, tints: List<LetterTint>): PixelMap {
        lateinit var pixels: PixelMap
        runDesktopComposeUiTest {
            setContent {
                CelestialTheme(night = true, reduceMotion = true, clock = { 0f }) {
                    Box(Modifier.background(Color.Black).padding(20.dp)) {
                        TintedText(AnnotatedString(word), tints, Celestial.quran.display.copy(color = Color.White))
                    }
                }
            }
            pixels = onRoot().captureToImage().toPixelMap()
        }
        return pixels
    }

    private fun PixelMap.ink() = List(width * height) { this[it % width, it / width].red > INK }

    private fun PixelMap.rowsWith(ink: (Color) -> Boolean) =
        (0 until height).filter { y -> (0 until width).any { x -> ink(this[x, y]) } }

    private companion object {
        const val INK = 0.5f

        /** One inked pixel in so many. */
        const val SOFT_EDGE = 20
    }
}

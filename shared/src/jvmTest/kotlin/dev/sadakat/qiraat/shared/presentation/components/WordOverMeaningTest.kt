package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Each word's meaning in the right-to-left word by word rows. */
@OptIn(ExperimentalTestApi::class)
class WordOverMeaningTest {

    /**
     * In a right-to-left paragraph "(of) a punishment" is drawn as "a punishment (of)". Compared as drawn:
     * the text layout that semantics report doesn't show the row's direction.
     */
    @Test
    fun `a meaning's brackets keep their place`() {
        for (meaning in listOf("(of) a punishment", "প্রত্যাবর্তন (হবে)", "\"এটা")) {
            val expected = drawn(meaning) {
                val style = Celestial.type.caption.copy(color = Celestial.colors.accent)
                BasicText(meaning, style = style.copy(textAlign = TextAlign.Center, textDirection = TextDirection.Ltr))
            }
            val inTheRow = drawn(meaning) { Words("بَأْسًۭا", meaning) { Celestial.quran.label } }

            assertTrue("nothing drawn for $meaning", expected.any { it != Color.Black })
            assertEquals("size of $meaning", expected.size, inTheRow.size)
            assertEquals("pixels of $meaning that differ", 0, expected.indices.count { expected[it] != inTheRow[it] })
        }
    }

    /** The pixels of the text [text] as [content] draws it. */
    private fun drawn(text: String, content: @Composable () -> Unit): List<Color> {
        var pixels = emptyList<Color>()
        runDesktopComposeUiTest {
            setContent {
                CelestialTheme(night = true, clock = { 0f }) { Box(Modifier.background(Color.Black)) { content() } }
            }
            val map = onNodeWithText(text).captureToImage().toPixelMap()
            pixels = (0 until map.height).flatMap { y -> (0 until map.width).map { x -> map[x, y] } }
        }
        return pixels
    }

    @Test
    fun `the lowest marks stay clear of the meaning, in the reader and in Reels`() {
        assertMarksClear { Celestial.quran.label }
        assertMarksClear { Celestial.quran.title }
    }

    /** Draws the word with the lowest marks, and finds a clear row of pixels between it and its meaning. */
    private fun assertMarksClear(style: @Composable () -> TextStyle) = runDesktopComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                CelestialTheme(night = true, clock = { 0f }) {
                    Box(Modifier.background(Color.Black)) { Words("عَلِيمٌۭ", "All-Knower", style) }
                }
            }
        }

        val pixels = onRoot().captureToImage().toPixelMap()
        // The Arabic is nearly white, its meaning gold: only the Arabic has much blue.
        val word = mutableListOf<Int>()
        val meaning = mutableListOf<Int>()
        for (y in 0 until pixels.height) {
            val row = (0 until pixels.width).map { pixels[it, y] }.filter { it.red > INK }
            if (row.any { it.blue > it.red * ARABIC_BLUE }) word += y
            if (row.any { it.blue < it.red * MEANING_BLUE }) meaning += y
        }

        assertTrue("word to ${word.max()}, meaning from ${meaning.min()}", word.max() < meaning.min())
    }

    @Composable
    private fun Words(word: String, meaning: String, style: @Composable () -> TextStyle) =
        WordByWordText(word, listOf(meaning), WordPointer.Off, style())

    private companion object {
        const val INK = 0.5f
        const val ARABIC_BLUE = 0.75f
        const val MEANING_BLUE = 0.6f
    }
}

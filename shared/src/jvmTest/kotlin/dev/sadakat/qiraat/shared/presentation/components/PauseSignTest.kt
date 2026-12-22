package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.model.ArabicTextSize
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pause signs stand high above their word: they must be read while the word is on its gold pill. */
@OptIn(ExperimentalTestApi::class)
class PauseSignTest {

    /** A word with each sign, as bundled. */
    private val words = listOf(
        "رَيْبَ ۛ", // 2:2
        "رَّبِّهِمْ ۖ", // 2:5
        "ٱلسُّفَهَآءُ ۗ", // 2:13
        "ٱلْمَوْتِ ۚ", // 2:19
        "رِّزْقًۭا ۙ", // 2:25
        "مَثَلًۭا ۘ", // 2:26
        "عِوَجَا ۜ", // 18:1
    )

    @Test
    fun `in the running text the sign above the pill is light`() = words.forEach { word ->
        val pixels = drawn { RecitedArabicText(word, WordPointer.Reciting(0), Celestial.quran.body) }
        val above = pixels.rows().take(pixels.pillTop()).flatten()

        assertTrue("$word: its sign is drawn", above.any { it.isLight() })
        assertTrue("$word: nothing dark is off the pill", above.none { it.isDark() })
    }

    @Test
    fun `word by word the pill reaches over the sign, in the reader and in Reels, at every size`() {
        for (size in ArabicTextSize.entries) assertSignOnPill(size.scale) { Celestial.quran.title }
        assertSignOnPill { Celestial.quran.label }
    }

    private fun assertSignOnPill(scale: Float = 1f, style: @Composable () -> TextStyle) = words.forEach { word ->
        val pixels = drawn(scale) { WordByWordText(word, listOf("meaning"), WordPointer.Reciting(0), style()) }
        // All but the pill's own soft edge.
        val above = pixels.rows().take(pixels.pillTop() - 1).flatten()

        assertTrue("$word at $scale: ink above the pill", above.all { it == SKY })
    }

    @Test
    fun `the pointer moves nothing`() {
        val (off, on) = listOf(WordPointer.Off, WordPointer.Reciting(1)).map { pointer ->
            drawn { WordByWordText(words.joinToString(" "), words.map { "meaning" }, pointer, Celestial.quran.title) }
        }

        assertEquals(off.width to off.height, on.width to on.height)
        // Every meaning but the lit word's is where it was.
        val moved = off.rows().flatten().zip(on.rows().flatten()).count { (a, b) -> a != b }
        assertTrue("$moved pixels changed", moved in 1..off.width * off.height / words.size)
    }

    private fun drawn(scale: Float = 1f, content: @Composable () -> Unit): PixelMap {
        lateinit var pixels: PixelMap
        runDesktopComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f)) {
                    CelestialTheme(night = true, arabicScale = scale, reduceMotion = true, clock = { 0f }) {
                        Box(Modifier.background(SKY).padding(40.dp)) { content() }
                    }
                }
            }
            pixels = onRoot().captureToImage().toPixelMap()
        }
        return pixels
    }

    private fun PixelMap.rows() = (0 until height).map { y -> (0 until width).map { x -> this[x, y] } }

    /** The first row with a run of gold as wide as only the pill is. */
    private fun PixelMap.pillTop() = rows().indexOfFirst { row -> row.count { it.isGold() } > PILL_WIDTH }

    private fun Color.isGold() = red > 0.8f && blue in 0.3f..0.5f

    private fun Color.isLight() = red > 0.7f && blue > 0.7f

    private fun Color.isDark() = red < 0.2f && blue < 0.4f

    private companion object {
        /** Blue, which none of the inks has much of alone. */
        val SKY = Color(0f, 0f, 1f)
        const val PILL_WIDTH = 20
    }
}

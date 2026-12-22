package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.model.ArabicWords
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import org.junit.Assert.assertEquals
import org.junit.Test

/** A tap on an ayah's Arabic finds the word under it. */
@OptIn(ExperimentalTestApi::class)
class WordTapsTest {

    // 18:5, several lines at this width, with pause signs.
    private val ayah =
        "مَّا لَهُم بِهِۦ مِنْ عِلْمٍۢ وَلَا لِءَابَآئِهِمْ ۚ " +
            "كَبُرَتْ كَلِمَةًۭ تَخْرُجُ مِنْ أَفْوَٰهِهِمْ ۚ " +
            "إِن يَقُولُونَ إِلَّا كَذِبًۭا"

    private val tapped = mutableListOf<Int>()
    private var beside = 0
    private var held = 0
    private val taps = WordTaps(onWord = { tapped += it }, onBeside = { beside++ }, onLongPress = { held++ })

    private fun screen(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest {
        setContent { CelestialTheme(night = true, reduceMotion = true, clock = { 0f }) { content() } }
        test()
    }

    @Test
    fun `each word of a running ayah answers for itself`() = screen({ RunningText() }) {
        val words = ArabicWords.ranges(ayah)
        for (range in words) {
            val word = layout().getPathForRange(range.first, range.last + 1).getBounds()
            // Its middle, and just inside both of its ends.
            for (at in listOf(word.center, word.centerLeft + Offset(1f, 0f), word.centerRight - Offset(1f, 0f))) {
                onNodeWithTag(TAG).performTouchInput { click(at) }
            }
        }
        assertEquals(words.indices.flatMap { listOf(it, it, it) }, tapped)
        assertEquals(0, beside)
    }

    @Test
    fun `past the end of a line is no word, and holding is the ayah's`() = screen({ RunningText() }) {
        val layout = layout()
        val last = layout.lineCount - 1
        val left = layout.getLineLeft(last)
        assertEquals("the last line is short", true, left > SHORT_BY)
        onNodeWithTag(TAG).performTouchInput { click(Offset(2f, layout.getLineBottom(last) - 2f)) }
        assertEquals(1, beside)

        onNodeWithTag(TAG).performTouchInput { longClick(center) }
        assertEquals(1, held)
        assertEquals(emptyList<Int>(), tapped)
    }

    @Test
    fun `word by word, a word and its meaning answer for the word`() = screen({
        WordByWordText("قُلْ هُوَ", listOf("Say", "He"), WordPointer.Off, Celestial.quran.label, taps = taps)
    }) {
        onNodeWithText("He", useUnmergedTree = true).performTouchInput { click() }
        onNodeWithText("قُلْ", useUnmergedTree = true).performTouchInput { click() }
        assertEquals(listOf(1, 0), tapped)
    }

    @Composable
    private fun RunningText() {
        val width = Modifier.width(320.dp).testTag(TAG)
        RecitedArabicText(ayah, WordPointer.Off, Celestial.quran.body, width, taps = taps)
    }

    private fun ComposeUiTest.layout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        onNodeWithTag(TAG).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.single()
    }

    private companion object {
        const val TAG = "ayah"
        const val SHORT_BY = 60f
    }
}

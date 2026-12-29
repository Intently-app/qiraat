package dev.sadakat.qiraat.shared.presentation.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.model.ArabicWords
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Revelation
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.shared.designsystem.captureGolden
import dev.sadakat.qiraat.shared.designsystem.onSmallPhone
import dev.sadakat.qiraat.shared.presentation.components.ClearOf
import dev.sadakat.qiraat.shared.presentation.components.LongAyah
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The reader in an ayah taller than a small phone's screen: Al-Baqara 2:187, as bundled. */
@OptIn(ExperimentalTestApi::class)
class FollowLongAyahTest {

    private val words = ArabicWords.ranges(LongAyah.ayah.arabic)
    private var pointer by mutableStateOf<WordPointer>(WordPointer.Reciting(0))
    private var state by mutableStateOf(
        SurahReaderUiState(
            surah = Surah(2, "البَقَرَةِ", "Al-Baqara", "The Cow", 286, Revelation.MEDINAN),
            // Each at its number in the list, as in a whole surah.
            ayahs = with(LongAyah) {
                listOf(before, ayah, after, before, after)
            }.mapIndexed { at, ayah -> ayah.copy(number = at + 1) },
            mode = RecitationMode.ARABIC_ENGLISH,
            playingAyah = 2,
        ),
    )

    @Test
    fun `the recited line stays in sight, and then the meaning read aloud`() = reader {
        recite(0)
        assertClear(lineOf(0), "the first line")
        recite(MIDDLE)
        assertClear(lineOf(MIDDLE), "the line in the middle")
        onRoot().captureGolden("reader_long_ayah")
        recite(words.lastIndex)
        assertClear(lineOf(words.lastIndex), "the last line")

        pointer = WordPointer.Translating
        waitForIdle()
        val meaning = textOf(LongAyah.ayah.english).boundsInRoot
        assertTrue("the meaning from its beginning: $meaning", with(screen) { meaning.top.toDp() } in TOP..SCREEN / 2)

        recite(0)
        assertClear(lineOf(0), "the first line again")
    }

    @Test
    fun `word by word the recited word stays in sight`() = reader(density = 0.5f) {
        state = state.copy(wordMeanings = mapOf(2 to words.map { "word" }))
        for (word in listOf(MIDDLE, words.lastIndex)) {
            recite(word)
            val place = textOf(LongAyah.ayah.arabic.substring(words[word])).boundsInRoot
            assertClear(place.top..place.bottom, "word $word")
        }
    }

    @Test
    fun `scrolled away by hand nothing moves, and the chip leads back to the line`() = reader(density = 0.5f) {
        recite(MIDDLE)
        onNodeWithTag("ayah_list").performTouchInput {
            // In few steps, and held at the end, so it stays where it is left.
            down(Offset(centerX, height * 0.3f))
            repeat(3) { moveBy(Offset(0f, height * 0.2f)) }
            advanceEventTime(HOLD_MS)
            up()
        }
        waitForIdle()
        val left = textOf(LongAyah.ayah.arabic).positionInRoot.y
        recite(words.lastIndex)
        assertEquals("nothing moves", left, textOf(LongAyah.ayah.arabic).positionInRoot.y, 0f)

        onNodeWithTag("jump_to_reciting").assertIsDisplayed().performTouchInput { click() }
        waitForIdle()
        assertClear(lineOf(words.lastIndex), "the line, after the chip")
        recite(0)
        assertClear(lineOf(0), "followed again")
    }

    @Test
    fun `an ayah tapped after scrolling away is gone to at once, not by way of the old line`() =
        reader(density = 0.5f) {
            recite(MIDDLE)
            onNodeWithTag("ayah_list").performTouchInput {
                down(Offset(centerX, height * 0.8f))
                repeat(3) { moveBy(Offset(0f, -height * 0.2f)) }
                advanceEventTime(HOLD_MS)
                up()
            }
            waitForIdle()
            val left = textOf(LongAyah.ayah.arabic).positionInRoot.y

            // The old ayah is still heard until the new one is there.
            onNodeWithTag("ayah_3").performTouchInput { click(Offset(centerX, 4f)) }
            recite(MIDDLE + 1)
            assertEquals("nothing moves yet", left, textOf(LongAyah.ayah.arabic).positionInRoot.y, 0f)

            state = state.copy(playingAyah = 3)
            recite(0)
            val top = with(screen) { onNodeWithTag("ayah_3").fetchSemanticsNode().positionInRoot.y.toDp() }
            assertTrue("in the upper half: $top", top in TOP..SCREEN / 2)
        }

    @Test
    fun `a tapped ayah that never begins gives way to the recited one again`() = reader(density = 0.5f) {
        recite(0)
        onNodeWithTag("ayah_1").performTouchInput { click(Offset(centerX, height - 4f)) }
        recite(words.lastIndex)
        val covered = lineOf(words.lastIndex).endInclusive > with(screen) { (SCREEN - PLAYER).toPx() }
        assertTrue("it waits for the tapped one", covered)
        mainClock.advanceTimeBy(A_WHILE_MS)
        waitForIdle()
        assertClear(lineOf(words.lastIndex), "followed again")
    }

    @Test
    fun `what is out of the clear goes to the reading line, or higher if it has to`() {
        val clear = ClearOf(edge = 20f, marks = 10f, ahead = 50f)
        val height = 400f
        fun on(top: Float, tall: Float = 50f) = clear.scrollOnto(line = 100f, Rect(0f, top, 1f, top + tall), height)
        assertEquals("clear, with the next line", 0f, on(270f), 0f)
        assertEquals("the next line is not", 171f, on(271f), 0f)
        assertEquals("above", -95f, on(5f), 0f)
        assertEquals("all of a tall one fits only higher up", 250f, on(300f, tall = 320f), 0f)
        assertEquals("a taller one from its beginning", 280f, on(300f, tall = 600f), 0f)
    }

    private fun reader(density: Float = 2f, test: ComposeUiTest.() -> Unit) = onSmallPhone(
        night = true,
        content = {
            screen = LocalDensity.current
            ReaderScreen(state, pointer, ReaderActions(), bottomPadding = PLAYER)
        },
        density = density,
        test = test,
    )

    /** As the screen is drawn: the test itself has another one. */
    private var screen = Density(1f)

    private fun ComposeUiTest.recite(word: Int) {
        pointer = WordPointer.Reciting(word)
        waitForIdle()
    }

    private fun ComposeUiTest.textOf(text: String) = onNode(
        SemanticsMatcher("the text") { node ->
            node.config.getOrElseNullable(SemanticsProperties.Text) { null }?.any { it.text == text } == true
        },
        useUnmergedTree = true,
    ).fetchSemanticsNode()

    /** From the top to the bottom of the line with [word], down the screen. */
    private fun ComposeUiTest.lineOf(word: Int): ClosedFloatingPointRange<Float> {
        val text = textOf(LongAyah.ayah.arabic)
        val layouts = mutableListOf<TextLayoutResult>()
        requireNotNull(text.config[SemanticsActions.GetTextLayoutResult].action)(layouts)
        val line = layouts.single().getLineForOffset(words[word].first)
        return text.positionInRoot.y.let {
            it + layouts.single().getLineTop(line)..it + layouts.single().getLineBottom(line)
        }
    }

    private fun ComposeUiTest.assertClear(line: ClosedFloatingPointRange<Float>, what: String) = with(screen) {
        val (top, bottom) = line.start.toDp() to line.endInclusive.toDp()
        assertTrue("$what: $top to $bottom", top >= TOP && bottom <= SCREEN - PLAYER)
    }

    private companion object {
        /** A word in the middle of the ayah. */
        const val MIDDLE = 48

        const val HOLD_MS = 300L

        /** Longer than a tapped ayah may take to begin. */
        const val A_WHILE_MS = 6_000L

        /** The small phone's height, and what covers it: the bar at the top and the mini player. */
        val SCREEN = 640.dp
        val TOP = 56.dp
        val PLAYER = 72.dp
    }
}

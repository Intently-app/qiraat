package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.model.ArabicWords
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Revelation
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.PlaybackProgress
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import dev.sadakat.qiraat.shared.designsystem.captureGolden
import dev.sadakat.qiraat.shared.designsystem.onSmallPhone
import dev.sadakat.qiraat.shared.presentation.hifz.HifzAyahUi
import dev.sadakat.qiraat.shared.presentation.hifz.HifzKind
import dev.sadakat.qiraat.shared.presentation.hifz.HifzPhase
import dev.sadakat.qiraat.shared.presentation.hifz.HifzSessionActions
import dev.sadakat.qiraat.shared.presentation.hifz.HifzSessionScreen
import dev.sadakat.qiraat.shared.presentation.hifz.HifzSessionUiState
import dev.sadakat.qiraat.shared.presentation.main.MainTab
import dev.sadakat.qiraat.shared.presentation.main.MainTabs
import dev.sadakat.qiraat.shared.presentation.main.MiniPlayerActions
import dev.sadakat.qiraat.shared.presentation.player.PlayerActions
import dev.sadakat.qiraat.shared.presentation.player.PlayerScreen
import dev.sadakat.qiraat.shared.presentation.player.PlayerUiState
import dev.sadakat.qiraat.shared.presentation.reels.PassageText
import dev.sadakat.qiraat.shared.presentation.reels.ReelPage
import dev.sadakat.qiraat.shared.presentation.reels.ReelPlayback
import dev.sadakat.qiraat.shared.presentation.reels.ReelsActions
import dev.sadakat.qiraat.shared.presentation.reels.ReelsScreen
import dev.sadakat.qiraat.shared.presentation.reels.ReelsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** An ayah taller than its place, on a small phone: Al-Baqara 2:187, as bundled. */
@OptIn(ExperimentalTestApi::class)
class LongAyahTest {

    private var pointer by mutableStateOf<WordPointer>(WordPointer.Reciting(0))

    /** On the text alone, with no sky to draw: every word there is. */
    @Test
    fun `every word's line is in sight, with the next one under it`() = onSmallPhone(
        night = true,
        content = {
            FollowRecitation(Celestial.quran.display) { followed ->
                Column(Modifier.height(PLACE).then(followed.scrolling)) {
                    RecitedArabicText(
                        LongAyah.ayah.arabic,
                        pointer,
                        Celestial.quran.display,
                        keepCurrentLineInView = true,
                        topEdge = followed.topEdge,
                    )
                    Spacer(Modifier.height(lowMarksRoom(Celestial.quran.display)))
                }
            }
        },
    ) {
        val words = ArabicWords.ranges(LongAyah.ayah.arabic)
        // Forward as it is recited, and back to the beginning for a repeat.
        for (word in words.indices + 0) {
            pointer = WordPointer.Reciting(word)
            waitForIdle()
            assertInSight(words[word], "word $word")
            assertInSight(words[minOf(word + 1, words.lastIndex)], "the word after $word")
        }
    }

    /** Little further than where the meaning begins, the text ends: what runs past stays there. */
    @Test
    fun `a glide over the whole ayah ends where the meaning begins`() {
        for (place in listOf(360.dp, 392.dp, 420.dp)) {
            pointer = WordPointer.Reciting(0)
            onSmallPhone(
                night = true,
                density = 1f,
                content = {
                    CelestialTheme(night = true, reduceMotion = false, clock = { 0f }) {
                        FollowRecitation(Celestial.quran.display) { followed ->
                            Column(Modifier.height(place).then(followed.scrolling)) {
                                RecitedArabicText(
                                    LongAyah.ayah.arabic,
                                    pointer,
                                    Celestial.quran.display,
                                    keepCurrentLineInView = true,
                                )
                                InViewWhile(read = pointer == WordPointer.Translating) {
                                    BasicText(LongAyah.ayah.english, it.height(place - 10.dp))
                                }
                            }
                        }
                    }
                },
            ) { assertMeaningFromItsBeginning() }
        }
    }

    /** As when the player is opened while the meaning is being read. */
    @Test
    fun `the player goes to a meaning far down, also with the largest text`() {
        for (textSize in listOf(1f, 1.3f)) {
            pointer = WordPointer.Reciting(0)
            onSmallPhone(night = true, content = { Player() }, density = 0.5f, textSize = textSize) {
                assertMeaningFromItsBeginning()
            }
        }
    }

    private fun ComposeUiTest.assertMeaningFromItsBeginning() {
        waitForIdle()
        pointer = WordPointer.Translating
        waitForIdle()
        val isMeaning = isText(LongAyah.ayah.english)
        val box = onAllNodes(scrolls and hasAnyDescendant(isMeaning), useUnmergedTree = true)
            .fetchSemanticsNodes().minBy { it.size.height }
        val meaning = onNode(isMeaning, useUnmergedTree = true).fetchSemanticsNode()
        val down = (meaning.positionInRoot.y - box.positionInRoot.y) / box.layoutInfo.density.density
        assertEquals("down the box, in dp", EDGE_FADE.value, down, 2f)
    }

    @Test
    fun `the player keeps the recited line in sight`() = follows("player") { Player() }

    @Test
    fun `memorising keeps the recited line in sight`() = follows("hifz", meaningToo = false) { Memorising() }

    @Test
    fun `Reels keep the recited line in sight, and then its meaning`() = follows("reels") { Reels() }

    @Test
    fun `Reels word by word`() = onSmallPhone(night = true, content = { Reels(wordByWord = true) }) {
        pointer = WordPointer.Reciting(MIDDLE)
        onRoot().captureGolden("long_ayah_reels_words")
    }

    @Composable
    private fun Player() = PlayerScreen(
        PlayerUiState(
            NowPlaying(2, 187, Track.ARABIC, RecitationMode.ARABIC_ENGLISH, isPlaying = true, isBuffering = false),
            surahName = "Al-Baqara",
            ayahArabic = LongAyah.ayah.arabic,
            ayahTranslation = LongAyah.ayah.english,
        ),
        pointer,
        { PlaybackProgress(0, 83_000, 1_420_000) },
        PlayerActions(),
    )

    @Composable
    private fun Memorising() = HifzSessionScreen(
        HifzSessionUiState(
            isLoading = false,
            ayah = HifzAyahUi(
                AyahRef(2, 187),
                "Al-Baqara",
                HifzKind.NEW,
                LongAyah.ayah.arabic,
                LongAyah.ayah.english,
                before = null,
            ),
            phase = HifzPhase.LISTEN,
            number = 1,
            count = 3,
            isPlaying = true,
        ),
        pointer,
        HifzSessionActions(),
    )

    @Composable
    private fun Reels(wordByWord: Boolean = false) {
        val passage = ReelPassage(2, 187, 187)
        val surah = Surah(2, "البَقَرَةِ", "Al-Baqara", "The Cow", 286, Revelation.MEDINAN)
        val meanings = mapOf(
            187 to List(ArabicWords.ranges(LongAyah.ayah.arabic).size) {
                "word"
            },
        ).takeIf { wordByWord }
        val state = ReelsUiState(
            pages = listOf(
                ReelPage.Passage(passage, PassageText(surah, listOf(LongAyah.ayah), meanings.orEmpty())),
                ReelPage.Pause(reflected = 1),
            ),
            playback = ReelPlayback(187, isPlaying = true, isBuffering = false, ended = false),
            translation = Track.ENGLISH,
            wordByWord = wordByWord,
        )
        MainTabs(MainTab.REELS, onSelect = {}, player = null, MiniPlayerActions({}, {}, {})) { _, padding ->
            ReelsScreen(state, pointer, progress = { 0.45f }, actions = ReelsActions(), contentPadding = padding)
        }
    }

    private fun follows(name: String, meaningToo: Boolean = true, screen: @Composable () -> Unit) =
        onSmallPhone(night = true, content = screen) {
            val words = ArabicWords.ranges(LongAyah.ayah.arabic)
            for (word in listOf(0, MIDDLE, words.lastIndex)) {
                pointer = WordPointer.Reciting(word)
                waitForIdle()
                assertInSight(words[word], "word $word")
                if (word == MIDDLE) onRoot().captureGolden("long_ayah_$name")
            }
            if (!meaningToo) return@onSmallPhone
            pointer = WordPointer.Translating
            onRoot().captureGolden("long_ayah_${name}_meaning")
        }

    /** The line with [word] is wholly in the box it scrolls in, with room for the marks below it. */
    private fun ComposeUiTest.assertInSight(word: IntRange, what: String) {
        val isAyah = isText(LongAyah.ayah.arabic)
        val text = onNode(isAyah, useUnmergedTree = true).fetchSemanticsNode()
        val box = onAllNodes(scrolls and hasAnyDescendant(isAyah), useUnmergedTree = true)
            .fetchSemanticsNodes().minBy { it.size.height }.boundsInRoot
        val layouts = mutableListOf<TextLayoutResult>()
        requireNotNull(text.config[SemanticsActions.GetTextLayoutResult].action)(layouts)
        val layout = layouts.single()
        val line = layout.getLineForOffset(word.first)
        val top = text.positionInRoot.y + layout.getLineTop(line)
        val marks = MARKS_BELOW_EM * layout.layoutInput.style.fontSize.value * layout.layoutInput.density.density
        val bottom = text.positionInRoot.y + layout.getLineBottom(line) + marks
        assertTrue("$what: $top..$bottom in $box", top >= box.top && bottom <= box.bottom)
    }

    private val scrolls = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    private fun isText(text: String) = SemanticsMatcher("has the text") { node ->
        node.config.getOrElseNullable(SemanticsProperties.Text) { null }?.any { it.text == text } == true
    }

    private companion object {
        /** About what the player leaves for the ayah on a small phone. */
        val PLACE = 320.dp

        /** A word in the middle of the ayah. */
        const val MIDDLE = 48
    }
}

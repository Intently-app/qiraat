package dev.sadakat.qiraat.shared.presentation.reels

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.model.Ayah
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.model.TranslatedAyah
import dev.sadakat.qiraat.core.domain.model.TranslationPacks
import dev.sadakat.qiraat.core.domain.model.TranslationSource
import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import dev.sadakat.qiraat.core.testing.TestQuran
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The card never shows part of a translation: it is whole, or it is with the shared text only. */
@OptIn(ExperimentalTestApi::class)
class ShareCardTest {

    private val arabic = TestQuran.ayahs(1).first().arabic
    private val passage = ReelPassage(2, 16, 16)

    @Test
    fun `a long translation shrinks until it is whole`() = card(words = 110) { text ->
        val layouts = mutableListOf<TextLayoutResult>()
        onNodeWithText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertFalse(layouts.single().hasVisualOverflow)
        onNodeWithText("Muhammad Junagarhi, QuranEnc.com, 1.1.3").assertExists()
    }

    @Test
    fun `the arches make room before a translation is left out`() = card(mostWords) { text ->
        val layouts = mutableListOf<TextLayoutResult>()
        onNodeWithText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertFalse(layouts.single().hasVisualOverflow)
        onNodeWithText("Muhammad Junagarhi, QuranEnc.com, 1.1.3").assertExists()
        val top = onNodeWithText(arabic, substring = true).getUnclippedBoundsInRoot().top
        assertTrue("$mostWords words, and the Arabic begins at $top, under large arches", top < UNDER_LARGE_ARCHES)
    }

    @Test
    fun `the picture is taken once the card is whole, however long its translation`() {
        for (words in listOf(110, mostWords, 900)) {
            assertArrayEquals("$words words", picture(words, late = true), picture(words, late = false))
        }
    }

    @Test
    fun `one with no room leaves the card to the Arabic, and its credit goes with it`() = card(words = 900) { text ->
        onNodeWithText(text).assertDoesNotExist()
        onNodeWithText("QuranEnc.com", substring = true).assertDoesNotExist()
        onNodeWithText(arabic, substring = true).assertExists()
    }

    /**
     * The longest translation the card still shows. It is looked for, as every system has another Urdu font: 187 words
     * on a Mac are too many on Linux (qiraat#248).
     */
    private val mostWords: Int by lazy {
        var fits = SHORT
        var tooMany = LONG
        runComposeUiTest {
            var words by mutableStateOf(fits)
            setContent {
                CelestialTheme(night = true, reduceMotion = true) {
                    key(words) { ShareCard(passage, text(words), Track.ENGLISH, Modifier.size(360.dp, 640.dp)) }
                }
            }
            while (tooMany - fits > 1) {
                words = (fits + tooMany) / 2
                waitForIdle()
                val shown = onAllNodesWithText(urdu(words)).fetchSemanticsNodes().isNotEmpty()
                if (shown) fits = words else tooMany = words
            }
        }
        fits
    }

    private fun card(words: Int, check: ComposeUiTest.(text: String) -> Unit) = runComposeUiTest {
        setContent {
            CelestialTheme(night = true, reduceMotion = true) {
                ShareCard(passage, text(words), Track.ENGLISH, Modifier.size(360.dp, 640.dp))
            }
        }
        waitForIdle()
        check(urdu(words))
    }

    /** The pixels of the picture that is shared or, if [late], of the same card long after it came to rest. */
    private fun picture(words: Int, late: Boolean): IntArray {
        var pixels: IntArray? = null
        runComposeUiTest {
            var resting: GraphicsLayer? = null
            setContent {
                CelestialTheme(night = true, reduceMotion = true) {
                    CaptureOffScreen(onCapture = { if (!late) pixels = it.toPixelMap().buffer }) {
                        val layer = rememberGraphicsLayer().also { resting = it }
                        Box(
                            Modifier.drawWithContent {
                                layer.record { this@drawWithContent.drawContent() }
                                drawLayer(layer)
                            },
                        ) {
                            ShareCard(passage, text(words), Track.ENGLISH)
                        }
                    }
                }
            }
            mainClock.advanceTimeBy(1_000)
            waitForIdle()
            if (late) pixels = runBlocking { resting!!.toImageBitmap() }.toPixelMap().buffer
        }
        return pixels!!
    }

    private fun urdu(words: Int) = List(words) { "روشنی" }.joinToString(" ")

    private fun text(words: Int): PassageText {
        val chosen = TranslatedAyah(urdu(words), TranslationSource(TranslationPacks.all.first(), "1.1.3"))
        return PassageText(TestQuran.surah(2), listOf(Ayah(2, 16, 23, arabic, "", "", chosen)))
    }

    private companion object {
        /** Words that fit in any font, and words that fit in none. */
        const val SHORT = 50
        const val LONG = 900

        /** The card's edge and the large arches: with those, the Arabic begins further down than this. */
        val UNDER_LARGE_ARCHES = 156.dp
    }
}

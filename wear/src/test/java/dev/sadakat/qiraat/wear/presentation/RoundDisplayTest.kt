package dev.sadakat.qiraat.wear.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.TimeSource
import androidx.wear.compose.material3.TimeText
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.core.domain.player.PlaybackError
import dev.sadakat.qiraat.core.domain.player.PlaybackSpeed
import dev.sadakat.qiraat.core.domain.repository.SurahDownloadState
import dev.sadakat.qiraat.core.testing.TestQuran
import dev.sadakat.qiraat.wear.presentation.home.HomeScreen
import dev.sadakat.qiraat.wear.presentation.home.WearHomeUiState
import dev.sadakat.qiraat.wear.presentation.juz.JuzRowUiModel
import dev.sadakat.qiraat.wear.presentation.juz.JuzScreen
import dev.sadakat.qiraat.wear.presentation.juz.WearJuzUiState
import dev.sadakat.qiraat.wear.presentation.mode.ModeScreen
import dev.sadakat.qiraat.wear.presentation.mode.WearModeUiState
import dev.sadakat.qiraat.wear.presentation.nowplaying.NowPlayingScreen
import dev.sadakat.qiraat.wear.presentation.nowplaying.TextPage
import dev.sadakat.qiraat.wear.presentation.nowplaying.WearNowPlayingUiState
import dev.sadakat.qiraat.wear.presentation.options.OptionsScreen
import dev.sadakat.qiraat.wear.presentation.options.RepeatSelection
import dev.sadakat.qiraat.wear.presentation.options.WearOptionsUiState
import dev.sadakat.qiraat.wear.presentation.revision.RevisionAyah
import dev.sadakat.qiraat.wear.presentation.revision.RevisionScreen
import dev.sadakat.qiraat.wear.presentation.revision.RevisionUiState
import dev.sadakat.qiraat.wear.presentation.surah.SurahScreen
import dev.sadakat.qiraat.wear.presentation.surah.WearSurahUiState
import dev.sadakat.qiraat.wear.presentation.surahlist.SurahListScreen
import dev.sadakat.qiraat.wear.presentation.surahlist.SurahRowUiModel
import dev.sadakat.qiraat.wear.presentation.surahlist.WearSurahListUiState
import dev.sadakat.qiraat.wear.presentation.theme.QiraatWearTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.hypot
import kotlin.math.min

/**
 * Nothing on the watch is cut off by its round edge: every line of text and every button can be seen whole,
 * at rest where a screen doesn't scroll and at some point of the scroll where it does.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class RoundDisplayTest(private val size: String, private val fontScale: Float = 1f) {

    @get:Rule
    val rule = createComposeRule()

    private var case by mutableStateOf(CASES.first())

    @Test
    fun `every screen fits inside the round display`() {
        RuntimeEnvironment.setFontScale(fontScale)
        rule.setContent {
            key(case) {
                QiraatWearTheme {
                    AppScaffold(timeText = { TimeText(timeSource = TenPastTen) }) {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                            case.content()
                        }
                    }
                }
            }
        }
        assertEquals("", CASES.flatMap(::cutOff).joinToString("\n"))
    }

    private fun cutOff(next: Case): List<String> {
        case = next
        rule.waitForIdle()
        next.tap?.let { rule.onNodeWithText(it).performClick() }
        rule.waitForIdle()
        val all = mutableListOf<Part>()
        val whole = mutableSetOf<String>()
        val wrong = mutableSetOf<String>()
        val steps = if (next.scrolls) SCROLL_STEPS else 0
        for (step in 0..steps) {
            val parts = parts()
            all += parts
            whole += parts.filter { it.fits(next) }.map { it.id }
            // A question's answers are there as it's asked, without scrolling.
            if (step == 0 && next.tap != null && fontScale == 1f) {
                wrong += parts.filterNot { it.isText || it.fits(next) }.map { "${it.name} as it opens" }
            }
            wrong += parts.filter { it.shortened }.map { "${it.name} is shortened or broken" }
            // Scrolled as far as it goes, the last line has nowhere better to go.
            val last = parts.filter { it.isText }.maxByOrNull { it.rect.bottom }
            if (step == steps && last?.fits(next) == false) wrong += "${last.name} at the end"
            if (step == 0 || step == steps) shot("${next.name}_$step")
            if (step < steps) scroll()
        }
        val never = all.filterNot { it.id in whole }.map { it.name }.toSet()
        return (never + wrong).map { "$size ${next.name}: $it" }
    }

    private fun scroll() {
        rule.onAllNodes(isRoot()).onLast().performTouchInput {
            down(center)
            moveBy(Offset(0f, -viewConfiguration.touchSlop - height * SCROLL_PART))
            advanceEventTime(STILL_MS)
            move()
            up()
        }
        rule.waitForIdle()
    }

    private fun shot(name: String) {
        rule.mainClock.advanceTimeBy(STILL_MS)
        rule.onAllNodes(isRoot()).onLast()
            .captureRoboImage(
                "build/round/${size}_$name.png",
                roborazziOptions = RoborazziOptions(
                    taskType = RoborazziTaskType.Record,
                ),
            )
    }

    /** What the screen in front holds: a dialog is a root of its own, over the screen that asked. */
    private fun parts(): List<Part> {
        val screen = rule.onAllNodes(isRoot(), useUnmergedTree = true).onLast().fetchSemanticsNode()
        // A dialog also measures copies of its parts, which it never places.
        val nodes = screen.andInside().filter { it.layoutInfo.isPlaced }
        val buttons = nodes.filter { SemanticsActions.OnClick in it.config }.map { node ->
            val (width, height) = node.layoutInfo.coordinates.size
            val bounds = Rect(0f, 0f, width.toFloat(), height.toFloat())
            Part("${node.id}", "button ${node.words()}", node.toRoot(bounds), round = true)
        }
        return nodes.flatMap(::lines) + buttons.filterNot { it.name in EDGE_BUTTONS || it.rect.isEmpty }
    }

    private fun SemanticsNode.andInside(): List<SemanticsNode> = listOf(this) + children.flatMap { it.andInside() }

    private fun SemanticsNode.words() = andInside().flatMap {
        it.config.getOrNull(SemanticsProperties.Text).orEmpty() +
            it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    }.joinToString(" ")

    private fun lines(node: SemanticsNode): List<Part> {
        val results = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        val layout = results.firstOrNull() ?: return emptyList()
        val letters = with(layout.layoutInput) { with(density) { style.fontSize.toPx() } }
        return (0 until layout.lineCount).map { line ->
            val base = layout.getLineBaseline(line)
            Part(
                "${node.id}/$line",
                "\"${layout.layoutInput.text.substring(layout.getLineStart(line), layout.getLineEnd(line)).trim()}\"",
                node.toRoot(
                    Rect(layout.getLineLeft(line), base - letters * CAPITALS, layout.getLineRight(line), base),
                ),
                shortened = layout.isLineEllipsized(line) || layout.breaksWord(line),
                isText = true,
            )
        }
    }

    private fun TextLayoutResult.breaksWord(line: Int): Boolean {
        val end = getLineEnd(line)
        val text = layoutInput.text
        return line < lineCount - 1 && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
    }

    /** Where [rect] is on the display, at the size it has there; a turned button keeps its own width and height. */
    private fun SemanticsNode.toRoot(rect: Rect): Rect {
        val at = layoutInfo.coordinates
        val corner = at.localToRoot(rect.topLeft)
        val width = (at.localToRoot(rect.topRight) - corner).getDistance()
        val height = (at.localToRoot(rect.bottomLeft) - corner).getDistance()
        return Rect(at.localToRoot(rect.center) - Offset(width / 2, height / 2), Size(width, height))
    }

    private inner class Part(
        val id: String,
        val name: String,
        val rect: Rect,
        val round: Boolean = false,
        val shortened: Boolean = false,
        val isText: Boolean = false,
    ) {
        private val display = rule.onAllNodes(isRoot()).onLast().fetchSemanticsNode().size.width / 2f
        private val dp = rule.density.density

        fun fits(case: Case): Boolean {
            val limit = display - case.edge * dp
            val r = if (round) min(rect.height, rect.width) / 2 else 0f
            val inside = listOf(rect.left + r, rect.right - r).all { x ->
                listOf(rect.top + r, rect.bottom - r).all { y -> hypot(x - display, y - display) + r <= limit + 1 }
            }
            // A dialog covers the clock.
            val underClock =
                case.tap == null && rect.top < CLOCK_BOTTOM * fontScale * dp && rect.left < display + CLOCK_HALF * dp &&
                    rect.right > display - CLOCK_HALF * dp
            return inside && !underClock
        }
    }

    /** One screen in one state, after a tap on [tap]; [edge] is how much of the rim something else takes, in dp. */
    private class Case(
        val name: String,
        val scrolls: Boolean = true,
        val edge: Int = 0,
        val tap: String? = null,
        val content: @Composable () -> Unit,
    )

    private object TenPastTen : TimeSource {
        @Composable
        override fun currentTime(): String = "10:10"
    }

    private companion object {
        const val SCROLL_STEPS = 24
        const val SCROLL_PART = 0.18f
        const val STILL_MS = 300L
        const val CAPITALS = 0.72f
        const val CLOCK_BOTTOM = 20
        const val CLOCK_HALF = 24

        /** Edge buttons follow the rim by their own shape; their words are checked like all others. */
        val EDGE_BUTTONS = setOf("button Now playing", "button Continue 63:11", "button Play")

        val LONGEST: Surah = TestQuran.surah(2).copy(number = 63, nameEnglish = "Al-Munaafiqoon")
        const val AYAH = "رَبَّنَآ ءَاتِنَا مِن لَّدُنكَ رَحْمَةً وَهَيِّئْ لَنَا مِنْ أَمْرِنَا رَشَدًا"

        val PLAYING = WearNowPlayingUiState(
            surahNumber = 63,
            surahName = "Al-Munaafiqoon",
            ayah = 11,
            ayahText = AYAH,
            translation = "Our Lord, bestow on us mercy from Yourself and facilitate for us our affair",
            translator = "Saheeh International",
            isPlaying = true,
            progress = 0.45f,
            volume = 0.6f,
        )

        val REVISION = RevisionUiState(
            loaded = true,
            ayah = RevisionAyah(AyahRef(63, 11), "Al-Munaafiqoon", arabic = AYAH, before = AYAH),
            number = 12,
            count = 40,
        )

        fun revision(name: String, state: RevisionUiState) = Case(name) { RevisionScreen(state, {}, {}, {}, {}) }

        fun home(name: String, state: WearHomeUiState) = Case(name) { HomeScreen(state, {}, {}, {}, {}, {}, {}, {}) }

        fun player(name: String, state: WearNowPlayingUiState) = Case(name, scrolls = false, edge = 7) {
            NowPlayingScreen(state, {}, {}, {}, {}, {})
        }

        fun surah(name: String, state: WearSurahUiState) = Case(name) { SurahScreen(state, {}, {}, {}, {}) }

        val CASES = listOf(
            home("home", WearHomeUiState(loaded = true, downloadedCount = 114, isQueued = true)),
            home("home_continue", WearHomeUiState(loaded = true, continuePosition = "63:11")),
            home("home_new", WearHomeUiState(loaded = true)),
            home("home_loading", WearHomeUiState()),
            home("home_revise", WearHomeUiState(loaded = true, toRevise = 40)),
            revision("revise", REVISION),
            revision("revise_first", REVISION.copy(ayah = REVISION.ayah!!.copy(before = null))),
            revision("revise_shown", REVISION.copy(shown = true)),
            revision("revise_done", REVISION.copy(ayah = null, newWaiting = true)),
            revision("revise_loading", RevisionUiState()),
            Case("surahs") {
                val rows = listOf(
                    SurahRowUiModel(TestQuran.surah(2), SurahDownloadState.Downloading(123, 286)),
                    SurahRowUiModel(LONGEST, SurahDownloadState.Downloaded),
                    SurahRowUiModel(TestQuran.surah(112), SurahDownloadState.Downloaded),
                )
                SurahListScreen(WearSurahListUiState(rows = rows), {})
            },
            Case("downloaded_none") { SurahListScreen(WearSurahListUiState(downloadedOnly = true), {}) },
            Case("juz") {
                JuzScreen(WearJuzUiState((1..4).map { JuzRowUiModel(it, AyahRef(63, 11), "Al-Munaafiqoon") }), {})
            },
            surah("surah", WearSurahUiState(surah = LONGEST, mode = RecitationMode.ARABIC_BANGLA)),
            surah("surah_downloaded", WearSurahUiState(surah = LONGEST, download = SurahDownloadState.Downloaded)),
            Case("surah_remove", tap = "Downloaded") {
                SurahScreen(WearSurahUiState(LONGEST, download = SurahDownloadState.Downloaded), {}, {}, {}, {})
            },
            surah("surah_not_found", WearSurahUiState()),
            player("player", PLAYING),
            player("player_bismillah", PLAYING.copy(ayah = 0)),
            player("player_loading", PLAYING.copy(isBuffering = true)),
            player("player_offline", PLAYING.copy(error = PlaybackError.NETWORK)),
            player("player_failed", PLAYING.copy(error = PlaybackError.FAILED)),
            player("player_nothing", WearNowPlayingUiState()),
            Case("text") { TextPage(PLAYING) },
            Case("text_long") {
                TextPage(PLAYING.copy(ayahText = "$AYAH $AYAH $AYAH", translation = PLAYING.translation!!.repeat(3)))
            },
            Case("text_nothing") { TextPage(WearNowPlayingUiState()) },
            Case("options") {
                val state = WearOptionsUiState(
                    speed = PlaybackSpeed.X1_25,
                    repeat = RepeatSelection.THREE_TIMES,
                    sleepAtEndOfSurah = true,
                )
                OptionsScreen(state, {}, {}, {}, {})
            },
            Case("mode") { ModeScreen(WearModeUiState(RecitationMode.ARABIC_BANGLA), {}) },
        )
    }
}

@Config(qualifiers = "w192dp-h192dp-small-notlong-round-watch-xhdpi")
class RoundDisplay192Test : RoundDisplayTest("192")

@Config(qualifiers = "w213dp-h213dp-small-notlong-round-watch-xhdpi")
class RoundDisplay213Test : RoundDisplayTest("213")

@Config(qualifiers = "w240dp-h240dp-small-notlong-round-watch-xhdpi")
class RoundDisplay240Test : RoundDisplayTest("240")

/** The watch's largest text, on the smallest display. */
@Config(qualifiers = "w192dp-h192dp-small-notlong-round-watch-xhdpi")
class RoundDisplayLargeTextTest : RoundDisplayTest("large", fontScale = 1.24f)

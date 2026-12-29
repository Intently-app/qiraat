package dev.sadakat.qiraat.shared.app

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.navigation.NavGraph
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.sadakat.qiraat.core.domain.audio.WordTimings
import dev.sadakat.qiraat.core.domain.khatm.KhatmListening
import dev.sadakat.qiraat.core.domain.model.ArabicWords
import dev.sadakat.qiraat.core.domain.model.ReadingPrefs
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.model.TranslatedAyah
import dev.sadakat.qiraat.core.domain.model.TranslationPacks
import dev.sadakat.qiraat.core.domain.model.TranslationSource
import dev.sadakat.qiraat.core.domain.model.WordGrammar
import dev.sadakat.qiraat.core.domain.model.WordKind
import dev.sadakat.qiraat.core.domain.player.PlaybackSpeed
import dev.sadakat.qiraat.core.domain.player.QuranWord
import dev.sadakat.qiraat.core.domain.player.SleepOption
import dev.sadakat.qiraat.core.domain.player.Speaker
import dev.sadakat.qiraat.core.domain.rating.RatingMemory
import dev.sadakat.qiraat.core.domain.repository.AyahExplanation
import dev.sadakat.qiraat.core.domain.repository.SurahDownloadState
import dev.sadakat.qiraat.core.domain.repository.TafsirLanguage
import dev.sadakat.qiraat.core.domain.translation.TranslatedQuranText
import dev.sadakat.qiraat.core.testing.FakeAudioTimings
import dev.sadakat.qiraat.core.testing.FakeHadithLibrary
import dev.sadakat.qiraat.core.testing.FakeListeningHistory
import dev.sadakat.qiraat.core.testing.FakeQuranPlayer
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import dev.sadakat.qiraat.core.testing.FakeSavedPassages
import dev.sadakat.qiraat.core.testing.FakeSpeakers
import dev.sadakat.qiraat.core.testing.FakeSurahDownloads
import dev.sadakat.qiraat.core.testing.FakeTafsir
import dev.sadakat.qiraat.core.testing.FakeTajweedMarks
import dev.sadakat.qiraat.core.testing.FakeTranslations
import dev.sadakat.qiraat.core.testing.FakeWatchConnection
import dev.sadakat.qiraat.core.testing.FakeWordAudio
import dev.sadakat.qiraat.core.testing.FakeWordMeanings
import dev.sadakat.qiraat.core.testing.FakeWordRoots
import dev.sadakat.qiraat.core.testing.MainDispatcherRule
import dev.sadakat.qiraat.core.testing.TestQuran
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * The whole shared app over fakes, as a user walks it: onboarding, the tabs, a surah in the
 * reader with its sheets, the full player with its options, and Progress.
 */
@OptIn(ExperimentalTestApi::class)
class QiraatAppTest {

    // ViewModels and the navigation's lifecycle run on Dispatchers.Main.
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class TestGraph(onboardingDone: Boolean = true) : QiraatGraph {
        override val translations = FakeTranslations { key, surah ->
            TestQuran.ayahs(surah).map {
                TranslatedAyah(
                    "$key ${it.number}",
                    TranslationSource(checkNotNull(TranslationPacks.of(key)), "1.0.0"),
                    "[1] a note",
                )
            }
        }

        // Reduce motion stills the sky and the arches, so the UI goes idle between steps.
        override val settings = FakeQuranSettings(
            readingPrefs = ReadingPrefs(reduceMotion = true),
            onboardingDone = onboardingDone,
        )
        override val quranText = TranslatedQuranText(FakeQuranText(), translations, settings)
        override val downloads = FakeSurahDownloads()
        override val player = FakeQuranPlayer()
        override var speakers: FakeSpeakers? = null
        override var offersStories = false
        override var hadith: FakeHadithLibrary? = null
        override val wordAudio = FakeWordAudio()
        override val khatmListening = KhatmListening(player, CoroutineScope(Dispatchers.Main))
        override val history = FakeListeningHistory()
        override val savedPassages = FakeSavedPassages()
        override val timings = FakeAudioTimings()
        override val wordMeanings = FakeWordMeanings()
        override val tajweedMarks = FakeTajweedMarks()
        override val wordRoots = FakeWordRoots()
        override val tafsir = FakeTafsir()
        override val watch = FakeWatchConnection()
        override fun now(): Long = NOW
        override fun today(): Long = TODAY

        // A real background thread could hand its result to Main while the next test replaces it.
        override val background: CoroutineContext = EmptyCoroutineContext
    }

    private class TestPlatform(override val hasWatchApp: Boolean = true) : QiraatPlatform {
        override val versionName = "1.0"
        val shared = mutableListOf<String>()
        val images = mutableListOf<ByteArray>()
        var ratingRequests = 0
        var barsForNight = false
        val openings = Channel<AppOpening>(Channel.CONFLATED)
        override fun shareText(text: String) {
            shared += text
        }

        override fun keepBarsForNight(on: Boolean) {
            barsForNight = on
        }

        override fun askForRating() {
            ratingRequests++
        }

        override fun shareImage(png: ByteArray, text: String) {
            images += png
            shared += text
        }
    }

    private fun app(graph: TestGraph, platform: TestPlatform = TestPlatform(), test: ComposeUiTest.() -> Unit) =
        // A walk draws a few hundred frames of the sky on the CPU: more than runTest's default minute on CI.
        runLongDesktopComposeUiTest(width = WIDTH, height = HEIGHT, testTimeout = WALK_TIMEOUT) {
            // The sky's clock runs for as long as motion is on, so the UI is never idle on its own:
            // the test moves time forward itself after every step.
            mainClock.autoAdvance = false
            setContent {
                // A phone's layout in dp at a low density: every frame draws the sky on the CPU here.
                CompositionLocalProvider(LocalDensity provides Density(DENSITY)) {
                    Box(Modifier.drawWithContent { if (drawing) drawContent() }) {
                        QiraatApp(graph, platform, openings = platform.openings.receiveAsFlow())
                    }
                }
            }
            settle()
            test()
        }

    /**
     * `runDesktopComposeUiTest`, with [testTimeout] on both of its runTests. Compose's wrapper (1.12) hands
     * testTimeout only to its inner runTest and leaves the outer one at runTest's default minute, so a walk
     * that took longer than that on a slow CI runner failed with "After waiting for 1m, the test body did not
     * run to completion", however long [WALK_TIMEOUT] was (qiraat#48).
     */
    private fun runLongDesktopComposeUiTest(
        width: Int,
        height: Int,
        testTimeout: Duration,
        block: suspend DesktopComposeUiTest.() -> Unit,
    ) = runTest(timeout = testTimeout) {
        with(
            DesktopComposeUiTest(
                width = width,
                height = height,
                testTimeout = testTimeout,
                // Effects are queued, as on a phone. Started at once, one that needs a text for the first time waits
                // for itself: the text is loaded on the same thread, after it (qiraat#232).
                useStandardTestDispatcherForComposition = true,
            ),
        ) {
            runTest { block() }
        }
    }

    /** Whether frames are drawn: a walk needs to see only where each step ends (see [settle]). */
    private var drawing by mutableStateOf(false)

    /**
     * Lets [ms] pass, frame by frame, and draws the last one alone. Everything moves, is measured and laid out
     * as ever; painting the sky for each of the 38 frames took nine tenths of the time.
     */
    private fun ComposeUiTest.settle(ms: Long = SETTLE_MS) {
        mainClock.advanceTimeBy(ms - FRAME_MS)
        drawing = true
        mainClock.advanceTimeByFrame()
        drawing = false
    }

    /** Clicks the node and lets what it starts (navigation, a sheet, a toast) finish. */
    private fun ComposeUiTest.tap(node: SemanticsNodeInteraction) {
        node.performClick()
        settle()
    }

    /** As [tap], also where the node is scrolled out of sight. */
    private fun ComposeUiTest.press(node: SemanticsNodeInteraction) {
        node.performSemanticsAction(SemanticsActions.OnClick)
        settle()
    }

    private fun ComposeUiTest.longPress(tag: String) {
        onNodeWithTag(tag).performTouchInput { longClick() }
        settle()
    }

    /** [tag] on the page Reels is playing (the pager keeps its neighbours composed too). */
    private fun ComposeUiTest.onCurrentReel(tag: String, graph: TestGraph): SemanticsNodeInteraction {
        val playing = graph.player.playPassageCalls.last()
        val page = "reel_${playing.surah}:${playing.fromAyah}-${playing.toAyah}"
        return onNode(hasTestTag(tag) and hasAnyAncestor(hasTestTag(page)))
    }

    private fun ComposeUiTest.openSurahOne() {
        tap(onNodeWithTag("tab_quran"))
        tap(onNodeWithTag("surah_1"))
        onNodeWithTag("reader").assertExists()
    }

    @Test
    fun `a new install starts in onboarding, and skipping it lands on the tabs`() {
        val graph = TestGraph(onboardingDone = false)
        app(graph) {
            onNodeWithTag("onboarding").assertExists()
            tap(onNodeWithTag("onboarding_skip"))
            onNodeWithTag("tab_bar").assertExists()
        }
        assertTrue(graph.settings.onboardingDone.value)
    }

    @Test
    fun `Reels plays a passage, saves it, shares it as a picture, and Saved lists it`() {
        val graph = TestGraph()
        val platform = TestPlatform()
        app(graph, platform) {
            tap(onNodeWithTag("tab_reels"))
            onNodeWithTag("reels").assertExists()
            // No mini player over Reels: it is its own player.
            onNodeWithTag("mini_player").assertDoesNotExist()

            tap(onCurrentReel("reels_save", graph))
            tap(onCurrentReel("reels_share", graph))
            mainClock.advanceTimeByFrame()
            settle()

            tap(onNodeWithTag("tab_you"))
            tap(onNodeWithTag("you_saved"))
            onNodeWithTag("saved").assertExists()
        }
        val passage = graph.player.playPassageCalls.first()
        assertEquals(false, passage.remember)
        val saved = graph.savedPassages.saved.value.single().passage
        assertEquals(passage.surah to passage.fromAyah, saved.surah to saved.from)
        assertTrue(platform.images.single().isNotEmpty())
        assertTrue(platform.shared.single().contains("\n(Muhiuddin Khan)\n"))
        // Leaving Reels stopped its passage (and gave the player back the user's place).
        assertTrue(graph.player.stopCalls >= 1)
    }

    @Test
    fun `from Reels, Context opens the reader and Surah the full player`() {
        val graph = TestGraph()
        app(graph) {
            tap(onNodeWithTag("tab_reels"))
            tap(onCurrentReel("reels_context", graph))
            onNodeWithTag("reader").assertExists()
            tap(onNodeWithContentDescription("Back"))
            // The reader fades out over the tabs for a moment longer than a step.
            settle()
            tap(onCurrentReel("reels_surah", graph))
            onNodeWithTag("player").assertExists()
        }
        assertTrue(graph.player.playCalls.isNotEmpty())
    }

    @Test
    fun `a prophet's story opens from Home, goes scene by scene, leads to the Quran and closes`() {
        val graph = TestGraph().apply { offersStories = true }
        val platform = TestPlatform()
        app(graph, platform) {
            onNodeWithTag("home_list").performScrollToNode(hasTestTag("story_card"))
            settle()
            tap(onNodeWithTag("story_card"))
            onNodeWithTag("story").assertExists()
            assertTrue(platform.barsForNight)
            onNodeWithTag("story_back").assertDoesNotExist()
            repeat(4) { tap(onNodeWithTag("story_next")) }
            repeat(3) { press(onNodeWithTag("story_touch")) }
            onNodeWithTag("story_touch").assertDoesNotExist()

            tap(onNodeWithTag("story_read"))
            onNodeWithTag("reader").assertExists()
            tap(onNodeWithContentDescription("Back"))
            settle()
            tap(onNodeWithContentDescription("Close the story"))
            settle()
            onNodeWithTag("tab_bar").assertExists()
        }
        assertFalse(platform.barsForNight)
        assertEquals(listOf(139, 140, 141, 142, 87), graph.player.playPassageCalls.map { it.fromAyah }.take(5))
        assertTrue(graph.player.stopCalls >= 1)
    }

    /** A page that is there can be opened by a link from another app, also when nothing in this one leads to it. */
    @Test
    fun `the stories and the hadith have no page where they aren't offered`() {
        assertEquals(listOf(false, false), pagesOfStoryAndHadith(TestGraph()))
        assertEquals(listOf(true, false), pagesOfStoryAndHadith(TestGraph().apply { offersStories = true }))
        assertEquals(listOf(false, true), pagesOfStoryAndHadith(TestGraph().apply { hadith = FakeHadithLibrary() }))
    }

    private fun pagesOfStoryAndHadith(graph: TestGraph): List<Boolean> {
        val nowhere = Navigation({ _, _ -> }, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
        lateinit var pages: NavGraph
        runDesktopComposeUiTest {
            setContent {
                val navController = rememberNavController()
                NavHost(navController, startDestination = TabsRoute) {
                    composable<TabsRoute> {}
                    hadithDestinations(graph, TestPlatform(), nowhere)
                    storyDestinations(graph, TestPlatform(), nowhere)
                }
                pages = navController.graph
            }
        }
        return listOf(pages.findNode<StoryRoute>() != null, pages.findNode<HadithRoute>() != null)
    }

    @Test
    fun `the hadith open from Home, by topic and by search, and go back the way they came`() {
        val graph = TestGraph().apply { hadith = FakeHadithLibrary() }
        app(graph) {
            onNodeWithTag("home_list").performScrollToNode(hasTestTag("hadith_card"))
            settle()
            tap(onNodeWithTag("hadith_card"))
            onNodeWithTag("hadith_today").assertExists()
            tap(onNodeWithTag("hadith_topic_5"))
            settle()
            tap(onNodeWithTag("hadith_topic_51"))
            settle()
            onNodeWithText("Narrower topic").assertExists()
            tap(onNodeWithTag("hadith_13"))
            settle()
            onNodeWithText("Meaning 13").assertExists()
            repeat(3) {
                tap(onNodeWithContentDescription("Back"))
                settle()
            }
            onNodeWithTag("hadith_today").assertExists()
        }
    }

    @Test
    fun `neither stories nor hadith are offered where they are not`() = app(TestGraph()) {
        onNodeWithTag("home_list").assertExists()
        onNodeWithTag("story_card").assertDoesNotExist()
        onNodeWithTag("hadith_card").assertDoesNotExist()
    }

    @Test
    fun `a surah opens from the Quran tab, and back returns to the tabs`() = app(TestGraph()) {
        openSurahOne()
        tap(onNodeWithContentDescription("Back"))
        onNodeWithTag("tab_bar").assertExists()
    }

    @Test
    fun `tajweed colours are turned on in the reader, which says what they mean`() {
        val graph = TestGraph()
        app(graph) {
            openSurahOne()
            tap(onNodeWithContentDescription("Text and translation"))
            onNodeWithTag("tajweed_legend_open").assertDoesNotExist()
            press(onNodeWithTag("tajweed_toggle"))
            assertTrue(graph.settings.readingPrefs.value.tajweed)
            press(onNodeWithTag("tajweed_legend_open"))
            onNodeWithText("Qalqalah", substring = true).assertExists()
        }
        assertEquals(listOf(1), graph.tajweedMarks.requested)
    }

    @Test
    fun `an ayah's explanation opens from its actions with its source, and goes on to the next`() {
        val graph = TestGraph()
        graph.tafsir.byLanguage = TafsirLanguage.entries.associateWith { language ->
            List(7) { AyahExplanation(it + 1, it + 1, "$language ${it + 1}") }
        }
        app(graph) {
            openSurahOne()
            longPress("ayah_1")
            press(onNodeWithText("What it means"))
            onNodeWithText("ENGLISH 1").assertExists()
            onNodeWithText("বাংলা").assertDoesNotExist()
            onNodeWithText("Tafsir Center for Quranic Studies", substring = true).assertExists()
            press(onNodeWithText("Next"))
            onNodeWithText("ENGLISH 2").assertExists()
        }
    }

    @Test
    fun `a word's sheet opens from its ayah, and leads to the same root elsewhere and back`() {
        val graph = TestGraph()
        val ayah = TestQuran.ayahs(1).first().arabic
        val word = ArabicWords.ranges(ayah).first().let(ayah::substring)
        graph.wordMeanings.bySurah = mapOf(1 to mapOf(1 to listOf("a meaning")))
        graph.wordRoots.bySurah =
            mapOf(1 to mapOf(1 to listOf(WordGrammar(WordKind.NOUN, root = "سمو", pattern = "افْعٌ"))))
        graph.wordRoots.byRoot = mapOf("سمو" to listOf(QuranWord(1, 1, 0), QuranWord(2, 3, 0)))
        app(graph) {
            openSurahOne()
            longPress("ayah_1")
            press(onAllNodesWithText(word, substring = true).onLast())
            onNodeWithText("س م و").assertExists()
            press(onNodeWithTag("word_place"))
            onNodeWithTag("word_sheet").assertDoesNotExist()
            onNodeWithTag("ayah_3").assertExists()
            tap(onNodeWithContentDescription("Back"))
            onNodeWithTag("ayah_1").assertExists()
            tap(onNodeWithContentDescription("Back"))
            onNodeWithTag("tab_bar").assertExists()
        }
    }

    @Test
    fun `a translation is downloaded, read, shared with its source, and removed again`() {
        val graph = TestGraph()
        val platform = TestPlatform()
        val urdu = TranslationPacks.all.first()
        app(graph, platform) {
            tap(onNodeWithTag("tab_you"))
            press(onNodeWithTag("you_translation"))
            press(onAllNodesWithText(urdu.name, substring = true).onLast())
            assertNull("read once it is here", graph.settings.translation.value)
            graph.translations.finish(urdu)
            settle()
            assertEquals(urdu.key, graph.settings.translation.value)
            press(onAllNodesWithText("As recited", substring = true).onLast())
            assertNull(graph.settings.translation.value)
            press(onAllNodesWithText(urdu.name, substring = true).onLast())
        }
        app(graph, platform) {
            openSurahOne()
            onNodeWithText("${urdu.key} 2").assertExists()
            longPress("ayah_2")
            onNodeWithText("[1] a note").assertExists()
            tap(onNodeWithText("Share"))
            assertTrue(platform.shared.single().contains("${urdu.key} 2\n(Muhammad Junagarhi, QuranEnc.com, 1.0.0)"))
        }
        assertEquals(1, graph.translations.updateChecks)
    }

    @Test
    fun `a chosen translation that isn't here leaves the built-in one its name, and is read as soon as it is`() {
        val graph = TestGraph()
        val platform = TestPlatform()
        val urdu = TranslationPacks.all.first()
        // As after a restore: the settings came back, the downloads didn't.
        graph.settings.translation.value = urdu.key
        app(graph, platform) {
            openSurahOne()
            longPress("ayah_2")
            tap(onNodeWithText("Share"))
            assertTrue(platform.shared.single().contains("\n(Muhiuddin Khan)\n"))
            graph.translations.finish(urdu)
            settle()
            onNodeWithText("${urdu.key} 2").assertExists()
            onNodeWithText("Muhammad Junagarhi, QuranEnc.com, 1.0.0").assertExists()
        }
    }

    @Test
    fun `the recitation moves to a speaker from the player, and back`() {
        val graph = TestGraph()
        val speakers = FakeSpeakers(listOf(Speaker("k", "Kitchen")))
        graph.speakers = speakers
        app(graph) {
            openSurahOne()
            tap(onNodeWithTag("ayah_1"))
            tap(onNodeWithTag("mini_player"))
            tap(onNodeWithContentDescription("Play on a speaker or TV"))
            assertTrue("looks while the list is open", speakers.looking)
            tap(onNodeWithText("Kitchen"))
            settle()
            assertFalse(speakers.looking)
            onNodeWithText("Connecting to Kitchen…").assertExists()
            speakers.answer()
            settle()
            onNodeWithText("On Kitchen").assertExists()
            tap(onNodeWithContentDescription("Play on a speaker or TV"))
            tap(onNodeWithText("This phone"))
            settle()
            onNodeWithText("On Kitchen").assertDoesNotExist()
        }
    }

    @Test
    fun `a memorising plan is made on Home, and its first ayah marked`() {
        val graph = TestGraph()
        app(graph) {
            onNodeWithTag("home_list").performScrollToNode(hasTestTag("hifz_offer"))
            tap(onNodeWithTag("hifz_offer"))
            tap(onNodeWithTag("hifz_save"))
            settle()
            onNodeWithTag("home_list").performScrollToNode(hasTestTag("hifz_card"))
            tap(onNodeWithTag("hifz_card"))
            onNodeWithTag("hifz_session").assertExists()
            tap(onNodeWithTag("hifz_hide"))
            onNodeWithTag("hifz_ayah").assertDoesNotExist()
            tap(onNodeWithTag("hifz_show"))
            onNodeWithTag("hifz_ayah").assertExists()
            tap(onNodeWithTag("hifz_solid"))
            tap(onNodeWithContentDescription("Close"))
            settle()
            onNodeWithTag("tab_bar").assertExists()
        }
        // An-Nas first, heard five times, on the side.
        assertEquals(114, graph.player.playPassageCalls.first().surah)
        assertEquals(5, graph.player.playPassageCalls.first().times)
        assertEquals(1, graph.settings.hifzPlan.value!!.records.size)
        assertTrue(graph.player.restoreCalls >= 1)
    }

    @Test
    fun `the reader turns to the next surah with the recitation, and back still returns to the tabs`() {
        val graph = TestGraph()
        app(graph) {
            openSurahOne()
            tap(onNodeWithTag("ayah_1"))
            onAllNodesWithText("Al-Faatiha").onLast().assertExists()
            graph.player.playOn()
            settle()
            settle()
            onNodeWithText("Al-Faatiha").assertDoesNotExist()
            // By its meaning: the bar that plays shows "Al-Baqara" as well.
            onNodeWithText("The Cow", substring = true).assertExists()
            onNodeWithTag("turn_to_reciting").assertDoesNotExist()
            tap(onNodeWithContentDescription("Back"))
            settle()
            onNodeWithTag("reader").assertDoesNotExist()
            onNodeWithTag("tab_bar").assertExists()
        }
    }

    @Test
    fun `scrolled away, the reader stays and offers the surah being recited`() {
        val graph = TestGraph()
        app(graph) {
            openSurahOne()
            tap(onNodeWithTag("ayah_1"))
            onNodeWithTag("ayah_list").performTouchInput { swipeUp() }
            settle()
            graph.player.playOn()
            settle()
            onNodeWithTag("ayah_list").assertExists()
            onNodeWithText("Now reciting Al-Baqara").assertExists()
            tap(onNodeWithTag("turn_to_reciting"))
            settle()
            onNodeWithTag("turn_to_reciting").assertDoesNotExist()
            onNodeWithTag("reader").assertExists()
        }
    }

    @Test
    fun `scrolled away, the reader still stays after a visit to the full player`() {
        val graph = TestGraph()
        app(graph) {
            openSurahOne()
            tap(onNodeWithTag("ayah_1"))
            onNodeWithTag("ayah_list").performTouchInput { swipeUp() }
            settle()
            graph.player.playOn()
            settle()
            tap(onNodeWithTag("mini_player"))
            settle()
            tap(onNodeWithContentDescription("Close player"))
            settle()
            onNodeWithText("Now reciting Al-Baqara").assertExists()
        }
    }

    @Test
    fun `the reader downloads the surah and sends it to the watch`() {
        val graph = TestGraph()
        app(graph) {
            openSurahOne()
            tap(onNodeWithTag("reader_offline"))
            tap(onNodeWithContentDescription("More options"))
            tap(onNodeWithText("Send to watch"))
        }
        assertEquals(1, graph.downloads.downloadRequests.size)
        assertEquals(1, graph.watch.sentSurahs.single().first)
    }

    @Test
    fun `with no watch app (iOS), the reader offers no More options and About names no other platform`() =
        app(TestGraph(), TestPlatform(hasWatchApp = false)) {
            openSurahOne()
            onNodeWithTag("reader").assertExists()
            onNodeWithContentDescription("More options").assertDoesNotExist()
            tap(onNodeWithContentDescription("Back"))
            tap(onNodeWithTag("tab_you"))
            // The row sits below the fold: its click action needs no scroll (which waits on the paused clock).
            onAllNodesWithText("About Qira'at").onLast().performSemanticsAction(SemanticsActions.OnClick)
            settle()
            onNodeWithTag("about").assertExists()
            onNode(hasText("Wear OS", substring = true)).assertDoesNotExist()
            onNode(hasText("Android", substring = true)).assertDoesNotExist()
            onNode(hasText("Google", substring = true)).assertDoesNotExist()
        }

    @Test
    fun `a downloaded surah asks before it is removed`() {
        val graph = TestGraph()
        Track.entries.forEach { graph.downloads.setState(1, it, SurahDownloadState.Downloaded) }
        app(graph) {
            openSurahOne()
            tap(onNodeWithTag("reader_offline"))
            tap(onNodeWithText("Remove"))
        }
        assertEquals(1, graph.downloads.removeRequests.single().first)
    }

    @Test
    fun `a long-pressed ayah offers copy, share and play from here`() {
        val graph = TestGraph()
        val platform = TestPlatform()
        app(graph, platform) {
            openSurahOne()
            longPress("ayah_1")
            tap(onNodeWithText("Copy"))
            onNodeWithText("Ayah copied").assertExists()
            longPress("ayah_1")
            tap(onNodeWithText("Share"))
            longPress("ayah_1")
            tap(onNodeWithText("Play from here"))
        }
        assertTrue(platform.shared.single().lines().last().startsWith("https://qiraat.liveintently.app/surah/1-"))
        assertEquals(1, graph.player.playCalls.single().fromAyah)
    }

    @Test
    fun `the reader names who the built-in translation is by, and nobody where none is shown`() {
        val graph = TestGraph()
        app(graph) {
            openSurahOne()
            onNodeWithText("Muhiuddin Khan").assertExists()
            graph.settings.mode.value = RecitationMode.ARABIC_ONLY // It shows the English.
            settle()
            onNodeWithText("Saheeh International").assertExists()
            graph.settings.readingPrefs.value = graph.settings.readingPrefs.value.copy(showTranslation = false)
            settle()
            onNodeWithText("Saheeh International").assertDoesNotExist()
        }
    }

    @Test
    fun `a tapped word is said without playing the ayah`() {
        val graph = TestGraph()
        graph.timings.words = mapOf(1 to mapOf(1 to WordTimings(intArrayOf(0, 500))))
        app(graph) {
            openSurahOne()
            val arabic = runBlocking { graph.quranText.ayahs(1) }.first().arabic
            onNode(hasText(arabic) and hasAnyAncestor(hasTestTag("ayah_1")), useUnmergedTree = true)
                // The first word is at the right edge; the short line's middle is beside its words.
                .performTouchInput { click(centerRight - Offset(WORD_IN, 0f)) }
            settle()
        }
        assertEquals(QuranWord(1, 1, 0), graph.wordAudio.sayCalls.single().word)
        assertTrue(graph.player.playCalls.isEmpty())
    }

    @Test
    fun `the reader's quick settings sheet opens from Aa`() = app(TestGraph()) {
        openSurahOne()
        tap(onNodeWithContentDescription("Text and translation"))
        onNodeWithText("Word by word").assertExists()
    }

    @Test
    fun `the mini player opens the full player, whose options change the recitation`() {
        val graph = TestGraph()
        app(graph) {
            openSurahOne()
            tap(onNodeWithTag("ayah_1"))
            tap(onNodeWithTag("mini_player"))
            onNodeWithTag("player").assertExists()

            tap(onNodeWithTag("player_speed"))
            tap(onNodeWithText("1.5×"))
            tap(onNodeWithTag("player_sleep"))
            tap(onNodeWithText("End of surah"))
            tap(onNodeWithTag("player_mode"))
            onNodeWithText("Arabic + English").assertExists()
        }
        assertEquals(PlaybackSpeed.X1_5, graph.player.speed)
        assertEquals(SleepOption.EndOfSurah, graph.player.sleepOption)
    }

    @Test
    fun `stopping from the player's menu closes it`() {
        val graph = TestGraph()
        app(graph) {
            openSurahOne()
            tap(onNodeWithTag("ayah_1"))
            tap(onNodeWithTag("mini_player"))
            // The reader stays composed under the player, with its own "More options".
            tap(onNode(hasContentDescription("More options") and hasAnyAncestor(hasTestTag("player"))))
            tap(onNodeWithText("Stop playback"))
            onNodeWithTag("player").assertDoesNotExist()
        }
        assertEquals(null, graph.player.nowPlaying.value)
    }

    @Test
    fun `a Khatm is planned from Home, played, and ended`() {
        val graph = TestGraph()
        app(graph) {
            tap(onNodeWithTag("khatm_offer"))
            tap(onNodeWithText("Surahs"))
            onNodeWithText("Choose the surahs to hear").assertExists()
            tap(onNodeWithTag("khatm_surah_1"))
            tap(onNodeWithText("7"))
            tap(onNodeWithTag("khatm_save"))
            onNodeWithTag("khatm_card").assertExists()

            tap(onNodeWithContentDescription("Play today’s portion"))
            assertEquals(1, graph.player.playPassageCalls.single().surah)

            tap(onNodeWithTag("khatm_card"))
            tap(onNodeWithText("End this plan"))
            tap(onNodeWithText("End it"))
            onNodeWithTag("khatm_offer").assertExists()
        }
    }

    @Test
    fun `finishing a surah on the third day of use asks for a rating`() {
        val graph = TestGraph()
        val platform = TestPlatform()
        graph.settings.ratingMemory.value = RatingMemory(daysUsed = 2, lastDayAtMs = 0)
        app(graph, platform) {
            openSurahOne()
            tap(onNodeWithTag("ayah_1"))
            assertEquals(0, platform.ratingRequests)

            graph.player.finishPassage(lastAyah = 7)
            settle(RatingPrompt.REST_MS + SETTLE_MS)
        }
        assertEquals(1, platform.ratingRequests)
    }

    @Test
    fun `a widget opens its place over the tabs, whatever was open`() {
        val platform = TestPlatform()
        platform.openings.trySend(AppOpening.Reader(surah = 1, ayah = 3))
        app(TestGraph(), platform) {
            onNodeWithTag("reader").assertExists()

            platform.openings.trySend(AppOpening.Progress)
            settle()
            onNodeWithTag("progress_list").assertExists()

            platform.openings.trySend(AppOpening.Home)
            settle()
            onNodeWithTag("progress_list").assertDoesNotExist()
            onNodeWithTag("reader").assertDoesNotExist()
        }
    }

    @Test
    fun `a link into the surah the player holds opens at its own ayah, and the chip leads back`() {
        val graph = TestGraph()
        graph.player.play(2, fromAyah = 10, mode = RecitationMode.ARABIC_ONLY)
        graph.player.togglePlayPause()
        val platform = TestPlatform()
        platform.openings.trySend(AppOpening.Reader(surah = 2, ayah = 50))
        app(graph, platform) {
            settle()
            onNodeWithTag("ayah_50").assertIsDisplayed()

            tap(onNodeWithTag("jump_to_reciting"))
            settle()
            onNodeWithTag("ayah_10").assertIsDisplayed()
        }
    }

    @Test
    fun `You opens Progress`() = app(TestGraph()) {
        tap(onNodeWithTag("tab_you"))
        tap(onNodeWithTag("you_progress"))
        onNodeWithTag("progress_list").assertExists()
        tap(onNodeWithContentDescription("Back"))
        onNodeWithTag("you").assertExists()
    }

    private companion object {
        const val DENSITY = 0.5f
        const val WIDTH = (412 * DENSITY).toInt()
        const val HEIGHT = (892 * DENSITY).toInt()
        const val NOW = 1_700_000_000_000L
        const val TODAY = 19_675L

        /** Into the first word from the right edge, in px. */
        const val WORD_IN = 6f
        const val SETTLE_MS = 600L
        const val FRAME_MS = 16L
        val WALK_TIMEOUT = 5.minutes
    }
}

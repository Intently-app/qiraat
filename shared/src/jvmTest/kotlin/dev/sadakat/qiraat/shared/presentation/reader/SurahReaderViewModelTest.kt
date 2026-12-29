package dev.sadakat.qiraat.shared.presentation.reader

import app.cash.turbine.test
import dev.sadakat.qiraat.core.domain.audio.WordTimings
import dev.sadakat.qiraat.core.domain.model.ArabicWords
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.BanglaVoice
import dev.sadakat.qiraat.core.domain.model.ReadingPrefs
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.TajweedMark
import dev.sadakat.qiraat.core.domain.model.TajweedRule
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.model.Voices
import dev.sadakat.qiraat.core.domain.model.WordByWord
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.QuranWord
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.repository.SurahDownloadState
import dev.sadakat.qiraat.core.testing.FakeAudioTimings
import dev.sadakat.qiraat.core.testing.FakeListeningHistory
import dev.sadakat.qiraat.core.testing.FakeQuranPlayer
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import dev.sadakat.qiraat.core.testing.FakeSurahDownloads
import dev.sadakat.qiraat.core.testing.FakeTajweedMarks
import dev.sadakat.qiraat.core.testing.FakeWatchConnection
import dev.sadakat.qiraat.core.testing.FakeWordAudio
import dev.sadakat.qiraat.core.testing.FakeWordMeanings
import dev.sadakat.qiraat.core.testing.MainDispatcherRule
import dev.sadakat.qiraat.core.testing.TestQuran
import dev.sadakat.qiraat.core.testing.awaitWhere
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SurahReaderViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val quranText = FakeQuranText()
    private val settings = FakeQuranSettings()
    private val downloads = FakeSurahDownloads()
    private val player = FakeQuranPlayer()
    private val timings =
        FakeAudioTimings(words = mapOf(2 to mapOf(7 to WordTimings(intArrayOf(0, 900, 1_000, 1_800)))))
    private val wordAudio = FakeWordAudio()
    private val watch = FakeWatchConnection()
    private val history = FakeListeningHistory()
    private val marks = mapOf(1 to listOf(TajweedMark(0, 2, TajweedRule.MADD_6)))
    private val tajweed = FakeTajweedMarks(mapOf(2 to marks))
    private val wordMeanings = FakeWordMeanings(bySurah = mapOf(2 to mapOf(1 to listOf("alif lam mim"))))

    private fun viewModel(surah: Int = 2, ayah: Int = 0) = SurahReaderViewModel(
        surah,
        ayah,
        quranText,
        settings,
        downloads,
        player,
        watch,
        history,
        wordMeanings,
        tajweed,
        timings,
        wordAudio,
    )

    @Test
    fun `tajweed colours come with their setting, in the page and in an ayah's sheet`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            assertEquals(emptyMap<Int, List<TajweedMark>>(), awaitWhere { it.surah != null }.tajweed)
            assertTrue(tajweed.requested.isEmpty())
            settings.updateReadingPrefs { it.copy(tajweed = true) }
            assertEquals(marks, awaitWhere { it.tajweed.isNotEmpty() }.tajweed)
            viewModel.showAyahActions(1)
            assertEquals(marks[1], awaitWhere { it.ayahActions != null }.ayahActions?.tajweed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `loads the surah and its ayahs`() = runTest {
        viewModel().uiState.test {
            val state = awaitWhere { it.surah != null }
            assertEquals("Al-Baqara", state.surah?.nameEnglish)
            assertEquals(286, state.ayahs.size)
            assertFalse(state.loadFailed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `keeps the ayah to scroll to from the navigation argument`() = runTest {
        viewModel(ayah = 255).uiState.test {
            assertEquals(255, awaitWhere { it.surah != null }.initialAyah)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `opened at an ayah, it stays there while the player holds another, until something here plays`() = runTest {
        player.nowPlaying.value = NowPlaying(2, 10, Track.ARABIC, RecitationMode.ARABIC_BANGLA, false, false)
        val viewModel = viewModel(ayah = 255)
        viewModel.uiState.test {
            val opened = awaitWhere { it.playingAyah == 10 }
            assertEquals(255, opened.openedAyah)

            viewModel.playAyah(256)
            assertNull(awaitWhere { it.playingAyah == 256 && it.openedAyah == null }.openedAyah)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `opened at the ayah the player holds, or sent back to it, it follows the recitation`() = runTest {
        player.nowPlaying.value = NowPlaying(2, 10, Track.ARABIC, RecitationMode.ARABIC_BANGLA, false, false)
        viewModel(ayah = 10).uiState.test {
            assertNull(awaitWhere { it.playingAyah == 10 && it.openedAyah == null }.openedAyah)
            cancelAndIgnoreRemainingEvents()
        }
        val elsewhere = viewModel(ayah = 255)
        elsewhere.followRecitation()
        elsewhere.uiState.test {
            assertNull(awaitWhere { it.playingAyah == 10 }.openedAyah)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `it goes along as the recitation plays on from this surah, however far, until another is chosen`() = runTest {
        player.play(2, 286, RecitationMode.ARABIC_ONLY)
        viewModel().uiState.test {
            assertNull(awaitWhere { it.surah != null && it.playingAyah == 286 }.recitingOn)
            player.playOn()
            assertEquals(3, awaitWhere { it.recitingOn != null }.recitingOn?.number)
            player.playOn()
            assertEquals(4, awaitWhere { it.recitingOn?.number != 3 }.recitingOn?.number)
            player.play(18, 1, RecitationMode.ARABIC_ONLY)
            assertNull(awaitWhere { it.recitingOn?.number != 4 }.recitingOn)
            // From there on it is another recitation's way.
            player.playOn()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `it stays when a surah that isn't this one plays on`() = runTest {
        player.play(18, 110, RecitationMode.ARABIC_ONLY)
        viewModel().uiState.test {
            awaitWhere { it.surah != null }
            player.playOn()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `highlights the playing ayah only while this surah plays`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            assertNull(awaitWhere { it.surah != null }.playingAyah)

            player.nowPlaying.value = NowPlaying(2, 5, Track.ARABIC, RecitationMode.ARABIC_BANGLA, true, false)
            assertEquals(5, awaitWhere { it.playingAyah != null }.playingAyah)

            player.nowPlaying.value = NowPlaying(3, 1, Track.ARABIC, RecitationMode.ARABIC_BANGLA, true, false)
            assertNull(awaitWhere { it.playingAyah == null && it.surah?.number == 2 }.playingAyah)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `reading prefs reach the reader state`() = runTest {
        settings.readingPrefs.value = ReadingPrefs(showTranslation = false, followAlong = false)
        viewModel().uiState.test {
            val state = awaitWhere { it.surah != null }
            assertFalse(state.showTranslation)
            assertFalse(state.followAlong)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `translations are shown and the list follows along by default`() = runTest {
        viewModel().uiState.test {
            val state = awaitWhere { it.surah != null }
            assertTrue(state.showTranslation)
            assertTrue(state.followAlong)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `tapping an ayah plays it in the current mode`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.surah != null }
            viewModel.playAyah(7)
            assertEquals(listOf(FakeQuranPlayer.PlayCall(2, 7, RecitationMode.ARABIC_BANGLA)), player.playCalls)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `playing the surah starts from the basmala when there is one`() = runTest {
        val viewModel = viewModel(surah = 2)
        viewModel.uiState.test {
            awaitWhere { it.surah != null }
            viewModel.playSurah()
            assertEquals(listOf(FakeQuranPlayer.PlayCall(2, 0, RecitationMode.ARABIC_BANGLA)), player.playCalls)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `playing the surah starts from verse 1 when there is no basmala prefix`() = runTest {
        val viewModel = viewModel(surah = 9)
        viewModel.uiState.test {
            awaitWhere { it.surah != null }
            viewModel.playSurah()
            assertEquals(listOf(FakeQuranPlayer.PlayCall(9, 1, RecitationMode.ARABIC_BANGLA)), player.playCalls)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `changing mode persists it and restarts this surah at the current ayah`() = runTest {
        player.nowPlaying.value = NowPlaying(2, 10, Track.ARABIC, RecitationMode.ARABIC_ONLY, true, false)
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.surah != null }
            viewModel.setMode(RecitationMode.ARABIC_ENGLISH)
            awaitWhere { it.mode == RecitationMode.ARABIC_ENGLISH }
            assertEquals(RecitationMode.ARABIC_ENGLISH, settings.mode.value)
            assertEquals(listOf(FakeQuranPlayer.PlayCall(2, 10, RecitationMode.ARABIC_ENGLISH)), player.playCalls)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `changing mode does not restart playback of another surah`() = runTest {
        player.nowPlaying.value = NowPlaying(3, 10, Track.ARABIC, RecitationMode.ARABIC_ONLY, true, false)
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.surah != null }
            viewModel.setMode(RecitationMode.ARABIC_ENGLISH)
            awaitWhere { it.mode == RecitationMode.ARABIC_ENGLISH }
            assertTrue(player.playCalls.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `download and remove use the current mode tracks`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.surah != null }
            viewModel.download()
            viewModel.remove()
            assertEquals(
                listOf(2 to RecitationMode.ARABIC_BANGLA.tracks(Voices())),
                downloads.downloadRequests,
            )
            assertEquals(
                listOf(2 to RecitationMode.ARABIC_BANGLA.tracks(Voices())),
                downloads.removeRequests,
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `download and remove use the stored voice's tracks`() = runTest {
        settings.banglaVoice.value = BanglaVoice.SAYED_ISMAT_TOHA
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.surah != null }

            viewModel.download()
            viewModel.remove()

            val tracks = RecitationMode.ARABIC_BANGLA.tracks(Voices(bangla = BanglaVoice.SAYED_ISMAT_TOHA))
            assertEquals(listOf(2 to tracks), downloads.downloadRequests)
            assertEquals(listOf(2 to tracks), downloads.removeRequests)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `download state reflects the current mode tracks`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            assertEquals(SurahDownloadState.NotDownloaded, awaitWhere { it.surah != null }.downloadState)
            downloads.setState(2, Track.ARABIC, SurahDownloadState.Downloading(1, 7))
            assertTrue(
                awaitWhere {
                    it.downloadState is SurahDownloadState.Downloading
                }.downloadState is SurahDownloadState.Downloading,
            )
            downloads.setState(2, Track.ARABIC, SurahDownloadState.Downloaded)
            downloads.setState(2, Track.BANGLA, SurahDownloadState.Downloaded)
            assertEquals(
                SurahDownloadState.Downloaded,
                awaitWhere {
                    it.downloadState is SurahDownloadState.Downloaded
                }.downloadState,
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `send to watch reports how many watches took the request`() = runTest {
        watch.sendResult = Result.success(2)
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.surah != null }
            viewModel.sendToWatch()
            assertEquals(ReaderMessage.SentToWatch(2), awaitWhere { it.message != null }.message)
            assertEquals(listOf(2 to RecitationMode.ARABIC_BANGLA.tracks(Voices())), watch.sentSurahs)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `send to watch fails without a reachable watch`() = runTest {
        watch.reachable = false
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.surah != null }
            viewModel.sendToWatch()
            assertEquals(ReaderMessage.NoWatch, awaitWhere { it.message != null }.message)
            assertTrue(watch.sentSurahs.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `consuming the message clears it`() = runTest {
        watch.reachable = false
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.surah != null }
            viewModel.sendToWatch()
            awaitWhere { it.message != null }
            viewModel.consumeMessage()
            assertNull(awaitWhere { it.message == null }.message)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a failing text source shows the error state`() = runTest {
        quranText.failure = IllegalStateException("disk on fire")
        viewModel().uiState.test {
            assertTrue(awaitWhere { it.loadFailed }.loadFailed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `retry reloads the surah after a failure`() = runTest {
        quranText.failure = IllegalStateException("disk on fire")
        val viewModel = viewModel()
        viewModel.uiState.test {
            assertTrue(awaitWhere { it.loadFailed }.loadFailed)

            quranText.failure = null
            viewModel.retry()

            val state = awaitWhere { it.surah != null && !it.loadFailed }
            assertEquals("Al-Baqara", state.surah?.nameEnglish)
            assertEquals(286, state.ayahs.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a tapped word is said alone, over a paused recitation`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            assertEquals(setOf(7), awaitWhere { it.sayableAyahs.isNotEmpty() }.sayableAyahs)
            player.play(2, fromAyah = 3, mode = RecitationMode.ARABIC_ONLY)

            viewModel.sayWord(ayah = 7, word = 1)

            assertEquals(QuranWord(2, 7, 1), awaitWhere { it.saying != null }.saying)
            assertEquals(listOf(FakeWordAudio.SayCall(QuranWord(2, 7, 1), "ar/14", 1_000L..1_800L)), wordAudio.sayCalls)
            // The recitation keeps its place: it was not sent to the word's ayah.
            assertEquals(3, player.nowPlaying.value?.ayah)
            assertEquals(false, player.nowPlaying.value?.isPlaying)
            assertEquals(1, player.playCalls.size)

            wordAudio.finish()
            awaitWhere { it.saying == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a word is said by the reciter the mode plays`() = runTest {
        settings.setBanglaVoice(BanglaVoice.SAYED_ISMAT_TOHA)
        timings.wordsByReciter =
            mapOf(Track.ARABIC_BASIT_MUJAWWAD to mapOf(2 to mapOf(7 to WordTimings(intArrayOf(0, 3_000)))))
        val viewModel = viewModel()

        viewModel.sayWord(ayah = 7, word = 0)

        assertEquals("${Track.ARABIC_BASIT_MUJAWWAD.code}/14", wordAudio.sayCalls.single().fileId)
        assertEquals(0L..3_000L, wordAudio.sayCalls.single().spanMs)
    }

    @Test
    fun `a word without a time is not said, and playback goes on`() = runTest {
        val viewModel = viewModel()
        player.play(2, fromAyah = 3, mode = RecitationMode.ARABIC_ONLY)

        viewModel.sayWord(ayah = 8, word = 0)
        viewModel.sayWord(ayah = 7, word = 2)

        assertTrue(wordAudio.sayCalls.isEmpty())
        assertEquals(true, player.nowPlaying.value?.isPlaying)
    }

    @Test
    fun `the recitation starting again ends the word`() = runTest {
        val viewModel = viewModel()
        viewModel.sayWord(ayah = 7, word = 0)
        assertEquals(QuranWord(2, 7, 0), wordAudio.saying.value)

        player.play(2, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)

        assertEquals(null, wordAudio.saying.value)
    }

    @Test
    fun `repeating an ayah uses the current mode`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.surah != null }

            viewModel.repeatAyah(ayah = 7)
            assertEquals(
                listOf(FakeQuranPlayer.RepeatAyahCall(2, 7, RecitationMode.ARABIC_BANGLA, times = null)),
                player.repeatAyahCalls,
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the ayah actions show the ayah, its translation and each word with its meaning`() = runTest {
        wordMeanings.byLanguage = mapOf(
            WordByWord.ENGLISH to mapOf(2 to mapOf(1 to listOf("an ayah", "two one"))),
        )
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.surah != null }

            viewModel.showAyahActions(1)

            val actions = awaitWhere { it.ayahActions?.words?.all { w -> w.meaning != null } == true }.ayahActions!!
            assertEquals(1, actions.ayah)
            assertEquals(TestQuran.ayahs(2)[0].arabic, actions.arabic)
            assertEquals(TestQuran.ayahs(2)[0].bangla, actions.translation) // the mode's translation
            assertEquals("Muhiuddin Khan", actions.credit)
            // English while word by word is off
            assertEquals(listOf("an ayah", "two one"), actions.words.map { it.meaning })
            assertEquals(2 to WordByWord.ENGLISH, wordMeanings.requested.last())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the glossary follows the word-by-word language once one is picked`() = runTest {
        wordMeanings.byLanguage = mapOf(
            WordByWord.BANGLA to mapOf(2 to mapOf(1 to listOf("একটি আয়াত", "দুই এক"))),
        )
        settings.readingPrefs.value = ReadingPrefs(wordByWord = WordByWord.BANGLA)
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.wordMeanings.isNotEmpty() }

            viewModel.showAyahActions(1)

            val actions = awaitWhere { it.ayahActions?.words?.any { w -> w.meaning != null } == true }.ayahActions!!
            assertEquals(listOf("একটি আয়াত", "দুই এক"), actions.words.map { it.meaning })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `no meanings are requested while the actions are closed`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.surah != null }
            val before = wordMeanings.requested.size // the reader's own word-by-word flow may have asked

            viewModel.showAyahActions(1)
            awaitWhere { it.ayahActions?.words?.first()?.meaning != null }
            assertEquals(before + 1, wordMeanings.requested.size) // the glossary's own, once

            viewModel.dismissAyahActions()
            assertNull(awaitWhere { it.ayahActions == null }.ayahActions)
            assertEquals(before + 1, wordMeanings.requested.size) // closed again: nothing more requested
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the words are listed without meanings when none are known`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.surah != null }

            viewModel.showAyahActions(3) // no meanings for ayah 3

            val actions = awaitWhere { it.ayahActions?.ayah == 3 }.ayahActions!!
            assertEquals(TestQuran.ayahs(2)[2].arabic, actions.arabic)
            assertEquals(
                ArabicWords.ranges(actions.arabic).map {
                    actions.arabic.substring(it)
                },
                actions.words.map { it.arabic },
            )
            assertTrue(actions.words.all { it.meaning == null })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `shows how often each ayah was heard, and the surah's progress`() = runTest {
        history.recordHeard(AyahRef(2, 1), atMs = 10)
        history.recordHeard(AyahRef(2, 1), atMs = 20)
        history.recordHeard(AyahRef(2, 3), atMs = 30)

        viewModel().uiState.test {
            val state = awaitWhere { it.surah != null && it.heard.isNotEmpty() }
            assertEquals(listOf(2, 0, 1), state.heard.take(3))
            assertEquals(286, state.heard.size)
            assertEquals(2, state.listening?.ayahsHeard)
            assertEquals(3, state.listening?.totalListens)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `no listening summary before anything is heard`() = runTest {
        viewModel().uiState.test {
            val state = awaitWhere { it.surah != null }
            assertNull(state.listening)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the pointer follows this surah's recitation only`() = runTest {
        val viewModel = viewModel()
        viewModel.pointer.test {
            assertEquals(WordPointer.Off, awaitItem())
            player.pointer.value = WordPointer.Reciting(1)
            player.nowPlaying.value =
                NowPlaying(2, 5, Track.ARABIC, RecitationMode.ARABIC_ONLY, isPlaying = true, isBuffering = false)
            assertEquals(WordPointer.Reciting(1), expectMostRecentItem())
            player.nowPlaying.value =
                NowPlaying(3, 5, Track.ARABIC, RecitationMode.ARABIC_ONLY, isPlaying = true, isBuffering = false)
            assertEquals(WordPointer.Off, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `word meanings are loaded in the picked language only while word by word is on`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            assertEquals(emptyMap<Int, List<String>>(), awaitWhere { it.surah != null }.wordMeanings)

            settings.readingPrefs.value = ReadingPrefs(wordByWord = WordByWord.BANGLA)
            assertEquals(listOf("alif lam mim"), awaitWhere { it.wordMeanings.isNotEmpty() }.wordMeanings[1])
            assertEquals(2 to WordByWord.BANGLA, wordMeanings.requested.last())

            settings.readingPrefs.value = ReadingPrefs(wordByWord = WordByWord.OFF)
            assertTrue(awaitWhere { it.wordMeanings.isEmpty() }.wordMeanings.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }
}

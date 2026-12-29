package dev.sadakat.qiraat.shared.presentation.reels

import app.cash.turbine.test
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.player.RepeatSetting
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.reels.ReelPassages
import dev.sadakat.qiraat.core.domain.reels.ReelQueue
import dev.sadakat.qiraat.core.domain.reels.ReelsPrefs
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.testing.FakeListeningHistory
import dev.sadakat.qiraat.core.testing.FakeQuranPlayer
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import dev.sadakat.qiraat.core.testing.FakeSavedPassages
import dev.sadakat.qiraat.core.testing.FakeWordMeanings
import dev.sadakat.qiraat.core.testing.MainDispatcherRule
import dev.sadakat.qiraat.core.testing.awaitWhere
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class) // runCurrent: let the feed's coroutines settle between gestures.
class ReelsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val player = FakeQuranPlayer()
    private val settings = FakeQuranSettings(mode = RecitationMode.ARABIC_ENGLISH)
    private val history = FakeListeningHistory()
    private val saved = FakeSavedPassages()
    private val passages = ReelPassages.all

    private fun viewModel(settings: QuranSettings = this.settings) = ReelsViewModel(
        player = player,
        quranText = FakeQuranText(),
        settings = settings,
        history = history,
        savedPassages = saved,
        wordMeanings = FakeWordMeanings(),
        now = { NOW },
        random = Random(1),
    )

    /** A stored round that starts with Al-Fatiha's opening, then 2:1-5, then the rest in order. */
    private fun storeOrderedRound(position: Int = 0) {
        settings.reelQueue.value = ReelQueue(passages.indices.toList(), position = position)
    }

    @Test
    fun `a first visit shuffles a round, stores it, and plays the first passage once shown`() = runTest {
        val viewModel = viewModel()
        runCurrent()
        val stored = requireNotNull(settings.reelQueue.value)
        assertEquals(passages.size, stored.order.size)
        assertTrue(player.playPassageCalls.isEmpty()) // not on screen yet

        viewModel.onShown()
        runCurrent()

        val first = passages[stored.order[0]]
        val call = player.playPassageCalls.single()
        assertEquals(
            FakeQuranPlayer.PlayPassageCall(
                first.surah,
                first.from,
                first.to,
                RecitationMode.ARABIC_ENGLISH,
                remember = false,
            ),
            call,
        )
    }

    @Test
    fun `the feed opens where the user left off`() = runTest {
        storeOrderedRound(position = 5)
        val viewModel = viewModel()
        viewModel.onShown()
        runCurrent()

        assertEquals(passages[5].id, viewModel.currentPassage()?.id)
        assertEquals(passages[5].from, player.playPassageCalls.single().fromAyah)
    }

    @Test
    fun `settling on the next page plays its passage and remembers the place`() = runTest {
        storeOrderedRound()
        val viewModel = viewModel()
        viewModel.onShown()
        runCurrent()

        viewModel.onSettled(1)
        runCurrent()

        assertEquals(passages[1].surah, player.playPassageCalls.last().surah)
        assertEquals(passages[1].from, player.playPassageCalls.last().fromAyah)
        assertEquals(1, settings.reelQueue.value?.position)
        assertTrue(settings.reelsPrefs.value.hintSeen)
    }

    @Test
    fun `the current passage's text loads with its surah`() = runTest {
        storeOrderedRound()
        val viewModel = viewModel()
        viewModel.uiState.test {
            val state = awaitWhere { (it.currentPage as? ReelPage.Passage)?.text != null }
            val text = requireNotNull((state.currentPage as ReelPage.Passage).text)
            assertEquals(1, text.surah.number)
            assertEquals(passages[0].ayahCount, text.ayahs.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `every ten passages the feed offers a pause`() = runTest {
        storeOrderedRound()
        val viewModel = viewModel()
        viewModel.uiState.test {
            val pages = awaitWhere { it.pages.size > PAUSE_AT }.pages
            assertTrue(pages.take(PAUSE_AT).all { it is ReelPage.Passage })
            assertEquals(ReelPage.Pause(reflected = 10), pages[PAUSE_AT])
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `playback is the current passage's only, and its pointer with it`() = runTest {
        storeOrderedRound()
        val viewModel = viewModel()
        viewModel.onShown()
        runCurrent()
        player.pointer.value = WordPointer.Reciting(2)

        viewModel.uiState.test {
            val playing = awaitWhere { it.playback != null }.playback!!
            assertTrue(playing.isPlaying)
            assertEquals(passages[0].from, playing.ayah)

            // Something else in the player (the user's surah, from the notification): not Reels'.
            player.play(18, fromAyah = 10, mode = RecitationMode.ARABIC_ONLY)
            assertNull(awaitWhere { it.playback == null }.playback)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a tap pauses, and at the passage's end plays it again`() = runTest {
        storeOrderedRound()
        val viewModel = viewModel()
        viewModel.onShown()
        runCurrent()

        viewModel.togglePlay()
        assertFalse(player.nowPlaying.value!!.isPlaying)

        player.finishPassage(passages[0].to)
        viewModel.togglePlay()
        runCurrent()
        assertEquals(2, player.playPassageCalls.size)
    }

    @Test
    fun `save keeps the passage, a second tap forgets it`() = runTest {
        storeOrderedRound()
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.pages.isNotEmpty() }
            viewModel.toggleSave(passages[0])
            assertTrue(awaitWhere { it.saved.isNotEmpty() }.isSaved(passages[0]))
            assertEquals(NOW, saved.saved.value.single().savedAt)

            viewModel.toggleSave(passages[0])
            awaitWhere { it.saved.isEmpty() }
            assertTrue(saved.saved.value.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `loop is remembered and set on the passage that plays`() = runTest {
        storeOrderedRound()
        val viewModel = viewModel()
        viewModel.onShown()
        runCurrent()
        viewModel.uiState.test {
            awaitWhere { it.pages.isNotEmpty() }
            viewModel.toggleLoop()
            assertTrue(awaitWhere { it.loop }.loop)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(ReelsPrefs(loop = true), settings.reelsPrefs.value)
        assertEquals(RepeatSetting.Range(passages[0].from, passages[0].to, null), player.nowPlaying.value?.repeat)

        // The next passage starts looping too.
        viewModel.onSettled(1)
        runCurrent()
        assertTrue(player.playPassageCalls.last().loop)
    }

    @Test
    fun `leaving Reels gives the player back the user's own place`() = runTest {
        storeOrderedRound()
        val viewModel = viewModel()
        viewModel.onShown()
        runCurrent()

        viewModel.onHidden()

        assertEquals(1, player.stopCalls)
        assertEquals(1, player.restoreCalls)
        assertNull(player.nowPlaying.value)
    }

    @Test
    fun `a passage still loading ends with Reels too`() = runTest {
        storeOrderedRound()
        player.isSlow = true
        val viewModel = viewModel()
        viewModel.onShown()
        runCurrent()
        assertNull(player.nowPlaying.value)

        viewModel.onHidden()

        assertEquals(1, player.stopCalls)
        assertEquals(1, player.restoreCalls)
    }

    @Test
    fun `left while it moves on, Reels leaves nothing playing`() = runTest {
        storeOrderedRound()
        val slow = SlowMode()
        val viewModel = viewModel(slow)
        viewModel.onShown()
        runCurrent()

        // The settings for the next passage are still being read: the player has the first one.
        slow.ready = CompletableDeferred()
        viewModel.onSettled(1)
        viewModel.onHidden()
        slow.ready.complete(Unit)
        runCurrent()

        assertEquals(1, player.stopCalls)
        assertEquals(1, player.restoreCalls)
        assertEquals(1, player.playPassageCalls.size)
    }

    @Test
    fun `a pause page pauses what plays`() = runTest {
        storeOrderedRound()
        val viewModel = viewModel()
        viewModel.onShown()
        runCurrent()

        viewModel.onSettled(PAUSE_AT)
        runCurrent()

        assertEquals(false, player.nowPlaying.value?.isPlaying)
        assertEquals("paused, not ended", 0, player.stopCalls)
    }

    @Test
    fun `back from a pause page the passage plays on, or again if it had ended`() = runTest {
        storeOrderedRound()
        val viewModel = viewModel()
        viewModel.onShown()
        runCurrent()
        viewModel.onSettled(PAUSE_AT - 1)
        runCurrent()

        viewModel.onSettled(PAUSE_AT)
        viewModel.onSettled(PAUSE_AT - 1)
        runCurrent()
        assertEquals(true, player.nowPlaying.value?.isPlaying)
        assertEquals("from where it was", 2, player.playPassageCalls.size)

        player.finishPassage(passages[PAUSE_AT - 1].to)
        viewModel.onSettled(PAUSE_AT)
        viewModel.onSettled(PAUSE_AT - 1)
        runCurrent()
        assertEquals("from its beginning", 3, player.playPassageCalls.size)
    }

    @Test
    fun `paused by a tap it stays paused while the page stays`() = runTest {
        storeOrderedRound()
        val viewModel = viewModel()
        viewModel.onShown()
        runCurrent()
        viewModel.togglePlay()

        viewModel.onSettled(0)
        runCurrent()
        assertEquals(false, player.nowPlaying.value?.isPlaying)
    }

    @Test
    fun `what is on its way does not begin on a pause page`() = runTest {
        storeOrderedRound()
        val slow = SlowMode()
        val viewModel = viewModel(slow)
        viewModel.onShown()
        runCurrent()

        slow.ready = CompletableDeferred()
        viewModel.onSettled(PAUSE_AT - 1)
        viewModel.onSettled(PAUSE_AT)
        slow.ready.complete(Unit)
        runCurrent()
        assertEquals("the settings came too late", 1, player.playPassageCalls.size)
        assertEquals(false, player.nowPlaying.value?.isPlaying)

        player.isSlow = true
        viewModel.onSettled(PAUSE_AT - 1)
        runCurrent()
        assertEquals(2, player.playPassageCalls.size)
        viewModel.onSettled(PAUSE_AT)
        assertEquals("the player was still loading", 1, player.stopCalls)
    }

    @Test
    fun `what was started from elsewhere while Reels showed goes on after it`() = runTest {
        storeOrderedRound()
        val viewModel = viewModel()
        viewModel.onShown()
        runCurrent()

        player.play(36, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        viewModel.onHidden()

        assertEquals(0, player.stopCalls)
        assertEquals(36, player.nowPlaying.value?.surah)
    }

    @Test
    fun `leaving before anything played leaves the player alone`() = runTest {
        player.play(18, fromAyah = 10, mode = RecitationMode.ARABIC_ONLY)
        val viewModel = viewModel()
        runCurrent()

        viewModel.onHidden()

        assertEquals(0, player.stopCalls)
        assertEquals(18, player.nowPlaying.value?.surah)
    }

    @Test
    fun `listening to the surah hands it to the player, remembered, and leaving keeps it`() = runTest {
        storeOrderedRound()
        val viewModel = viewModel()
        viewModel.onShown()
        runCurrent()

        viewModel.listenToSurah(passages[0])
        runCurrent()
        viewModel.onHidden()

        assertEquals(
            FakeQuranPlayer.PlayCall(1, passages[0].from, RecitationMode.ARABIC_ENGLISH),
            player.playCalls.last(),
        )
        assertEquals(0, player.stopCalls)
    }

    @Test
    fun `near the end of what is loaded the feed loads more, into the next round`() = runTest {
        storeOrderedRound(position = passages.size - 3)
        val viewModel = viewModel()
        viewModel.onShown()
        runCurrent()
        val before = viewModel.uiState.value.pages.size

        viewModel.onSettled(2)
        runCurrent()
        viewModel.onSettled(3)
        runCurrent()

        viewModel.uiState.test {
            assertTrue(awaitWhere { it.pages.size > before }.pages.size > before)
            cancelAndIgnoreRemainingEvents()
        }
        // The fourth passage is the next round's first: stored as round 2, at its start.
        val stored = requireNotNull(settings.reelQueue.value)
        assertEquals(2, stored.round)
        assertEquals(0, stored.position)
        assertEquals(passages.size, stored.order.size)
    }

    @Test
    fun `a pause page pauses the passage that was playing`() = runTest {
        storeOrderedRound()
        val viewModel = viewModel()
        viewModel.onShown()
        runCurrent()
        val pause = PAUSE_AT // after ten passages

        viewModel.onSettled(pause - 1)
        runCurrent()
        viewModel.onSettled(pause)
        runCurrent()

        assertFalse(player.nowPlaying.value!!.isPlaying)
        assertNull(viewModel.currentPassage())
    }

    @Test
    fun `a stored round from another table starts a fresh one`() = runTest {
        settings.reelQueue.value = ReelQueue(listOf(0, 1, 2), position = 1)
        viewModel()
        runCurrent()
        assertEquals(passages.size, settings.reelQueue.value?.order?.size)
    }

    @Test
    fun `a page off the feed is ignored`() = runTest {
        storeOrderedRound()
        val viewModel = viewModel()
        viewModel.onShown()
        runCurrent()
        viewModel.onSettled(-1)
        viewModel.onSettled(10_000)
        runCurrent()
        assertEquals(passages[0].id, viewModel.currentPassage()?.id)
    }

    /** The recitation mode takes until [ready], as on a phone that is busy. */
    private inner class SlowMode : QuranSettings by settings {
        var ready = CompletableDeferred(Unit)
        override val mode: Flow<RecitationMode> = flow {
            ready.await()
            emitAll(settings.mode)
        }
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
        const val PAUSE_AT = 10
    }
}

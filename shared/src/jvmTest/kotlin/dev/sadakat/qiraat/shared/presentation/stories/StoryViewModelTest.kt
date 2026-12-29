package dev.sadakat.qiraat.shared.presentation.stories

import dev.sadakat.qiraat.core.domain.model.ReadingPrefs
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.stories.Story
import dev.sadakat.qiraat.core.testing.FakeQuranPlayer
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import dev.sadakat.qiraat.core.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StoryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val player = FakeQuranPlayer()
    private val settings = FakeQuranSettings(mode = RecitationMode.ARABIC_BANGLA)

    private fun TestScope.open(settings: QuranSettings = this@StoryViewModelTest.settings): StoryViewModel {
        val viewModel = StoryViewModel(Story.YUNUS, player, FakeQuranText(), settings)
        viewModel.uiState.launchIn(backgroundScope)
        viewModel.onShown()
        advanceUntilIdle()
        return viewModel
    }

    private fun heard() = player.playPassageCalls.map { Triple(it.surah, it.fromAyah, it.toAyah) }

    @Test
    fun `opening the story recites its first scene, in the listener's mode and without keeping the place`() = runTest {
        val viewModel = open()
        val call = player.playPassageCalls.single()
        assertEquals(Triple(37, 139, 139), heard().single())
        assertEquals(RecitationMode.ARABIC_BANGLA, call.mode)
        assertFalse(call.remember)
        assertEquals(Track.BANGLA, viewModel.uiState.value.translation)
        assertEquals(139, viewModel.uiState.value.playback?.ayah)
    }

    @Test
    fun `a scene moves on once it was heard, and the last one stays`() = runTest {
        val viewModel = open()
        assertFalse(viewModel.uiState.value.movesOn)
        player.finishPassage(lastAyah = 139)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.movesOn)

        viewModel.openScene(Story.YUNUS.scenes.lastIndex)
        repeat(4) { viewModel.touchPicture() }
        player.finishPassage(lastAyah = 148)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLast)
        assertFalse(viewModel.uiState.value.movesOn)
    }

    @Test
    fun `a picture that answers touches is waited for, takes no more than it has, and starts anew`() = runTest {
        val viewModel = open()
        viewModel.openScene(DARK)
        player.finishPassage(lastAyah = 87)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.waitsForTouch)
        assertFalse(viewModel.uiState.value.movesOn)

        repeat(5) { viewModel.touchPicture() }
        advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.touched)
        assertTrue(viewModel.uiState.value.movesOn)

        viewModel.openScene(DARK)
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.touched)
        assertEquals(listOf(Triple(37, 139, 139), Triple(21, 87, 87), Triple(21, 87, 87)), heard())
    }

    @Test
    fun `a picture without touches answers none, and there is no scene past the story`() = runTest {
        val viewModel = open()
        viewModel.touchPicture()
        viewModel.openScene(-1)
        viewModel.openScene(Story.YUNUS.scenes.size)
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.touched)
        assertEquals(0, viewModel.uiState.value.current)
        assertEquals(1, player.playPassageCalls.size)
    }

    @Test
    fun `play pauses and goes on, and recites a scene again at its end`() = runTest {
        val viewModel = open()
        viewModel.togglePlay()
        advanceUntilIdle()
        assertEquals(false, viewModel.uiState.value.playback?.isPlaying)
        viewModel.togglePlay()
        advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.playback?.isPlaying)
        assertEquals(1, player.playPassageCalls.size)

        player.finishPassage(lastAyah = 139)
        viewModel.togglePlay()
        advanceUntilIdle()
        assertEquals(2, player.playPassageCalls.size)
    }

    @Test
    fun `what was started from elsewhere while the story showed goes on after it`() = runTest {
        val viewModel = open()
        player.play(36, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)

        viewModel.onHidden()
        advanceUntilIdle()

        assertEquals(0, player.stopCalls)
        assertEquals(36, player.nowPlaying.value?.surah)
    }

    @Test
    fun `left while the next scene is on its way, the story leaves nothing playing`() = runTest {
        val slow = SlowMode()
        val viewModel = open(slow)
        slow.ready = CompletableDeferred()
        viewModel.openScene(1)

        viewModel.onHidden()
        slow.ready.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, player.stopCalls)
        assertEquals(1, player.restoreCalls)
        assertEquals(1, player.playPassageCalls.size)
    }

    /** The recitation mode takes until [ready], as on a phone that is busy. */
    private inner class SlowMode : QuranSettings by settings {
        var ready = CompletableDeferred(Unit)
        override val mode: Flow<RecitationMode> = flow {
            ready.await()
            emitAll(settings.mode)
        }
    }

    @Test
    fun `leaving stops the story and gives the listener's own place back`() = runTest {
        val viewModel = open()
        viewModel.onHidden()
        advanceUntilIdle()
        assertEquals(1, player.stopCalls)
        assertEquals(1, player.restoreCalls)
        assertNull(viewModel.uiState.value.playback)
        // Off the screen nothing starts by itself.
        viewModel.openScene(1)
        advanceUntilIdle()
        assertEquals(1, player.playPassageCalls.size)
        viewModel.onShown()
        advanceUntilIdle()
        assertEquals(Triple(37, 140, 140), heard().last())
    }

    @Test
    fun `the meaning is left out when the listener hides it`() = runTest {
        settings.readingPrefs.value = ReadingPrefs(showTranslation = false)
        assertNull(open().uiState.value.translation)
    }

    private companion object {
        val DARK = Story.YUNUS.scenes.indexOfFirst { it.picture.touches > 0 }
    }
}

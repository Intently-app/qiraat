package dev.sadakat.qiraat.widget

import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.testing.FakeQuranPlayer
import dev.sadakat.qiraat.core.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class WidgetPlayPauseTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val player = FakeQuranPlayer()
    private var held = 0
    private val playPause = WidgetPlayPause(player) { block ->
        held++
        block()
    }

    @Test
    fun `with nothing queued it plays on from the last place, holding the service`() = runTest {
        playPause.toggle()
        assertEquals(1, player.restoreCalls)
        assertEquals(1, held)
    }

    @Test
    fun `it pauses what plays, and plays it on`() = runTest {
        player.play(1, 1, RecitationMode.ARABIC_ONLY)
        playPause.toggle()
        assertEquals(false, player.nowPlaying.value?.isPlaying)
        assertEquals("a pause needs no service", 0, held)

        playPause.toggle()
        assertEquals(true, player.nowPlaying.value?.isPlaying)
        assertEquals(1, held)
        assertEquals(0, player.restoreCalls)
    }
}

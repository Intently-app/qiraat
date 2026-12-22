package dev.sadakat.qiraat.shared.presentation.khatm

import dev.sadakat.qiraat.core.domain.khatm.KhatmListening
import dev.sadakat.qiraat.core.domain.khatm.KhatmPiece
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.testing.FakeQuranPlayer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KhatmListeningTest {

    private val player = FakeQuranPlayer()
    private val pieces = listOf(KhatmPiece(112, 2, 4), KhatmPiece(113, 0, 5), KhatmPiece(114, 0, 3))

    private fun TestScope.listen() {
        KhatmListening(player, backgroundScope).play(pieces, RecitationMode.ARABIC_ENGLISH)
        runCurrent()
    }

    private fun TestScope.finish(lastAyah: Int) {
        player.finishPassage(lastAyah)
        runCurrent()
    }

    private fun played() = player.playPassageCalls.map { KhatmPiece(it.surah, it.fromAyah, it.toAyah) }

    @Test
    fun `each piece follows the one before, and the last one ends it`() = runTest {
        listen()
        assertEquals(pieces.take(1), played())

        finish(4)
        assertEquals(pieces.take(2), played())
        finish(5)
        finish(3)

        assertEquals(pieces, played())
        assertTrue(player.nowPlaying.value!!.ended)
        // Where it is stays the place to continue from.
        assertTrue(player.playPassageCalls.all { it.remember && !it.loop })
    }

    @Test
    fun `playing something else ends it, also once that has ended`() = runTest {
        listen()
        player.play(36, 1, RecitationMode.ARABIC_ONLY)
        runCurrent()
        finish(83)

        assertEquals(pieces.take(1), played())
    }

    @Test
    fun `stopping ends it, pausing doesn't`() = runTest {
        listen()
        player.togglePlayPause()
        runCurrent()
        player.togglePlayPause()
        finish(4)
        assertEquals(pieces.take(2), played())

        player.stop()
        runCurrent()
        assertEquals(pieces.take(2), played())
    }

    @Test
    fun `the sleep timer's end of surah ends it`() = runTest {
        listen()
        player.finishPassage(4, forSleep = true)
        runCurrent()

        assertEquals(pieces.take(1), played())
    }

    @Test
    fun `playing it again starts over, once`() = runTest {
        val listening = KhatmListening(player, backgroundScope)
        listening.play(pieces, RecitationMode.ARABIC_ONLY)
        runCurrent()
        listening.play(pieces, RecitationMode.ARABIC_ONLY)
        runCurrent()
        finish(4)

        assertEquals(pieces.take(1) + pieces.take(2), played())
    }
}

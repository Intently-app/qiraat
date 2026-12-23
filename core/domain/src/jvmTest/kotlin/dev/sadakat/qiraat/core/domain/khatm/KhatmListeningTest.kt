package dev.sadakat.qiraat.core.domain.khatm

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

    private fun status(portion: List<KhatmPiece>, left: List<KhatmPiece> = portion) = KhatmStatus(
        day = 1,
        days = 30,
        portion = portion,
        portionHeard = 0f,
        portionLeftMs = 0,
        goalHeard = 0f,
        left = left,
    )

    private fun TestScope.resume(listening: KhatmListening, status: KhatmStatus) {
        listening.resumeOrPlay(status, RecitationMode.ARABIC_ONLY)
        runCurrent()
    }

    @Test
    fun `going on plays what is left, or resumes it where it was paused`() = runTest {
        val listening = KhatmListening(player, backgroundScope)
        resume(listening, status(pieces, left = pieces.drop(1)))
        assertEquals(pieces.slice(1..1), played())

        // Playing already: nothing to do.
        resume(listening, status(pieces))
        assertTrue(player.nowPlaying.value!!.isPlaying)

        player.togglePlayPause()
        resume(listening, status(pieces))
        assertTrue(player.nowPlaying.value!!.isPlaying)
        assertEquals(1, played().size)
    }

    @Test
    fun `what is paused but isn't today's share is not gone on with`() = runTest {
        val listening = KhatmListening(player, backgroundScope)
        val today = listOf(KhatmPiece(2, 0, 20))

        // Something else, before any share was played.
        player.play(36, 1, RecitationMode.ARABIC_ONLY)
        resume(listening, status(pieces))
        assertEquals(pieces.take(1), played())

        // Yesterday's share, paused overnight.
        player.togglePlayPause()
        resume(listening, status(today))
        assertEquals(pieces.take(1) + today, played())

        // Today's, but the player has gone elsewhere, to its end, or was stopped.
        for (away in listOf({
            player.play(36, 1, RecitationMode.ARABIC_ONLY)
        }, { player.finishPassage(20) }, player::stop)) {
            away()
            resume(listening, status(today))
        }
        assertEquals(pieces.take(1) + List(4) { today.single() }, played())
    }

    @Test
    fun `yesterday's paused share is not gone on with, even where today's begins at the same place`() = runTest {
        val listening = KhatmListening(player, backgroundScope)
        val yesterday = listOf(KhatmPiece(2, 0, 20))
        val today = listOf(KhatmPiece(2, 0, 40))
        resume(listening, status(yesterday))
        player.togglePlayPause()
        resume(listening, status(today))

        assertEquals(yesterday + today, played())
    }

    @Test
    fun `with nothing left there is nothing to play`() = runTest {
        resume(KhatmListening(player, backgroundScope), status(emptyList()))
        assertTrue(played().isEmpty())
    }
}

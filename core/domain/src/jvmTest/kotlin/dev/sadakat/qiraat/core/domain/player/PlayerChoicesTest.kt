package dev.sadakat.qiraat.core.domain.player

import dev.sadakat.qiraat.core.domain.model.ArabicReciter
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Voices
import dev.sadakat.qiraat.core.testing.FakeQuranPlayer
import dev.sadakat.qiraat.core.testing.FakeQuranPlayer.PlayCall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Choosing another reciter or mode while something is queued, or while nothing is. */
class PlayerChoicesTest {

    private val player = FakeQuranPlayer()

    @Test
    fun `another reciter is queued only when it changes what is heard`() {
        val minshawi = Voices(arabic = ArabicReciter.MINSHAWI)
        player.play(18, 10, RecitationMode.ARABIC_ONLY)
        player.requeueWith(Voices())
        assertTrue("the same reciter", player.requeueCalls.isEmpty())
        player.requeueWith(minshawi)
        assertEquals(listOf<RecitationMode?>(null), player.requeueCalls)

        // With the English it is always the same reciter.
        player.play(18, 10, RecitationMode.ARABIC_ENGLISH)
        player.requeueWith(minshawi)
        assertEquals(1, player.requeueCalls.size)
    }

    @Test
    fun `another mode goes on with a surah from its ayah, playing or paused as asked`() {
        player.play(18, 10, RecitationMode.ARABIC_ONLY)
        player.switchTo(RecitationMode.ARABIC_ENGLISH, playWhenReady = false)
        assertEquals(PlayCall(18, 10, RecitationMode.ARABIC_ENGLISH, playWhenReady = false), player.playCalls.last())
        assertTrue(player.requeueCalls.isEmpty())
    }

    @Test
    fun `another mode keeps a passage the passage it is`() {
        player.playPassage(2, 255, 257, RecitationMode.ARABIC_ONLY)
        player.switchTo(RecitationMode.ARABIC_BANGLA, playWhenReady = true)
        assertEquals(listOf<RecitationMode?>(RecitationMode.ARABIC_BANGLA), player.requeueCalls)
        assertTrue("not played on as a whole surah", player.playCalls.isEmpty())
    }

    @Test
    fun `with nothing queued a choice starts nothing`() {
        player.requeueWith(Voices(arabic = ArabicReciter.MINSHAWI))
        player.switchTo(RecitationMode.ARABIC_BANGLA, playWhenReady = true)
        assertTrue(player.requeueCalls.isEmpty() && player.playCalls.isEmpty())
    }
}

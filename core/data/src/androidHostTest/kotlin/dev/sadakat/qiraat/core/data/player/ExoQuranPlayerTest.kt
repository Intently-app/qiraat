package dev.sadakat.qiraat.core.data.player

import android.content.Context
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.test.utils.FakeMediaSource
import androidx.media3.test.utils.FakeTimeline
import androidx.media3.test.utils.TestExoPlayerBuilder
import androidx.media3.test.utils.robolectric.RobolectricUtil.runMainLooperUntil
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.core.domain.audio.WordTimings
import dev.sadakat.qiraat.core.domain.model.ArabicReciter
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.BanglaVoice
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.PlaybackError
import dev.sadakat.qiraat.core.domain.player.PlaybackSpeed
import dev.sadakat.qiraat.core.domain.player.RepeatSetting
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.repository.LastPosition
import dev.sadakat.qiraat.core.testing.FakeAudioTimings
import dev.sadakat.qiraat.core.testing.FakeListeningHistory
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import dev.sadakat.qiraat.core.testing.SlowQuranSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.atomic.AtomicBoolean

@androidx.annotation.OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class ExoQuranPlayerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val settings = FakeQuranSettings()
    private val text = FakeQuranText()
    private val timings = FakeAudioTimings()
    private val history = FakeListeningHistory()
    private val players = mutableListOf<ExoPlayer>()
    private lateinit var exoPlayer: ExoPlayer
    private lateinit var player: ExoQuranPlayer

    /** The player's work, ended with the test so nothing of it reaches the next one. */
    private val scope = CoroutineScope(Dispatchers.Main)

    @Before
    fun setUp() {
        exoPlayer = newPlayer(SeekableFakeMediaSourceFactory())
        player = ExoQuranPlayer(context, exoPlayer, text, settings, timings, history, scope)
    }

    @After
    fun tearDown() {
        scope.cancel()
        players.forEach(ExoPlayer::release)
    }

    private fun newPlayer(factory: MediaSource.Factory): ExoPlayer = TestExoPlayerBuilder(context)
        .setMediaSourceFactory(factory)
        .build()
        .also(players::add)

    private fun nowPlaying(): NowPlaying = player.nowPlaying.value ?: error("Nothing playing")

    /**
     * Pumps both the main and the player's playback looper until [condition] holds: surfacing a
     * playback error needs work on both loopers, and pumping only the main one is not enough.
     */
    private fun runUntil(player: ExoPlayer, condition: () -> Boolean) {
        val playback = shadowOf(player.playbackLooper)
        // Robolectric shadows SystemClock, so measure the deadline with the real JVM clock.
        val deadline = System.nanoTime() + 10_000_000_000L
        while (!condition()) {
            if (System.nanoTime() > deadline) throw AssertionError("Timed out waiting for the player")
            shadowOf(Looper.getMainLooper()).runOneTask()
            playback.idle()
        }
    }

    @Test
    fun `play starts at the requested ayah and publishes NowPlaying`() {
        player.play(2, fromAyah = 255, mode = RecitationMode.ARABIC_ONLY)

        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }

        assertEquals(
            NowPlaying(2, 255, Track.ARABIC, RecitationMode.ARABIC_ONLY, isPlaying = true, isBuffering = false),
            player.nowPlaying.value,
        )
        assertEquals(255, exoPlayer.currentMediaItemIndex)
        assertEquals("2:255:ar", exoPlayer.currentMediaItem?.mediaId)
    }

    @Test
    fun `nothing starts after a stop that was asked for before it`() {
        val slow = onASlowPhone()
        player.playPassage(2, fromAyah = 1, toAyah = 5, mode = RecitationMode.ARABIC_ONLY)
        shadowOf(Looper.getMainLooper()).idle()

        player.stop()
        slow.ready.complete(Unit)
        shadowOf(Looper.getMainLooper()).idle()

        assertNull(player.nowPlaying.value)
        assertEquals(0, exoPlayer.mediaItemCount)
    }

    @Test
    fun `the listener's own place comes back after a passage that never got to play`() {
        settings.lastPosition.value = LastPosition(AyahRef(2, 255), RecitationMode.ARABIC_ONLY)
        val slow = onASlowPhone()
        player.playPassage(37, fromAyah = 139, toAyah = 142, mode = RecitationMode.ARABIC_ONLY)
        shadowOf(Looper.getMainLooper()).idle()

        player.stop()
        player.restoreLast(playWhenReady = false)
        slow.ready.complete(Unit)
        runMainLooperUntil { player.nowPlaying.value != null }
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(AyahRef(2, 255), AyahRef(nowPlaying().surah, nowPlaying().ayah))
        assertFalse(exoPlayer.playWhenReady)
    }

    @Test
    fun `of two surahs asked for the later one plays, also when the first is ready last`() {
        val slow = onASlowPhone()
        val first = slow.ready
        player.play(2, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        shadowOf(Looper.getMainLooper()).idle()

        slow.ready = CompletableDeferred(Unit)
        player.play(3, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }
        first.complete(Unit)
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(3, nowPlaying().surah)
    }

    @Test
    fun `play asked for while the own place is still being restored plays`() {
        settings.lastPosition.value = LastPosition(AyahRef(2, 255), RecitationMode.ARABIC_ONLY)
        val slow = onASlowPhone()
        player.restoreLast(playWhenReady = false)
        shadowOf(Looper.getMainLooper()).idle()

        player.restoreLast(playWhenReady = true)
        player.restoreLast(playWhenReady = false) // a screen opening after it: nothing new is asked for
        slow.ready.complete(Unit)

        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }
        assertEquals(AyahRef(2, 255), AyahRef(nowPlaying().surah, nowPlaying().ayah))
    }

    @Test
    fun `a passage is held from when it is asked for until something else is`() {
        val slow = onASlowPhone()
        player.playPassage(2, fromAyah = 1, toAyah = 5, mode = RecitationMode.ARABIC_ONLY)
        assertTrue("while it is prepared", player.holdsPassage(2, 1..5))
        assertFalse("not another one", player.holdsPassage(2, 1..4))
        slow.ready.complete(Unit)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }
        assertTrue("while it plays", player.holdsPassage(2, 1..5))
        player.requeue(RecitationMode.ARABIC_ENGLISH)
        assertTrue("made again in another mode", player.holdsPassage(2, 1..5))

        player.play(2, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        assertFalse("its surah, asked for by someone else", player.holdsPassage(2, 1..5))

        player.playPassage(2, fromAyah = 1, toAyah = 5, mode = RecitationMode.ARABIC_ONLY)
        player.stop()
        assertFalse("stopped", player.holdsPassage(2, 1..5))
    }

    @Test
    fun `a surah chosen in the car stays, whatever was still being prepared`() {
        val slow = onASlowPhone()
        val first = slow.ready
        player.playPassage(2, fromAyah = 1, toAyah = 5, mode = RecitationMode.ARABIC_ONLY)
        shadowOf(Looper.getMainLooper()).idle()

        slow.ready = CompletableDeferred(Unit)
        val queue = runBlocking { player.queueFor(18, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY) }
        player.sessionPlayer.setMediaItems(queue.items, queue.startIndex, C.TIME_UNSET)
        player.sessionPlayer.prepare()
        player.sessionPlayer.play()
        assertFalse(player.holdsPassage(2, 1..5))
        first.complete(Unit)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(18, nowPlaying().surah)
    }

    /** A new player, with settings that let a queue wait. */
    private fun onASlowPhone() = SlowQuranSettings(settings).also { slow ->
        exoPlayer = newPlayer(SeekableFakeMediaSourceFactory())
        player = ExoQuranPlayer(context, exoPlayer, text, slow, timings, history, scope)
    }

    @Test
    fun `play applies the remembered speed`() {
        settings.playbackSpeed.value = PlaybackSpeed.X1_25

        player.play(2, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }

        assertEquals(1.25f, exoPlayer.playbackParameters.speed)
        assertEquals(PlaybackSpeed.X1_25, nowPlaying().speed)
    }

    @Test
    fun `play queues the stored voice's arabic and bangla`() {
        settings.banglaVoice.value = BanglaVoice.SAYED_ISMAT_TOHA

        player.play(2, fromAyah = 1, mode = RecitationMode.ARABIC_BANGLA)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }

        // Toha's basmala does not contain the Arabic, so Basit's plays before it; then 2:1 as the pair.
        assertEquals("2:0:ar.basit", exoPlayer.getMediaItemAt(0).mediaId)
        assertEquals("2:0:bn.toha", exoPlayer.getMediaItemAt(1).mediaId)
        assertEquals("2:1:ar.basit", exoPlayer.getMediaItemAt(2).mediaId)
        assertEquals("2:1:bn.toha", exoPlayer.getMediaItemAt(3).mediaId)
        assertEquals(BanglaVoice.SAYED_ISMAT_TOHA, nowPlaying().voices.bangla)
    }

    @Test
    fun `the word pointer follows the voice's reciter`() {
        timings.wordsByReciter = mapOf(
            Track.ARABIC_BASIT_MUJAWWAD to mapOf(
                1 to mapOf(1 to WordTimings(intArrayOf(0, 1_000, 1_000, 2_000))),
            ),
        )
        settings.banglaVoice.value = BanglaVoice.SAYED_ISMAT_TOHA
        player.play(1, fromAyah = 1, mode = RecitationMode.ARABIC_BANGLA)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }
        val pointers = mutableListOf<WordPointer>()
        val collector = CoroutineScope(Dispatchers.Main).launch { player.pointer.collect { pointers += it } }

        // Past the first word's end in Basit's timings: the pointer moves to the second word.
        exoPlayer.seekTo(exoPlayer.currentMediaItemIndex, 1_500)
        runMainLooperUntil { WordPointer.Reciting(1) in pointers }
        collector.cancel()
    }

    @Test
    fun `setSpeed changes the speed now and remembers it`() {
        player.play(2, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }

        player.setSpeed(PlaybackSpeed.X1_5)
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(1.5f, exoPlayer.playbackParameters.speed)
        assertEquals(PlaybackSpeed.X1_5, nowPlaying().speed)
        assertEquals(PlaybackSpeed.X1_5, settings.playbackSpeed.value)
    }

    @Test
    fun `a repeat is published and a new surah starts without it`() {
        player.play(2, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }

        player.setRepeat(RepeatSetting.Ayah(times = 3))
        assertEquals(RepeatSetting.Ayah(times = 3), nowPlaying().repeat)

        player.play(3, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.surah == 3 }
        assertEquals(RepeatSetting.Off, nowPlaying().repeat)
    }

    @Test
    fun `nextAyah jumps to the next ayah skipping the translation item`() {
        player.play(2, fromAyah = 255, mode = RecitationMode.ARABIC_ENGLISH)
        runMainLooperUntil { player.nowPlaying.value?.ayah == 255 }

        player.nextAyah()

        runMainLooperUntil { exoPlayer.currentMediaItem?.mediaId == "2:256:ar" }
        assertEquals(256, player.nowPlaying.value?.ayah)
    }

    @Test
    fun `nextAyah stops at the end of the surah`() {
        player.play(2, fromAyah = 286, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.ayah == 286 }

        player.nextAyah()
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(286, exoPlayer.currentMediaItemIndex)
        assertEquals(286, player.nowPlaying.value?.ayah)
    }

    @Test
    fun `previousAyah goes back to the previous ayah at its start`() {
        player.play(2, fromAyah = 6, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }
        exoPlayer.pause()
        runMainLooperUntil { !exoPlayer.playWhenReady }

        player.previousAyah()

        runMainLooperUntil { exoPlayer.currentMediaItemIndex == 5 }
        assertEquals("2:5:ar", exoPlayer.currentMediaItem?.mediaId)
        assertEquals(0L, exoPlayer.currentPosition)
    }

    @Test
    fun `previousAyah restarts the current ayah after more than 3 seconds`() {
        player.play(2, fromAyah = 6, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }
        exoPlayer.pause()
        runMainLooperUntil { !exoPlayer.playWhenReady }
        exoPlayer.seekTo(6, 3_500)
        runMainLooperUntil { exoPlayer.currentPosition == 3_500L }

        player.previousAyah()

        runMainLooperUntil { exoPlayer.currentPosition == 0L }
        assertEquals(6, exoPlayer.currentMediaItemIndex)
    }

    @Test
    fun `the last position is saved once per ayah, not once per item`() {
        player.play(1, fromAyah = 1, mode = RecitationMode.ARABIC_ENGLISH)

        runMainLooperUntil { settings.lastPosition.value != null }
        assertEquals(
            LastPosition(AyahRef(1, 1), RecitationMode.ARABIC_ENGLISH),
            settings.lastPosition.value,
        )

        player.nextAyah()
        runMainLooperUntil { settings.lastPosition.value?.ref?.ayah == 2 }

        // Moving to ayah 2's translation does not save ayah 2 again.
        exoPlayer.seekTo(exoPlayer.currentMediaItemIndex + 1, 0)
        runMainLooperUntil { player.nowPlaying.value?.track == Track.ENGLISH }
        assertEquals(
            LastPosition(AyahRef(1, 2), RecitationMode.ARABIC_ENGLISH),
            settings.lastPosition.value,
        )
    }

    @Test
    fun `restoreLast queues the last position without playing`() {
        settings.lastPosition.value = LastPosition(AyahRef(2, 255), RecitationMode.ARABIC_ONLY)

        player.restoreLast(playWhenReady = false)

        runMainLooperUntil { player.nowPlaying.value != null }
        // It loads now, but isn't about to play.
        assertEquals(Player.STATE_BUFFERING, exoPlayer.playbackState)
        assertEquals(
            NowPlaying(2, 255, Track.ARABIC, RecitationMode.ARABIC_ONLY, isPlaying = false, isBuffering = false),
            nowPlaying(),
        )
        assertFalse(exoPlayer.playWhenReady)
        assertEquals(255, exoPlayer.currentMediaItemIndex)
    }

    @Test
    fun `paused from outside while it loads, it no longer waits to play`() {
        player.play(1, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.isBuffering == true }

        exoPlayer.pause()

        runMainLooperUntil { player.nowPlaying.value?.isBuffering == false }
        assertEquals(Player.STATE_BUFFERING, exoPlayer.playbackState)
    }

    @Test
    fun `restoreLast is a no-op when something is already queued`() {
        player.play(1, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }
        exoPlayer.pause()
        runMainLooperUntil { !exoPlayer.playWhenReady }

        settings.lastPosition.value = LastPosition(AyahRef(2, 255), RecitationMode.ARABIC_ENGLISH)
        player.restoreLast(playWhenReady = true)
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(7, exoPlayer.mediaItemCount)
        assertEquals("1:1:ar", exoPlayer.currentMediaItem?.mediaId)
        assertFalse(exoPlayer.playWhenReady)
    }

    @Test
    fun `restoreLast with nothing saved leaves the player empty`() {
        player.restoreLast(playWhenReady = true)
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(0, exoPlayer.mediaItemCount)
        assertNull(player.nowPlaying.value)
    }

    @Test
    fun `stop clears the queue and nowPlaying`() {
        player.play(2, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value != null }

        player.stop()

        runMainLooperUntil { exoPlayer.mediaItemCount == 0 }
        assertNull(player.nowPlaying.value)
        assertEquals(Player.STATE_IDLE, exoPlayer.playbackState)
    }

    @Test
    fun `playPassage queues only the passage's ayahs, without the basmala`() {
        player.playPassage(2, fromAyah = 255, toAyah = 257, mode = RecitationMode.ARABIC_ENGLISH)

        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }
        assertEquals(6, exoPlayer.mediaItemCount)
        assertEquals("2:255:ar", exoPlayer.getMediaItemAt(0).mediaId)
        assertEquals("2:257:en", exoPlayer.getMediaItemAt(5).mediaId)
        assertEquals(255, nowPlaying().ayah)
        assertTrue(nowPlaying().isPassage)

        player.play(2, fromAyah = 255, mode = RecitationMode.ARABIC_ENGLISH)
        runMainLooperUntil { nowPlaying().isPlaying && !nowPlaying().isPassage }
    }

    @Test
    fun `a passage plays once and stops, ended`() {
        player.playPassage(1, fromAyah = 6, toAyah = 7, mode = RecitationMode.ARABIC_ONLY)

        runMainLooperUntil { player.nowPlaying.value?.ended == true }
        assertEquals(7, nowPlaying().ayah)
        assertFalse(nowPlaying().isPlaying)
    }

    @Test
    fun `a passage is not saved as the last position unless asked`() {
        settings.lastPosition.value = LastPosition(AyahRef(18, 10), RecitationMode.ARABIC_ONLY)

        player.playPassage(2, fromAyah = 255, toAyah = 257, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }
        player.nextAyah()
        runMainLooperUntil { player.nowPlaying.value?.ayah == 256 }

        assertEquals(LastPosition(AyahRef(18, 10), RecitationMode.ARABIC_ONLY), settings.lastPosition.value)

        player.playPassage(36, fromAyah = 1, toAyah = 5, mode = RecitationMode.ARABIC_ONLY, remember = true)
        runMainLooperUntil { settings.lastPosition.value?.ref == AyahRef(36, 1) }
    }

    @Test
    fun `a passage made again in other voices goes on inside itself, paused as it was`() {
        player.playPassage(2, 255, 257, RecitationMode.ARABIC_ONLY, remember = true, times = 3)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }
        player.nextAyah()
        player.togglePlayPause()
        runMainLooperUntil { nowPlaying().ayah == 256 && !nowPlaying().isPlaying }
        val repeat = nowPlaying().repeat
        settings.arabicReciter.value = ArabicReciter.HUSARY

        player.requeue()

        runMainLooperUntil { exoPlayer.currentMediaItem?.mediaId == "2:256:ar.husary" }
        assertEquals(
            listOf("2:255:ar.husary", "2:256:ar.husary", "2:257:ar.husary"),
            (0 until exoPlayer.mediaItemCount).map { exoPlayer.getMediaItemAt(it).mediaId },
        )
        assertFalse(exoPlayer.playWhenReady)
        assertTrue(nowPlaying().isPassage)
        assertEquals(repeat, nowPlaying().repeat)
    }

    @Test
    fun `the session player is one instance whose next and previous move by ayah`() {
        assertSame(player.sessionPlayer, player.sessionPlayer)
        player.play(2, fromAyah = 255, mode = RecitationMode.ARABIC_ENGLISH)
        runMainLooperUntil { player.nowPlaying.value?.ayah == 255 }

        player.sessionPlayer.seekToNext()
        runMainLooperUntil { exoPlayer.currentMediaItem?.mediaId == "2:256:ar" }

        player.sessionPlayer.seekToPrevious()
        runMainLooperUntil { exoPlayer.currentMediaItem?.mediaId == "2:255:ar" }
    }

    @Test
    fun `a car's queue plays as the app's own does, and takes effect only with its items`() {
        player.play(2, fromAyah = 255, mode = RecitationMode.ARABIC_ENGLISH)
        runMainLooperUntil { player.nowPlaying.value?.ayah == 255 }
        player.setRepeat(RepeatSetting.Range(255, 256, null))

        val queue = runBlocking { player.queueFor(18, fromAyah = 0, mode = RecitationMode.ARABIC_ONLY) }
        assertEquals(2, player.nowPlaying.value?.surah)
        assertEquals(RecitationMode.ARABIC_ENGLISH, player.nowPlaying.value?.mode)

        player.sessionPlayer.setMediaItems(queue.items, queue.startIndex, C.TIME_UNSET)
        player.sessionPlayer.prepare()
        player.sessionPlayer.play()
        runMainLooperUntil { player.nowPlaying.value?.surah == 18 }
        assertEquals(RecitationMode.ARABIC_ONLY, player.nowPlaying.value?.mode)
        assertEquals(RepeatSetting.Off, player.nowPlaying.value?.repeat)
        runMainLooperUntil { settings.lastPosition.value?.ref?.surah == 18 }
    }

    @Test
    fun `togglePlayPause pauses and resumes`() {
        player.play(2, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }

        player.togglePlayPause()
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == false }

        player.togglePlayPause()
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }
    }

    @Test
    fun `togglePlayPause recovers a player left idle with a queue, as after an error`() {
        player.play(2, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value != null }
        exoPlayer.stop() // the state an error leaves behind: idle with the queue intact
        runMainLooperUntil { exoPlayer.playbackState == Player.STATE_IDLE }

        player.togglePlayPause()

        // The re-prepare happens on the playback thread; let it complete before waiting for play.
        TestPlayerRunHelper.advance(exoPlayer).untilPendingCommandsAreFullyHandled()
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }
    }

    @Test
    fun `togglePlayPause replays the last ayah after the surah ended`() {
        settings.playOn.value = false
        player.play(2, fromAyah = 286, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }
        exoPlayer.pause()
        runMainLooperUntil { !exoPlayer.playWhenReady }
        exoPlayer.seekTo(exoPlayer.currentMediaItemIndex, 9_500)
        exoPlayer.play()
        runMainLooperUntil { exoPlayer.playbackState == Player.STATE_ENDED }
        exoPlayer.pause()
        runMainLooperUntil { !exoPlayer.playWhenReady }

        player.togglePlayPause()

        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }
        assertEquals("2:286:ar", exoPlayer.currentMediaItem?.mediaId)
        assertEquals(0L, exoPlayer.currentPosition)
    }

    @Test
    fun `a playback error is reported until the next play clears it`() {
        val failing = newPlayer(FailingOnceMediaSourceFactory())
        val failingPlayer =
            ExoQuranPlayer(context, failing, text, settings, timings, history, scope)

        failingPlayer.play(2, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)

        runUntil(failing) { failingPlayer.error.value != null }
        assertEquals(PlaybackError.FAILED, failingPlayer.error.value)
        assertEquals(Player.STATE_IDLE, failing.playbackState)

        failingPlayer.play(2, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)

        assertNull(failingPlayer.error.value)
    }

    @Test
    fun `retry re-arms the failed queue where it stopped`() {
        val failing = newPlayer(FailingOnceMediaSourceFactory())
        val failingPlayer =
            ExoQuranPlayer(context, failing, text, settings, timings, history, scope)
        failingPlayer.play(2, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        runUntil(failing) { failingPlayer.error.value != null }
        val stoppedAt = failing.currentMediaItemIndex

        failingPlayer.retry()

        runUntil(failing) { failingPlayer.error.value == null && failingPlayer.nowPlaying.value?.isPlaying == true }
        assertEquals(stoppedAt, failing.currentMediaItemIndex)
    }

    @Test
    fun `retry with nothing queued or failed is a no-op`() {
        player.retry()
        shadowOf(Looper.getMainLooper()).idle()

        assertNull(player.nowPlaying.value)
        assertEquals(0, exoPlayer.mediaItemCount)
    }

    @Test
    fun `retrying with play-pause after an error clears it so a repeat failure is reported again`() {
        val failing = newPlayer(FailingOnceMediaSourceFactory())
        val failingPlayer =
            ExoQuranPlayer(context, failing, text, settings, timings, history, scope)
        failingPlayer.play(2, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        runUntil(failing) { failingPlayer.error.value != null }

        failingPlayer.togglePlayPause()

        assertNull(failingPlayer.error.value)
    }

    @Test
    fun `network io errors are a network error`() {
        assertEquals(
            PlaybackError.NETWORK,
            ExoQuranPlayer.errorOf(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED),
        )
        assertEquals(
            PlaybackError.NETWORK,
            ExoQuranPlayer.errorOf(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT),
        )
        assertEquals(PlaybackError.NETWORK, ExoQuranPlayer.errorOf(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS))
    }

    @Test
    fun `other errors are a plain failure`() {
        assertEquals(PlaybackError.FAILED, ExoQuranPlayer.errorOf(PlaybackException.ERROR_CODE_UNSPECIFIED))
        assertEquals(PlaybackError.FAILED, ExoQuranPlayer.errorOf(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND))
    }

    @Test
    fun `repeatAyah on another surah queues it with its repeat together`() {
        player.play(2, fromAyah = 1, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.isPlaying == true }

        player.repeatAyah(3, ayah = 1, mode = RecitationMode.ARABIC_ONLY, times = null)

        runMainLooperUntil { player.nowPlaying.value?.surah == 3 }
        assertEquals(RepeatSetting.Range(1, 1, null), player.nowPlaying.value?.repeat)
        assertEquals("3:1:ar", exoPlayer.currentMediaItem?.mediaId)
    }

    @Test
    fun `repeatAyah on the queued surah moves to its ayah with the repeat`() {
        player.play(2, fromAyah = 5, mode = RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.ayah == 5 }

        player.repeatAyah(2, ayah = 7, mode = RecitationMode.ARABIC_ONLY, times = null)

        runMainLooperUntil { exoPlayer.currentMediaItem?.mediaId == "2:7:ar" }
        assertEquals(RepeatSetting.Range(7, 7, null), player.nowPlaying.value?.repeat)
        assertEquals(0L, exoPlayer.currentPosition)
    }

    /** Media sources whose windows are seekable, 10 s long and start at 0, so seeks up to 10 s work. */
    private class SeekableFakeMediaSourceFactory : MediaSource.Factory {
        override fun createMediaSource(mediaItem: MediaItem): MediaSource = FakeMediaSource(tenSecondWindow(mediaItem))

        override fun getSupportedTypes(): IntArray = intArrayOf(C.CONTENT_TYPE_OTHER)

        override fun setDrmSessionManagerProvider(
            drmSessionManagerProvider: DrmSessionManagerProvider,
        ): MediaSource.Factory = this

        override fun setLoadErrorHandlingPolicy(loadErrorHandlingPolicy: LoadErrorHandlingPolicy): MediaSource.Factory =
            this
    }

    /** Fails the very first preparation (driving the player into an error), then behaves. */
    private class FailingOnceMediaSource(private val failedOnce: AtomicBoolean, timeline: FakeTimeline) :
        FakeMediaSource(timeline) {
        override fun prepareSourceInternal(transferListener: TransferListener?) {
            // Prepare properly first so a later release passes FakeMediaSource's own assertions.
            super.prepareSourceInternal(transferListener)
            if (failedOnce.compareAndSet(false, true)) {
                error("source failed")
            }
        }
    }

    private class FailingOnceMediaSourceFactory : MediaSource.Factory {
        // Shared: the queue has one source per item, and only the first preparation may fail.
        private val failedOnce = AtomicBoolean(false)

        override fun createMediaSource(mediaItem: MediaItem): MediaSource =
            FailingOnceMediaSource(failedOnce, tenSecondWindow(mediaItem))

        override fun getSupportedTypes(): IntArray = intArrayOf(C.CONTENT_TYPE_OTHER)

        override fun setDrmSessionManagerProvider(
            drmSessionManagerProvider: DrmSessionManagerProvider,
        ): MediaSource.Factory = this

        override fun setLoadErrorHandlingPolicy(loadErrorHandlingPolicy: LoadErrorHandlingPolicy): MediaSource.Factory =
            this
    }

    private companion object {
        /** A seekable 10 s window for [mediaItem], starting at 0, so seeks up to 10 s work. */
        fun tenSecondWindow(mediaItem: MediaItem): FakeTimeline = FakeTimeline(
            FakeTimeline.TimelineWindowDefinition.Builder()
                .setUid(mediaItem.mediaId)
                .setSeekable(true)
                .setDurationUs(10 * C.MICROS_PER_SECOND)
                .setDefaultPositionUs(0)
                .setWindowPositionInFirstPeriodUs(0)
                .setMediaItem(mediaItem)
                .build(),
        )
    }
}

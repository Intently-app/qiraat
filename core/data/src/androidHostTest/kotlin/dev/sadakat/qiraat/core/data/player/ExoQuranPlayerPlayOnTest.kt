package dev.sadakat.qiraat.core.data.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.test.utils.FakeMediaSource
import androidx.media3.test.utils.TestExoPlayerBuilder
import androidx.media3.test.utils.robolectric.RobolectricUtil.runMainLooperUntil
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.PlaybackError
import dev.sadakat.qiraat.core.domain.player.PlaybackSpeed
import dev.sadakat.qiraat.core.domain.player.RepeatSetting
import dev.sadakat.qiraat.core.domain.player.SleepOption
import dev.sadakat.qiraat.core.domain.player.SleepTimerStatus
import dev.sadakat.qiraat.core.domain.repository.QuranText
import dev.sadakat.qiraat.core.testing.FakeAudioTimings
import dev.sadakat.qiraat.core.testing.FakeListeningHistory
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/** What a real ExoPlayer does at a surah's end: every queue item is a 10 s fake source. */
@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class ExoQuranPlayerPlayOnTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val settings = FakeQuranSettings()
    private val scope = CoroutineScope(Dispatchers.Main)
    private lateinit var exoPlayer: ExoPlayer
    private lateinit var player: ExoQuranPlayer

    /** Every state shown, and whether the player ever stopped wanting to play. */
    private val shown = mutableListOf<NowPlaying>()
    private var stopped = false

    @After
    fun tearDown() {
        scope.cancel()
        exoPlayer.release()
    }

    private fun start(
        surah: Int,
        ayah: Int,
        text: QuranText = FakeQuranText(),
        sources: MediaSource.Factory = ExoQuranPlayerRepeatAndSleepTest.TenSecondSources(),
    ) {
        exoPlayer = TestExoPlayerBuilder(context).setMediaSourceFactory(sources).build()
        player = ExoQuranPlayer(
            context,
            exoPlayer,
            text,
            settings,
            FakeAudioTimings(),
            FakeListeningHistory(),
            scope,
            clock = { 0L }, // the sleep timer's: time stands still, however often it ticks
        )
        player.play(surah, ayah, RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { exoPlayer.isPlaying }
        scope.launch { player.nowPlaying.collect { if (it != null) shown += it } }
        exoPlayer.addListener(object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                stopped = stopped || !playWhenReady
            }
        })
    }

    private fun finishLastItem() = exoPlayer.seekTo(exoPlayer.currentMediaItemIndex, 9_500)

    private fun runUntilEnded() = runMainLooperUntil { player.nowPlaying.value?.ended == true }

    @Test
    fun `the next surah begins with its basmala, without a stop in between`() {
        start(1, 7)

        finishLastItem()
        runMainLooperUntil { player.nowPlaying.value?.surah == 2 && exoPlayer.isPlaying }

        assertEquals("2:0:ar", exoPlayer.currentMediaItem?.mediaId)
        assertTrue(player.nowPlaying.value!!.playedOn)
        assertFalse(stopped)
        // Reaching the last half second is a seek, which may load; from there on it is shown as playing.
        assertEquals(emptyList<NowPlaying>(), shown.filter { it.ended || (it.surah == 2 && !it.isPlaying) })
        runMainLooperUntil { settings.lastPosition.value?.ref == AyahRef(2, 1) }
    }

    @Test
    fun `it keeps a speed chosen during the last ayah, and a surah picked by hand didn't play on`() {
        start(1, 7)
        player.setSpeed(PlaybackSpeed.X1_25)

        finishLastItem()
        runMainLooperUntil { player.nowPlaying.value?.surah == 2 && exoPlayer.isPlaying }
        assertEquals(PlaybackSpeed.X1_25, player.nowPlaying.value?.speed)
        assertEquals(1.25f, exoPlayer.playbackParameters.speed)

        player.play(36, 1, RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.surah == 36 && exoPlayer.isPlaying }
        assertFalse(player.nowPlaying.value!!.playedOn)
    }

    @Test
    fun `turned off during the last ayah, the surah stops at its end`() {
        start(1, 7)
        settings.playOn.value = false

        finishLastItem()
        runUntilEnded()

        assertEquals(1, player.nowPlaying.value?.surah)
        assertFalse(player.nowPlaying.value!!.isPlaying)
    }

    @Test
    fun `An-Nas is the end`() {
        start(114, 6)

        finishLastItem()
        runUntilEnded()

        assertEquals(114, player.nowPlaying.value?.surah)
    }

    @Test
    fun `a range that has had its rounds stops where it did`() {
        start(1, 7)
        player.setRepeat(RepeatSetting.Range(7, 7, times = 2))

        finishLastItem()
        runMainLooperUntil { exoPlayer.isPlaying && exoPlayer.currentPosition < 9_000 }
        finishLastItem()
        runUntilEnded()

        assertEquals(1, player.nowPlaying.value?.surah)
        assertEquals(RepeatSetting.Off, player.nowPlaying.value?.repeat)
    }

    @Test
    fun `the end-of-surah timer stops there, one in minutes runs on into the next surah`() {
        start(1, 7)
        player.setSleepTimer(SleepOption.Minutes(30))
        finishLastItem()
        runMainLooperUntil { player.nowPlaying.value?.surah == 2 && exoPlayer.isPlaying }
        assertTrue(player.sleepTimer.value is SleepTimerStatus.Counting)

        player.play(1, 7, RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value?.surah == 1 && exoPlayer.isPlaying }
        player.setSleepTimer(SleepOption.EndOfSurah)
        finishLastItem()
        runUntilEnded()
        assertEquals(1, player.nowPlaying.value?.surah)
        assertTrue(player.nowPlaying.value!!.endedForSleep)
    }

    @Test
    fun `a next surah still being made ready follows when it is, unless paused meanwhile`() {
        val ready = CompletableDeferred<Unit>()
        start(1, 7, text = SlowText(ready))
        finishLastItem()
        runMainLooperUntil { exoPlayer.playbackState == Player.STATE_ENDED }
        assertFalse(player.nowPlaying.value!!.ended)

        ready.complete(Unit)
        runMainLooperUntil { player.nowPlaying.value?.surah == 2 && exoPlayer.isPlaying }
    }

    @Test
    fun `paused while the next surah is made ready, it stays ended`() {
        val ready = CompletableDeferred<Unit>()
        start(1, 7, text = SlowText(ready))
        finishLastItem()
        runMainLooperUntil { exoPlayer.playbackState == Player.STATE_ENDED }

        exoPlayer.pause()
        ready.complete(Unit)
        runUntilEnded()

        assertEquals(1, player.nowPlaying.value?.surah)
        assertFalse(player.nowPlaying.value!!.isPlaying)
    }

    @Test
    fun `paused while the next surah loads, it shows as paused, and plays on when asked`() {
        start(1, 7, sources = Replaced(surah = 2, ::Loading))
        finishLastItem()
        runMainLooperUntil { player.nowPlaying.value?.surah == 2 }
        assertTrue(player.nowPlaying.value!!.isPlaying)

        player.togglePlayPause()
        runMainLooperUntil { !exoPlayer.playWhenReady }
        assertFalse(player.nowPlaying.value!!.isPlaying)
        assertFalse(player.nowPlaying.value!!.isBuffering)

        player.togglePlayPause()
        assertTrue(exoPlayer.playWhenReady)
        assertTrue(player.nowPlaying.value!!.isBuffering)
    }

    @Test
    fun `another surah queued paused while the next one is made ready is paused`() {
        start(1, 7, text = SlowText(CompletableDeferred()))
        finishLastItem()
        runMainLooperUntil { exoPlayer.playbackState == Player.STATE_ENDED }

        player.play(3, 1, RecitationMode.ARABIC_ONLY, playWhenReady = false)
        runMainLooperUntil { player.nowPlaying.value?.surah == 3 && exoPlayer.playbackState == Player.STATE_READY }

        assertFalse(player.nowPlaying.value!!.isPlaying)
    }

    @Test
    fun `a next surah that can't be loaded is an error there, not playing`() {
        start(1, 7, sources = Replaced(surah = 2, ::Failing))

        finishLastItem()
        runMainLooperUntil { player.error.value != null }

        assertEquals(PlaybackError.FAILED, player.error.value)
        assertEquals(2, player.nowPlaying.value?.surah)
        assertFalse(player.nowPlaying.value!!.isPlaying)
    }

    private class SlowText(
        private val ready: CompletableDeferred<Unit>,
        private val text: QuranText = FakeQuranText(),
    ) : QuranText by text {
        override suspend fun surah(number: Int): Surah {
            if (number == 2) ready.await()
            return text.surah(number)
        }
    }

    /** [surah]'s files come from [other]. */
    private class Replaced(
        private val surah: Int,
        private val other: (MediaItem) -> MediaSource,
        private val sources: MediaSource.Factory = ExoQuranPlayerRepeatAndSleepTest.TenSecondSources(),
    ) : MediaSource.Factory by sources {
        override fun createMediaSource(mediaItem: MediaItem): MediaSource =
            if (mediaItem.mediaId.startsWith("$surah:")) other(mediaItem) else sources.createMediaSource(mediaItem)
    }

    /** Never ready, as over a very slow connection. */
    private open class Loading(private val item: MediaItem) : FakeMediaSource() {
        override fun getMediaItem(): MediaItem = item

        override fun maybeThrowSourceInfoRefreshError() = Unit

        override fun prepareSourceInternal(transferListener: TransferListener?) = Unit

        override fun releaseSourceInternal() = Unit
    }

    private class Failing(item: MediaItem) : Loading(item) {
        override fun maybeThrowSourceInfoRefreshError() = throw IOException("source failed")
    }
}

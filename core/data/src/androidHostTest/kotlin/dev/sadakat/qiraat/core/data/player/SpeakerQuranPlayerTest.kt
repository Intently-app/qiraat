package dev.sadakat.qiraat.core.data.player

import android.content.Context
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.test.utils.TestExoPlayerBuilder
import androidx.media3.test.utils.robolectric.RobolectricUtil.runMainLooperUntil
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.core.domain.model.ArabicReciter
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.player.PlaybackProgress
import dev.sadakat.qiraat.core.domain.player.PlaybackSpeed
import dev.sadakat.qiraat.core.domain.player.RepeatSetting
import dev.sadakat.qiraat.core.domain.player.SleepOption
import dev.sadakat.qiraat.core.domain.player.SleepTimerStatus
import dev.sadakat.qiraat.core.domain.repository.LastPosition
import dev.sadakat.qiraat.core.testing.FakeAudioTimings
import dev.sadakat.qiraat.core.testing.FakeListeningHistory
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import dev.sadakat.qiraat.core.testing.SlowQuranSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** The speaker is a real Media3 player here, each file a 10 s fake source. */
@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class SpeakerQuranPlayerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val settings = FakeQuranSettings()
    private val scope = CoroutineScope(Dispatchers.Main)
    private val remote: ExoPlayer = TestExoPlayerBuilder(context)
        .setMediaSourceFactory(ExoQuranPlayerRepeatAndSleepTest.TenSecondSources()).build()
    private var now = 0L
    private val player = SpeakerQuranPlayer(
        remote,
        FakeQuranText(),
        settings,
        FakeAudioTimings(defaultDurationMs = 10_000),
        FakeListeningHistory(),
        scope,
        clock = { now },
    )

    @After
    fun tearDown() {
        scope.cancel()
        remote.release()
    }

    private fun ids(from: Int = 0) = (from until remote.mediaItemCount).map { remote.getMediaItemAt(it).mediaId }

    private fun play(surah: Int, ayah: Int, mode: RecitationMode = RecitationMode.ARABIC_ONLY) {
        player.play(surah, ayah, mode)
        runMainLooperUntil { remote.isPlaying && player.nowPlaying.value?.let { it.surah to it.ayah } == surah to ayah }
    }

    @Test
    fun `a long surah reaches the speaker in short pieces, and never runs dry`() {
        play(2, 1)
        assertEquals(21, remote.mediaItemCount)
        assertEquals("audio/mpeg", remote.currentMediaItem?.localConfiguration?.mimeType)
        remote.seekTo(12, 0)
        runMainLooperUntil { remote.mediaItemCount > 21 }
        assertEquals(41, remote.mediaItemCount)
        assertEquals("2:41:ar", ids().last())
        runMainLooperUntil { settings.lastPosition.value?.ref == AyahRef(2, 13) }
    }

    @Test
    fun `an ayah to repeat replaces what was to come, and what plays plays on`() {
        play(112, 1)
        player.setRepeat(RepeatSetting.Ayah(2))
        assertEquals(listOf("112:1:ar", "112:1:ar", "112:2:ar", "112:2:ar"), ids().take(4))
        assertEquals(0, remote.currentMediaItemIndex)
        assertEquals(RepeatSetting.Ayah(2), player.nowPlaying.value?.repeat)
        player.setRepeat(RepeatSetting.Range(3, 4, null))
        assertEquals(listOf("112:3:ar", "112:4:ar", "112:3:ar"), ids().take(3))
    }

    @Test
    fun `next, previous and seeking move by ayah`() {
        play(112, 1)
        player.nextAyah()
        assertEquals("112:2:ar", remote.currentMediaItem?.mediaId)
        player.previousAyah()
        assertEquals("112:1:ar", remote.currentMediaItem?.mediaId)
        // The basmala and four ayahs of ten seconds: 34 s is in the third ayah.
        player.seekTo(34_000)
        runMainLooperUntil { remote.currentMediaItem?.mediaId == "112:3:ar" }
        assertEquals(4_000, remote.currentPosition)
        assertTrue(remote.playWhenReady)
    }

    @Test
    fun `progress is of the whole surah`() {
        play(112, 2)
        val seen = mutableListOf<PlaybackProgress>()
        scope.launch { player.progress.collect { seen += it } }
        runMainLooperUntil { seen.isNotEmpty() }
        assertEquals(50_000, seen.first().surahDurationMs)
        assertTrue(seen.first().surahPositionMs in 20_000..30_000)
    }

    @Test
    fun `a timer pauses the speaker, and one for the surah's end leaves nothing after it`() {
        play(1, 6)
        player.setSleepTimer(SleepOption.EndOfSurah)
        assertEquals(listOf("1:6:ar", "1:7:ar"), ids())
        assertEquals(SleepTimerStatus.EndOfSurah, player.sleepTimer.value)
        player.setSleepTimer(SleepOption.Minutes(1))
        assertEquals("2:0:ar", ids()[2])
        now = 60_000
        runMainLooperUntil { !remote.playWhenReady }
        assertEquals(SleepTimerStatus.Off, player.sleepTimer.value)
    }

    @Test
    fun `where the surah ends for good it can be played again`() {
        settings.playOn.value = false
        play(1, 7)
        remote.seekTo(9_500)
        runMainLooperUntil { player.nowPlaying.value?.ended == true }
        player.togglePlayPause()
        runMainLooperUntil { remote.isPlaying }
        assertEquals("1:7:ar", remote.currentMediaItem?.mediaId)
        player.togglePlayPause()
        assertFalse(remote.playWhenReady)
    }

    @Test
    fun `speed is kept, the last place is restored, and stop empties the speaker`() {
        settings.lastPosition.value = LastPosition(AyahRef(2, 255), RecitationMode.ARABIC_ONLY)
        player.restoreLast(playWhenReady = false)
        runMainLooperUntil { player.nowPlaying.value?.ayah == 255 }
        assertFalse(remote.playWhenReady)
        player.setSpeed(PlaybackSpeed.X1_25)
        runMainLooperUntil { settings.playbackSpeed.value == PlaybackSpeed.X1_25 }
        assertEquals(1.25f, remote.playbackParameters.speed)
        player.stop()
        assertEquals(0, remote.mediaItemCount)
        assertNull(player.nowPlaying.value)
    }

    @Test
    fun `play goes before the last place being restored, and so does another surah`() {
        settings.lastPosition.value = LastPosition(AyahRef(2, 255), RecitationMode.ARABIC_ONLY)
        val slow = SlowQuranSettings(settings)
        val player = SpeakerQuranPlayer(
            remote,
            FakeQuranText(),
            slow,
            FakeAudioTimings(),
            FakeListeningHistory(),
            scope,
            clock = { now },
        )
        player.restoreLast(playWhenReady = false)
        shadowOf(Looper.getMainLooper()).idle()
        player.restoreLast(playWhenReady = true)
        slow.ready.complete(Unit)
        runMainLooperUntil { player.nowPlaying.value?.ayah == 255 }
        assertTrue("play was asked for", remote.playWhenReady)

        player.stop()
        player.restoreLast(playWhenReady = false)
        player.play(112, 1, RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { player.nowPlaying.value != null }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("the later wish", 112, player.nowPlaying.value?.surah)
        assertTrue(remote.playWhenReady)
    }

    @Test
    fun `a speaker still playing from before the app was closed plays on`() {
        play(112, 2)
        val again = SpeakerQuranPlayer(
            remote,
            FakeQuranText(),
            settings,
            FakeAudioTimings(),
            FakeListeningHistory(),
            scope,
            clock = { now },
        )
        again.play(2, 255, RecitationMode.ARABIC_ONLY, playWhenReady = false)
        runMainLooperUntil { again.nowPlaying.value != null }
        assertEquals(112 to 2, again.nowPlaying.value?.let { it.surah to it.ayah })
        assertTrue(remote.isPlaying)
    }

    @Test
    fun `a passage plays alone and leaves the last place as it was`() {
        player.playPassage(2, 5, 6, RecitationMode.ARABIC_ONLY)
        assertTrue("from when it is asked for", player.holdsPassage(2, 5..6))
        runMainLooperUntil { remote.isPlaying }
        assertEquals(listOf("2:5:ar", "2:6:ar"), ids())
        assertTrue(player.nowPlaying.value!!.isPassage)
        settings.arabicReciter.value = ArabicReciter.HUSARY
        player.requeue()
        runMainLooperUntil { ids() == listOf("2:5:ar.husary", "2:6:ar.husary") }
        assertTrue(player.nowPlaying.value!!.isPassage)
        settings.arabicReciter.value = ArabicReciter.ALAFASY
        assertTrue("made again", player.holdsPassage(2, 5..6))
        player.repeatAyah(2, 6, RecitationMode.ARABIC_ONLY, 3)
        assertFalse("something else is asked for", player.holdsPassage(2, 5..6))
        runMainLooperUntil { ids().size == 3 }
        assertNull(settings.lastPosition.value?.takeIf { it.ref.ayah == 5 })
    }

    @Test
    fun `with nothing given to the speaker its controls do nothing`() {
        player.togglePlayPause()
        player.nextAyah()
        player.previousAyah()
        player.seekTo(5_000)
        player.setRepeat(RepeatSetting.Ayah(2))
        player.retry()
        player.restoreLast(playWhenReady = true)
        shadowOf(Looper.getMainLooper()).idle()

        assertNull(player.nowPlaying.value)
        assertEquals(0, remote.mediaItemCount)
        assertFalse(remote.playWhenReady)
    }

    @Test
    fun `a surah that ends with the timer stays ended, and the timer is over`() {
        play(1, 7)
        player.setSleepTimer(SleepOption.EndOfSurah)
        remote.seekTo(9_500)
        runMainLooperUntil { player.nowPlaying.value?.ended == true }

        assertTrue(player.nowPlaying.value!!.endedForSleep)
        assertEquals(SleepTimerStatus.Off, player.sleepTimer.value)
    }

    @Test
    fun `moving stays inside the surah, and a move within the ayah keeps its file`() {
        play(112, 4)
        player.nextAyah()
        assertEquals("112:4:ar", remote.currentMediaItem?.mediaId)
        remote.seekTo(6_000)
        player.previousAyah()
        assertEquals("112:4:ar", remote.currentMediaItem?.mediaId)
        assertTrue(remote.currentPosition < 1_000)
        player.seekTo(45_000)
        runMainLooperUntil { remote.currentPosition >= 5_000 }
        assertEquals("112:4:ar", remote.currentMediaItem?.mediaId)

        play(112, 0)
        player.previousAyah()
        assertEquals("112:0:ar", remote.currentMediaItem?.mediaId)
    }

    @Test
    fun `something else on the speaker is replaced`() {
        remote.setMediaItem(MediaItem.Builder().setUri("https://example.test/song.mp3").setMediaId("song").build())

        player.play(112, 2, RecitationMode.ARABIC_ONLY, playWhenReady = false)
        runMainLooperUntil { player.nowPlaying.value != null }

        assertEquals("112:2:ar", ids().first())
        assertFalse(remote.playWhenReady)
    }

    @Test
    fun `without the files' lengths the place in the surah is unknown, and seeking does nothing`() {
        val unmeasured = SpeakerQuranPlayer(
            remote,
            FakeQuranText(),
            settings,
            FakeAudioTimings(),
            FakeListeningHistory(),
            scope,
            clock = { now },
        )
        unmeasured.play(112, 2, RecitationMode.ARABIC_ONLY)
        runMainLooperUntil { remote.isPlaying }
        val seen = mutableListOf<PlaybackProgress>()
        scope.launch { unmeasured.progress.collect { seen += it } }
        runMainLooperUntil { seen.isNotEmpty() }
        unmeasured.seekTo(34_000)
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(0, seen.first().surahDurationMs)
        assertEquals("112:2:ar", remote.currentMediaItem?.mediaId)
    }
}

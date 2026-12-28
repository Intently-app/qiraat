package dev.sadakat.qiraat.core.data.player

import android.content.Context
import android.media.AudioManager
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.test.utils.FakeAudioRenderer
import androidx.media3.test.utils.FakeClock
import androidx.media3.test.utils.robolectric.RobolectricUtil.runMainLooperUntil
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.core.domain.audio.QuranAudioUrls
import dev.sadakat.qiraat.core.domain.player.QuranWord
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.util.concurrent.atomic.AtomicLong

@androidx.annotation.OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class ExoWordAudioTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var made = 0

    /** How long the next file takes to open, as on a busy computer. */
    private val nextOpensAfterMs = AtomicLong(0)

    /**
     * On a clock that jumps ahead whenever the player has nothing to do, and that knows nothing of the thread
     * reading the file: a second of waiting for it is minutes to the player, who would give up after ten (#156).
     */
    private val player: ExoPlayer by lazy {
        made++
        val clock = FakeClock(true)
        val renderers = RenderersFactory { handler, _, listener, _, _ ->
            arrayOf(FakeAudioRenderer(clock.createHandler(handler.looper, null), listener))
        }
        val files = DefaultDataSource.Factory(context)
        val slowFiles = ResolvingDataSource.Factory(files) { spec ->
            spec.also { Thread.sleep(nextOpensAfterMs.getAndSet(0)) }
        }
        ExoPlayer.Builder(context, renderers)
            .setClock(clock)
            .setMediaSourceFactory(DefaultMediaSourceFactory(slowFiles))
            .setStuckBufferingDetectionTimeoutMs(Int.MAX_VALUE)
            .setAudioAttributes(AudioAttributes.Builder().setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true)
            .build()
    }
    private val audio = ExoWordAudio { player }
    private val word = QuranWord(2, 5, 1)

    @After
    fun tearDown() {
        if (made > 0) player.release()
    }

    /** [seconds] of silence as a constant-bitrate MP3, like the recitations: 128 kbps, 44.1 kHz, mono frames. */
    private fun silence(seconds: Int): QuranAudioUrls.AudioFile {
        val header = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0xC4.toByte())
        val frame = header + ByteArray(FRAME_BYTES - header.size)
        val file: File = folder.newFile("silence.mp3")
        file.outputStream().use { out -> repeat(seconds * FRAMES_PER_SECOND) { out.write(frame) } }
        return QuranAudioUrls.AudioFile("ar/12", file.toURI().toString())
    }

    @Test
    fun `says only the word's span of the ayah's file, then falls silent`() {
        val file = silence(seconds = 4)
        assertEquals("nothing is made before a word is tapped", 0, made)

        audio.say(word, file, 1_000L..1_800L)

        assertEquals(word, audio.saying.value)
        runMainLooperUntil { player.duration != C.TIME_UNSET }
        assertEquals(800L, player.duration)
        val clip = player.currentMediaItem?.clippingConfiguration ?: MediaItem.ClippingConfiguration.UNSET
        assertEquals(1_000L..1_800L, clip.startPositionMs..clip.endPositionMs)
        runMainLooperUntil { audio.saying.value == null }
        assertSaid()
    }

    @Test
    fun `a word whose file is slow to open is said all the same`() {
        nextOpensAfterMs.set(2_500L)

        audio.say(word, silence(seconds = 4), 1_000L..1_800L)
        runMainLooperUntil { audio.saying.value == null }

        assertSaid()
    }

    /** An error leaves silence too; its message says little without what is behind it. */
    private fun assertSaid() = player.playerError?.let { throw AssertionError("Not said: ${it.cause}", it) }

    /** As ExoPlayer pauses itself when headphones are unplugged, or a call takes over. */
    @Test
    fun `a word paused halfway is over, and can be said again`() {
        val file = silence(seconds = 4)
        audio.say(word, file, 0L..3_000L)
        player.pause()
        runMainLooperUntil { audio.saying.value == null }

        audio.say(word, file, 0L..500L)
        assertEquals(word, audio.saying.value)
        runMainLooperUntil { audio.saying.value == null && player.playbackState == Player.STATE_IDLE }
    }

    /** ExoPlayer waits out a short interruption and then goes on: too late for a word. */
    @Test
    fun `a word interrupted for a moment is over too`() {
        audio.say(word, silence(seconds = 4), 0L..3_000L)
        runMainLooperUntil { player.isPlaying }
        val shadow = shadowOf(context.getSystemService(AudioManager::class.java))
        shadow.lastAudioFocusRequest.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        runMainLooperUntil { audio.saying.value == null }
        assertEquals(Player.STATE_IDLE, player.playbackState)
    }

    @Test
    fun `another word gives way to the one tapped last`() {
        val file = silence(seconds = 4)
        audio.say(word, file, 0L..3_000L)
        audio.say(word.copy(word = 2), file, 3_000L..3_500L)

        assertEquals(word.copy(word = 2), audio.saying.value)
        runMainLooperUntil { player.duration == 500L }
        assertEquals(1, player.mediaItemCount)
    }

    @Test
    fun `a file that can't be read leaves silence, and the next word is said`() {
        audio.say(word, QuranAudioUrls.AudioFile("ar/12", "file:///nowhere.mp3"), 0L..500L)
        runMainLooperUntil { audio.saying.value == null }

        audio.say(word, silence(seconds = 1), 0L..500L)
        runMainLooperUntil { player.duration == 500L }
        assertEquals(word, audio.saying.value)
    }

    private companion object {
        /** 144 × 128 000 / 44 100, without the padding slot. */
        const val FRAME_BYTES = 417
        const val FRAMES_PER_SECOND = 39
    }
}

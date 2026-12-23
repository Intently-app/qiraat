package dev.sadakat.qiraat.wear.presentation

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dev.sadakat.qiraat.core.domain.khatm.KhatmListening
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.wear.sync.KhatmSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var player: QuranPlayer

    @Inject
    lateinit var settings: QuranSettings

    @Inject
    lateinit var khatm: KhatmSource

    @Inject
    lateinit var khatmListening: KhatmListening

    private var openNowPlaying by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openNowPlaying = wantsNowPlaying(intent?.extras)
        // Only a fresh launch resumes: a recreated activity must not restart playback paused since.
        if (savedInstanceState == null && wantsResume(intent?.extras)) resumePlayback(player)
        if (savedInstanceState == null && wantsKhatm(intent?.extras)) playTodaysKhatm()
        setContent {
            WearQuranApp(
                openNowPlayingRequest = openNowPlaying,
                onClearNowPlayingRequest = { openNowPlaying = false },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (wantsNowPlaying(intent.extras)) openNowPlaying = true
        if (wantsResume(intent.extras)) resumePlayback(player)
        if (wantsKhatm(intent.extras)) playTodaysKhatm()
    }

    private fun playTodaysKhatm() {
        lifecycleScope.launch {
            // Read again: the tile may be older than what was heard since. Nothing left opens the hub.
            val status = khatm.message()?.statusOn(LocalDate.now().toEpochDay()) ?: return@launch
            if (status.isPortionHeard) return@launch
            khatmListening.resumeOrPlay(status, settings.mode.first())
            openNowPlaying = true
        }
    }
}

/** True when the launching extras ask for Now playing (the tile's Continue action). */
internal fun wantsNowPlaying(extras: Bundle?): Boolean =
    extras?.getBoolean(WearIntents.EXTRA_OPEN_NOW_PLAYING, false) == true

/** True when the launching extras also ask to resume listening (the tile's Continue / Resume). */
internal fun wantsResume(extras: Bundle?): Boolean =
    extras?.getBoolean(WearIntents.EXTRA_RESUME_PLAYBACK, false) == true

/** True when the launching extras ask for today's Khatm portion (the Khatm tile's Play). */
internal fun wantsKhatm(extras: Bundle?): Boolean = extras?.getBoolean(WearIntents.EXTRA_PLAY_KHATM, false) == true

/** Resumes what's queued, or re-queues the saved position and plays it. The activity is in the foreground here. */
internal fun resumePlayback(player: QuranPlayer) {
    val nowPlaying = player.nowPlaying.value
    when {
        nowPlaying == null -> player.restoreLast(playWhenReady = true)
        !nowPlaying.isPlaying -> player.togglePlayPause()
    }
}

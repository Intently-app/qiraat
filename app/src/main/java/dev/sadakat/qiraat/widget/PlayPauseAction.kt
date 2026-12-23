package dev.sadakat.qiraat.widget

import android.content.ComponentName
import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.service.QuranPlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** The widget's play/pause button. */
class PlayPauseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        context.widgetEntryPoint().playPause().toggle()
}

/** Holds the playback service while a widget starts a recitation; an interface for tests. */
fun interface PlaybackServiceHold {
    suspend fun during(block: suspend () -> Unit)
}

/**
 * [PlaybackServiceHold] by a connection to the service. With the app closed Android refuses a plain start
 * from the background; a connection is allowed, and with its session there the service brings itself to the
 * foreground as playback begins.
 */
class ControllerServiceHold @Inject constructor(@param:ApplicationContext private val context: Context) :
    PlaybackServiceHold {

    override suspend fun during(block: suspend () -> Unit) {
        val token = SessionToken(context, ComponentName(context, QuranPlaybackService::class.java))
        val controller = MediaController.Builder(context, token).buildAsync().await()
        try {
            block()
        } finally {
            controller.release()
        }
    }
}

/** Plays on from where the recitation was left, or pauses it. */
class WidgetPlayPause @Inject constructor(private val player: QuranPlayer, private val service: PlaybackServiceHold) {

    suspend fun toggle() = withContext(Dispatchers.Main) {
        val playing = player.nowPlaying.value
        if (playing != null && (playing.isPlaying || playing.isBuffering)) {
            player.togglePlayPause()
            return@withContext
        }
        service.during {
            if (playing == null) player.restoreLast(playWhenReady = true) else player.togglePlayPause()
            // Until it plays the service isn't in the foreground, and only this keeps it there.
            withTimeoutOrNull(START_MS) { player.nowPlaying.first { it?.isPlaying == true } }
        }
    }

    private companion object {
        /** A tap's work must be over within ten seconds. */
        const val START_MS = 8_000L
    }
}

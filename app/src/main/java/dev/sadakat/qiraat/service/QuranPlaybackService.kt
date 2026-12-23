package dev.sadakat.qiraat.service

import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import dagger.hilt.android.AndroidEntryPoint
import dev.sadakat.qiraat.core.data.R
import javax.inject.Inject

/**
 * Keeps Quran playback alive in the background. Media3's default notification provider posts the
 * media notification for every session added to this service, with the app's mark as its small icon.
 *
 * It is also the library a car browses ([dev.sadakat.qiraat.car.ListeningLibrary]).
 *
 * The session and its player are app-scoped singletons (see MediaModule), so they are not
 * released here.
 */
@OptIn(UnstableApi::class)
@AndroidEntryPoint
class QuranPlaybackService : MediaLibraryService() {

    @Inject
    lateinit var mediaSession: MediaLibrarySession

    override fun onCreate() {
        super.onCreate() // Hilt injects here.
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply { setSmallIcon(R.drawable.ic_notification) },
        )
        // Media3 only adds a session itself when a controller connects, and the app drives its
        // player directly, so without this no notification (or foreground service) ever appears.
        addSession(mediaSession)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession.player
        if (!player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }
}

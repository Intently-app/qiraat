package dev.sadakat.qiraat.cast

import android.content.Context
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider
import com.google.android.gms.cast.framework.media.CastMediaOptions
import com.google.android.gms.cast.framework.media.NotificationOptions
import dev.sadakat.qiraat.MainActivity

/** Google's own player on the speaker, and its notification here with play, pause and stop. Named in the manifest. */
class QiraatCastOptions : OptionsProvider {

    override fun getCastOptions(context: Context): CastOptions {
        val activity = MainActivity::class.java.name
        return CastOptions.Builder()
            .setReceiverApplicationId(RECEIVER)
            .setStopReceiverApplicationWhenEndingSession(true)
            .setCastMediaOptions(
                CastMediaOptions.Builder()
                    .setNotificationOptions(NotificationOptions.Builder().setTargetActivityClassName(activity).build())
                    .build(),
            )
            .build()
    }

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null

    companion object {
        const val RECEIVER = CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID
    }
}

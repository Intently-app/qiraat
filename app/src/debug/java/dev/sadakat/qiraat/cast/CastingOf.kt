package dev.sadakat.qiraat.cast

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.cast.RemoteCastPlayer
import androidx.media3.cast.SessionAvailabilityListener
import androidx.media3.common.util.UnstableApi
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import dev.sadakat.qiraat.core.domain.player.Speaker
import dev.sadakat.qiraat.core.domain.player.SpeakerInUse
import dev.sadakat.qiraat.core.domain.player.Speakers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow

/** Casting through Google Play services; null on a phone without them. Call on the main thread. */
@OptIn(UnstableApi::class)
fun castingOf(context: Context): Casting? {
    val services = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
    if (services != ConnectionResult.SUCCESS) return null
    val player = RemoteCastPlayer.Builder(context).build()
    return Casting(CastSpeakers(context, player), player)
}

/** [Speakers] from the phone's media router. Main thread only. */
@OptIn(UnstableApi::class)
private class CastSpeakers(context: Context, private val player: RemoteCastPlayer) : Speakers {

    override val found = MutableStateFlow<List<Speaker>>(emptyList())
    override val inUse = MutableStateFlow<SpeakerInUse?>(null)

    private val router = MediaRouter.getInstance(context)
    private val selector = MediaRouteSelector.Builder()
        .addControlCategory(CastMediaControlIntent.categoryForCast(QiraatCastOptions.RECEIVER))
        .build()

    private val routes = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
        override fun onRouteSelected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) = refresh()
        override fun onRouteUnselected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) = refresh()
    }

    init {
        router.addCallback(selector, routes)
        player.setSessionAvailabilityListener(object : SessionAvailabilityListener {
            override fun onCastSessionAvailable() = refresh()
            override fun onCastSessionUnavailable() = refresh()
        })
        refresh()
    }

    private fun MediaRouter.RouteInfo.isSpeaker() = !isDefault && !isBluetooth && matchesSelector(selector)

    private fun MediaRouter.RouteInfo.asSpeaker() = Speaker(id, name)

    private fun refresh() {
        found.value =
            router.routes.filter { it.isEnabled && it.isSpeaker() }.map { it.asSpeaker() }.sortedBy { it.name }
        inUse.value = router.selectedRoute.takeIf { it.isSpeaker() }
            ?.let { SpeakerInUse(it.asSpeaker(), ready = player.isCastSessionAvailable) }
    }

    override suspend fun look() {
        router.addCallback(selector, routes, MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY)
        try {
            awaitCancellation()
        } finally {
            router.addCallback(selector, routes, 0)
        }
    }

    override fun use(speaker: Speaker) {
        router.routes.find { it.id == speaker.id }?.select()
    }

    override fun leave() = router.unselect(MediaRouter.UNSELECT_REASON_STOPPED)
}

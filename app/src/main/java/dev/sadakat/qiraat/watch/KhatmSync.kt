package dev.sadakat.qiraat.watch

import android.content.Context
import android.util.Log
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.wearable.Asset
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sadakat.qiraat.core.data.link.KhatmMessage
import dev.sadakat.qiraat.core.data.link.WearPaths
import dev.sadakat.qiraat.core.domain.khatm.KhatmTracker
import dev.sadakat.qiraat.core.domain.repository.AudioTimings
import dev.sadakat.qiraat.core.domain.repository.ListeningHistory
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.CoroutineContext

/** The Wearable call the Khatm sync makes; kept behind an interface for tests. */
fun interface KhatmSyncChannel {

    /** Leaves [message] where the watches pick it up. */
    suspend fun publish(message: KhatmMessage)
}

/** [KhatmSyncChannel] over the Wearable Data Layer. */
class WearableKhatmSyncChannel @Inject constructor(@param:ApplicationContext private val context: Context) :
    KhatmSyncChannel {

    override suspend fun publish(message: KhatmMessage) {
        val request = PutDataMapRequest.create(WearPaths.KHATM).run {
            dataMap.putAsset(WearPaths.KHATM_ASSET, Asset.createFromBytes(message.toBytes()))
            asPutDataRequest().setUrgent()
        }
        try {
            Wearable.getDataClient(context).putDataItem(request).await()
        } catch (e: ApiException) {
            // A watch that reconnects picks the item up anyway; the next change tries again.
            Log.i(TAG, "Wearable API unavailable: ${e.statusCode}")
        }
    }
}

/**
 * Keeps the watches' Khatm tile in step with the plan: its portions go out as one data item at
 * [WearPaths.KHATM] when the plan, the day or what has been heard changes (debounced: a recitation
 * changes it at every ayah), and once at start.
 */
@Singleton
class KhatmSync @Inject constructor(
    private val settings: QuranSettings,
    private val history: ListeningHistory,
    private val timings: AudioTimings,
    private val channel: KhatmSyncChannel,
) {

    @OptIn(FlowPreview::class) // debounce
    fun start(
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        background: CoroutineContext = Dispatchers.Default,
        today: () -> Long = { LocalDate.now().toEpochDay() },
    ) {
        val tracker = KhatmTracker(settings, history, timings, today, background)
        scope.launch {
            tracker.standing.debounce(PUBLISH_AFTER_MS)
                .map(KhatmMessage::of)
                .distinctUntilChanged()
                .collect(channel::publish)
        }
    }

    companion object {
        const val PUBLISH_AFTER_MS = 3_000L
    }
}

private const val TAG = "KhatmSync"

package dev.sadakat.qiraat.wear.sync

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sadakat.qiraat.core.data.link.KhatmMessage
import dev.sadakat.qiraat.core.data.link.WearPaths
import kotlinx.coroutines.tasks.await
import java.io.IOException
import javax.inject.Inject

/** Where the watch reads the phone's Khatm plan; kept behind an interface for tests. */
fun interface KhatmSource {

    /** What the phone last said of its plan; null when it never did, or it can't be read. */
    suspend fun message(): KhatmMessage?
}

/** [KhatmSource] over the Wearable Data Layer, which keeps the phone's last item on the watch. */
class WearableKhatmSource @Inject constructor(@param:ApplicationContext private val context: Context) : KhatmSource {

    override suspend fun message(): KhatmMessage? = try {
        val dataClient = Wearable.getDataClient(context)
        val asset = dataClient.getDataItems(Uri.parse("wear://*${WearPaths.KHATM}")).await().use { items ->
            items.firstOrNull()?.let { DataMapItem.fromDataItem(it).dataMap.getAsset(WearPaths.KHATM_ASSET) }
        }
        asset?.let {
            val response = dataClient.getFdForAsset(it).await()
            try {
                KhatmMessage.fromBytes(response.inputStream.readBytes())
            } finally {
                response.release()
            }
        }
    } catch (e: ApiException) {
        Log.i(TAG, "Wearable API unavailable: ${e.statusCode}")
        null
    } catch (e: IOException) {
        Log.w(TAG, "Could not read the Khatm item", e)
        null
    } catch (e: IllegalArgumentException) {
        // kotlinx.serialization's SerializationException is an IllegalArgumentException.
        Log.w(TAG, "Ignoring a malformed Khatm item", e)
        null
    }
}

private const val TAG = "WearableKhatmSource"

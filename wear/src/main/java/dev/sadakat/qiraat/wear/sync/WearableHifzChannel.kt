package dev.sadakat.qiraat.wear.sync

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.wearable.Asset
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sadakat.qiraat.core.data.link.HifzChannel
import dev.sadakat.qiraat.core.data.link.HifzMessage
import dev.sadakat.qiraat.core.data.link.WearPaths
import kotlinx.coroutines.tasks.await
import java.io.IOException
import javax.inject.Inject

/** [HifzChannel] over the Wearable Data Layer: out on [WearPaths.HIFZ_WATCH], in on [WearPaths.HIFZ]. */
class WearableHifzChannel @Inject constructor(@param:ApplicationContext private val context: Context) : HifzChannel {

    override suspend fun received(): List<HifzMessage> = try {
        val dataClient = Wearable.getDataClient(context)
        dataClient.getDataItems(Uri.parse("wear://*${WearPaths.HIFZ}")).await().use { items ->
            items.mapNotNull { dataClient.hifzMessageOf(it) }
        }
    } catch (e: ApiException) {
        Log.i(TAG, "Wearable API unavailable: ${e.statusCode}")
        emptyList()
    }

    override suspend fun publish(message: HifzMessage) {
        val request = PutDataMapRequest.create(WearPaths.HIFZ_WATCH).run {
            dataMap.putAsset(WearPaths.HIFZ_ASSET, Asset.createFromBytes(message.toBytes()))
            asPutDataRequest().setUrgent()
        }
        try {
            Wearable.getDataClient(context).putDataItem(request).await()
        } catch (e: ApiException) {
            // The next change tries again; the item itself waits for a device that is away.
            Log.i(TAG, "Wearable API unavailable: ${e.statusCode}")
        }
    }
}

/** The plan [item] carries; null, and logged, when it can't be read. */
internal suspend fun DataClient.hifzMessageOf(item: DataItem): HifzMessage? = try {
    DataMapItem.fromDataItem(item).dataMap.getAsset(WearPaths.HIFZ_ASSET)?.let { asset ->
        val response = getFdForAsset(asset).await()
        try {
            HifzMessage.fromBytes(response.inputStream.readBytes())
        } finally {
            response.release()
        }
    }
} catch (e: IOException) {
    Log.w(TAG, "Could not read the memorising item", e)
    null
} catch (e: ApiException) {
    Log.w(TAG, "Wearable API failed reading the memorising item", e)
    null
} catch (e: IllegalArgumentException) {
    // kotlinx.serialization's SerializationException is an IllegalArgumentException.
    Log.w(TAG, "Ignoring a malformed memorising item", e)
    null
}

private const val TAG = "WearableHifzChannel"

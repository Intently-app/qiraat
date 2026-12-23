package dev.sadakat.qiraat.core.data.settings

import androidx.datastore.core.DataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * [store], read and written on background threads whoever asks. A store's first read holds a lock in the
 * asker's own thread: started on the main thread while the app also blocks that thread for the settings, as it
 * does at launch, each would wait for the other for ever.
 */
internal class BackgroundDataStore<T>(private val store: DataStore<T>) : DataStore<T> {

    override val data: Flow<T> = store.data.flowOn(Dispatchers.Default)

    // One at a time: writes started together land in the order they were started.
    private val writing = Dispatchers.Default.limitedParallelism(1)

    override suspend fun updateData(transform: suspend (t: T) -> T): T =
        withContext(writing) { store.updateData(transform) }
}

package dev.sadakat.qiraat.core.data.translation

import okio.IOException

/** Fetches a text from the network. */
fun interface HttpText {

    /** @throws IOException without a network, or for any answer but a good one */
    suspend fun get(url: String): String
}

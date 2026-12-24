package dev.sadakat.qiraat.core.data.translation

import okio.IOException

/** The most a text may take, in bytes. The longest surah of any translation takes 1.5 million. */
internal const val MAX_TEXT_BYTES = 8_000_000L

/** Fetches a text from the network. */
fun interface HttpText {

    /** @throws IOException without a network, or for any answer but a good one of at most [MAX_TEXT_BYTES] */
    suspend fun get(url: String): String
}

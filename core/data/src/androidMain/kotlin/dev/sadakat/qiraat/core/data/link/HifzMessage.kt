package dev.sadakat.qiraat.core.data.link

import dev.sadakat.qiraat.core.domain.hifz.HifzPlan
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The memorising plan, on [WearPaths.HIFZ] and [WearPaths.HIFZ_WATCH]; [plan] is null when there is none. */
@Serializable
data class HifzMessage(private val encoded: String? = null) {

    constructor(plan: HifzPlan?) : this(plan?.encode())

    val plan: HifzPlan? get() = encoded?.let(HifzPlan::decode)

    fun toBytes(): ByteArray = json.encodeToString(serializer(), this).encodeToByteArray()

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** @throws IllegalArgumentException if [bytes] are not such a message, or hold a plan newer than this app. */
        fun fromBytes(bytes: ByteArray): HifzMessage {
            val message = json.decodeFromString(serializer(), bytes.decodeToString())
            require(message.encoded == null || message.plan != null) { "Malformed memorising plan" }
            return message
        }
    }
}

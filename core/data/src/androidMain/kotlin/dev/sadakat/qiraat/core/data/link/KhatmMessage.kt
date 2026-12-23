package dev.sadakat.qiraat.core.data.link

import dev.sadakat.qiraat.core.domain.khatm.KhatmPiece
import dev.sadakat.qiraat.core.domain.khatm.KhatmStanding
import dev.sadakat.qiraat.core.domain.khatm.KhatmStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Phone → watch on [WearPaths.KHATM]: the Khatm plan's portions for today and the days after, each as it
 * is if nothing more is heard before it. So a new day is right on the watch without the phone's app being
 * opened; whatever is heard sends the message anew. No days: there is no plan.
 */
@Serializable
data class KhatmMessage(val days: List<Day> = emptyList()) {

    /** One day ([day], since 1970) as a [KhatmStatus]; its pieces are `[surah, from, to]`. */
    @Serializable
    data class Day(
        val day: Long,
        val number: Int,
        val of: Int,
        val portion: List<List<Int>> = emptyList(),
        val portionHeard: Float,
        val portionLeftMs: Long,
        val goalHeard: Float,
        val left: List<List<Int>> = emptyList(),
    )

    fun toBytes(): ByteArray = json.encodeToString(serializer(), this).encodeToByteArray()

    /** The plan as it stands on [day]; null when this message doesn't reach that far. */
    fun statusOn(day: Long): KhatmStatus? = days.firstOrNull { it.day == day }?.run {
        KhatmStatus(
            day = number,
            days = of,
            portion = portion.map(::pieceOf),
            portionHeard = portionHeard,
            portionLeftMs = portionLeftMs,
            goalHeard = goalHeard,
            left = left.map(::pieceOf),
        )
    }

    companion object {
        /** How many days are sent: a watch that hasn't met its phone for longer says so instead. */
        const val DAYS = 7

        // A newer phone may say more than this watch knows.
        private val json = Json { ignoreUnknownKeys = true }

        fun of(standing: KhatmStanding?): KhatmMessage {
            if (standing == null) return KhatmMessage()
            return KhatmMessage(
                (0 until DAYS).map { ahead ->
                    val status = if (ahead == 0) standing.status else standing.inDays(ahead)
                    Day(
                        day = standing.today + ahead,
                        number = status.day,
                        of = status.days,
                        portion = status.portion.map(::numbersOf),
                        portionHeard = status.portionHeard,
                        portionLeftMs = status.portionLeftMs,
                        goalHeard = status.goalHeard,
                        left = status.left.map(::numbersOf),
                    )
                },
            )
        }

        /** @throws IllegalArgumentException if [bytes] are not such a message. */
        fun fromBytes(bytes: ByteArray): KhatmMessage {
            val message = json.decodeFromString(serializer(), bytes.decodeToString())
            require(message.days.all { day -> (day.portion + day.left).all { it.size == PIECE } }) {
                "Malformed Khatm message"
            }
            return message
        }

        private const val PIECE = 3

        private fun numbersOf(piece: KhatmPiece) = listOf(piece.surah, piece.from, piece.to)

        private fun pieceOf(numbers: List<Int>) = numbers.let { (surah, from, to) -> KhatmPiece(surah, from, to) }
    }
}

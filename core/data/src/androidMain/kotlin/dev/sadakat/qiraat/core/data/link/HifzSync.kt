package dev.sadakat.qiraat.core.data.link

import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** How one device's copy of the memorising plan reaches the other; kept behind an interface for tests. */
interface HifzChannel {

    /** What the other side left here last (several watches, several messages). */
    suspend fun received(): List<HifzMessage>

    /** Leaves [message] where the other side picks it up. */
    suspend fun publish(message: HifzMessage)
}

/**
 * Keeps the phone's and the watch's copies of the memorising plan in step. Each device marks its own copy,
 * also when the other is away, and sends it on every change; the copies are merged (`HifzPlan.mergedWith`).
 * The plan itself is the phone's: only there is it made, changed or ended.
 */
class HifzSync(private val settings: QuranSettings, private val channel: HifzChannel, private val side: Side) {

    /** The device this runs on. */
    enum class Side { PHONE, WATCH }

    @OptIn(FlowPreview::class) // debounce
    fun start(scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)) {
        scope.launch {
            // Whatever came while the app was away.
            channel.received().forEach { receive(it) }
            settings.hifzPlan.debounce(PUBLISH_AFTER_MS).collect { channel.publish(HifzMessage(it)) }
        }
    }

    /** Takes in the other side's copy. */
    suspend fun receive(message: HifzMessage) {
        val mine = settings.hifzPlan.first()
        val theirs = message.plan
        val merged = when (side) {
            Side.PHONE -> if (theirs == null) mine else mine?.mergedWith(theirs)
            Side.WATCH -> if (mine == null) theirs else theirs?.mergedWith(mine)
        }
        if (merged != mine) settings.setHifzPlan(merged)
    }

    companion object {
        const val PUBLISH_AFTER_MS = 2_000L
    }
}

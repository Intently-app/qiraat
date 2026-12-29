package dev.sadakat.qiraat.shared.presentation.reader

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.presentation.components.ClearOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Follow-along: the reader's list keeps the reciting ayah in the upper third of the screen, like
 * lyrics, and in an ayah taller than the screen the line being recited, until the user scrolls
 * somewhere else; the jump chip, or tapping an ayah, resumes it.
 */
@Stable
class FollowAlongState(following: Boolean = true) {

    /** True while the list should keep the reciting ayah in view on its own. */
    var following: Boolean by mutableStateOf(following)
        private set

    /** The line being recited, or the meaning being read aloud, where the page has it. */
    internal var voiced: Voiced? by mutableStateOf(null)

    private var moves by mutableIntStateOf(0)

    /** While the list is on its way to an ayah: its line has to wait. */
    internal val isMoving: Boolean get() = moves > 0

    internal suspend fun whileMoving(move: suspend () -> Unit) {
        moves++
        try {
            move()
        } finally {
            moves--
        }
    }

    fun pause() {
        following = false
    }

    fun resume() {
        following = true
        left = null
    }

    /** The recited ayah, once another one is tapped: it may be heard a moment longer, but no longer moves the list. */
    private var left: Int? by mutableStateOf(null)

    /** Follows again from the [tapped] ayah on, in place of the [playing] one. */
    internal fun resumeFrom(tapped: Int, playing: Int?) {
        resume()
        left = playing.takeIf { it != tapped }
    }

    /** Whether the list goes along with [ayah], the one being recited. */
    internal fun follows(ayah: Int): Boolean = following && ayah != left

    /** Follows the recited ayah again where the tapped one doesn't begin, as without a network. */
    internal suspend fun waitForTapped() = snapshotFlow { left }.collectLatest {
        if (it == null) return@collectLatest
        delay(BEGINS_WITHIN_MS)
        left = null
    }

    /** To begin with [playing]; what was kept of another ayah is over. */
    internal fun begin(playing: Int?) {
        if (voiced?.ayah != playing) voiced = null
        if (left != playing) left = null
    }

    /** Attach to the list; any user drag means the reader wants to read somewhere else. */
    val userDragObserver = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source == NestedScrollSource.UserInput) pause()
            return Offset.Zero
        }
    }

    companion object {
        /** How long a tapped ayah may take to load, before it counts as not coming. */
        private const val BEGINS_WITHIN_MS = 5_000L

        /** Someone who scrolled away is still reading there after a look at the player. */
        val Saver: Saver<FollowAlongState, Boolean> = Saver(save = { it.following }, restore = ::FollowAlongState)
    }
}

/** What is heard of an [ayah], and where it stands in that ayah's item. */
internal data class Voiced(val ayah: Int, val bounds: Rect)

/** List index of the reciting [ayah]; the basmala (ayah 0) is the header itself. */
internal fun recitingAyahIndex(headerCount: Int, ayah: Int): Int = if (ayah < 1) 0 else headerCount + ayah - 1

/** Where the reciting ayah's top settles: this far down the list's height, the lyrics line. */
internal const val LYRICS_LINE = 0.26f

/**
 * Scrolls [listState] so the reciting [ayah]'s item sits on the lyrics line: a glide, or a jump if
 * not [animate].
 */
internal suspend fun LazyListState.scrollToReciting(headerCount: Int, ayah: Int, animate: Boolean) {
    val index = recitingAyahIndex(headerCount, ayah)
    val offset = -(layoutInfo.viewportSize.height * LYRICS_LINE).toInt()
    if (animate) animateScrollToItem(index, offset) else scrollToItem(index, offset)
}

/** The height between what covers the list at the top and at the bottom. */
private val LazyListState.clearHeight: Float
    get() = with(layoutInfo) { viewportSize.height - beforeContentPadding - afterContentPadding }.toFloat()

/** Where [voiced] stands between what covers the list at the top and at the bottom, if its item is laid out. */
internal fun LazyListState.placeOf(voiced: Voiced, headerCount: Int): Rect? {
    val index = recitingAyahIndex(headerCount, voiced.ayah)
    val item = layoutInfo.visibleItemsInfo.find { it.index == index } ?: return null
    return voiced.bounds.translate(0f, item.offset.toFloat())
}

/** Whether nothing of [voiced] can be seen, though its ayah can. */
internal fun LazyListState.isOutOfSight(voiced: Voiced, headerCount: Int): Boolean {
    val place = placeOf(voiced, headerCount) ?: return false
    return place.bottom <= 0f || place.top >= clearHeight
}

/** Glides, or jumps if not [animate], until [voiced] is clear of what covers the list; not at all if it is. */
internal suspend fun LazyListState.scrollToVoiced(voiced: Voiced, headerCount: Int, clear: ClearOf, animate: Boolean) {
    val place = placeOf(voiced, headerCount) ?: return
    val line = layoutInfo.viewportSize.height * LYRICS_LINE - layoutInfo.beforeContentPadding
    val distance = clear.scrollOnto(line, place, clearHeight)
    if (distance == 0f) return
    if (animate) animateScrollBy(distance) else scrollBy(distance)
}

/**
 * The follow-along state of one reader list: while following (and the setting allows it), each
 * new reciting ayah glides onto the lyrics line (jumps there, with Reduce motion), and so does a
 * line of it that would run out of the [clear] part of the screen; a user drag cancels that scroll and
 * pauses following. While [held], the list stays where the reader was opened.
 */
@Composable
internal fun rememberFollowAlongState(
    listState: LazyListState,
    headerCount: Int,
    playingAyah: Int?,
    enabled: Boolean,
    clear: ClearOf,
    held: Boolean = false,
): FollowAlongState {
    val state = rememberSaveable(saver = FollowAlongState.Saver) { FollowAlongState() }
    val currentEnabled by rememberUpdatedState(enabled)
    val currentClear by rememberUpdatedState(clear)
    val glide = !Celestial.reduceMotion
    LaunchedEffect(state) { state.waitForTapped() }
    LaunchedEffect(playingAyah, headerCount, held) {
        state.begin(playingAyah)
        val ayah = playingAyah ?: return@LaunchedEffect
        if (held) return@LaunchedEffect
        if (currentEnabled && state.follows(ayah)) {
            val scroll = launch {
                state.whileMoving { listState.scrollToReciting(headerCount, ayah, animate = glide) }
            }
            // A drag mid-flight must win over the auto-scroll, not fight it.
            launch {
                snapshotFlow { state.following }.first { !it }
                scroll.cancel()
            }
        }
        // Once there, line by line. A drag takes the list from this too.
        snapshotFlow {
            state.voiced?.takeIf { it.ayah == ayah && currentEnabled && state.follows(ayah) && !state.isMoving }
        }.collectLatest { voiced ->
            if (voiced != null) listState.scrollToVoiced(voiced, headerCount, currentClear, animate = glide)
        }
    }
    return state
}

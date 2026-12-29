package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.shared.designsystem.Celestial
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Where Quran text taller than its place scrolls along with its recitation. The box that holds it takes [scrolling],
 * and the text [topEdge]: an edge fades where there is more past it, and lines leave there as a whole. What in the
 * text asks to be seen is told to [onAsk], by where it stands in the whole of the text.
 */
internal class FollowedText(scroll: ScrollState, density: Density, byHand: Boolean, onAsk: (Rect) -> Unit) {
    private var top by mutableFloatStateOf(0f)
    private val faded = with(density) { EDGE_FADE.toPx() } / 3

    val scrolling: Modifier = Modifier
        .onGloballyPositioned { top = it.positionInRoot().y }
        .fadeWhereMore(scroll)
        .verticalScroll(scroll, enabled = byHand)
        .keepsInViewItself(onAsk)

    /** Down the window: what is above it can hardly be seen. */
    val topEdge: () -> Float = { top + faded }
}

/** A [FollowedText] that takes no drags. Its owner scrolls it to what is [onAsk]. */
@Composable
internal fun rememberFollowedText(scroll: ScrollState, onAsk: (Rect) -> Unit): FollowedText {
    val density = LocalDensity.current
    val asked by rememberUpdatedState(onAsk)
    return remember(scroll, density) { FollowedText(scroll, density, byHand = false) { asked(it) } }
}

/**
 * Keeps what is recited or read aloud in [content] whole and clear of the faded edges, with the marks of the Arabic
 * in [style], and [linesAhead] of it in sight below where there is room.
 */
@Composable
internal fun FollowRecitation(
    style: TextStyle,
    linesAhead: Int = 1,
    scroll: ScrollState = rememberScrollState(),
    content: @Composable (FollowedText) -> Unit,
) {
    val clear = rememberClearOf(style, linesAhead)
    val still = Celestial.reduceMotion
    val glide = remember(scroll, clear, still) { Glide(scroll, clear, still) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    content(
        remember(scroll, density, glide) {
            FollowedText(scroll, density, byHand = true) { asked -> scope.launch { glide.onto(asked) } }
        },
    )
}

/**
 * Scrolls to what asks to be seen: straight to a goal worked out once. Compose's own way there works it out again in
 * every frame, a frame late: after a long way it ran past the goal, and where the text ends it stayed there.
 */
private class Glide(private val scroll: ScrollState, private val clear: ClearOf, private val still: Boolean) {
    private var goal: Int? = null

    suspend fun onto(asked: Rect) {
        val on = clear.distance(asked.top - scroll.value, asked.height, scroll.viewportSize.toFloat())
        val next = (scroll.value + on).roundToInt().coerceIn(0, scroll.maxValue)
        // Every word of a line asks for the same.
        if (next == goal || next == scroll.value) return
        goal = next
        try {
            if (still) scroll.scrollTo(next) else scroll.animateScrollTo(next)
        } finally {
            if (goal == next) goal = null
        }
    }
}

/** [ClearOf] the faded edges, each [edge] tall, for Arabic in [style], with [linesAhead] of it. */
@Composable
internal fun rememberClearOf(style: TextStyle, linesAhead: Int, edge: Dp = EDGE_FADE): ClearOf {
    val marks = lowMarksRoom(style)
    val density = LocalDensity.current
    return remember(density, marks, style, linesAhead, edge) {
        with(density) { ClearOf(edge.toPx(), marks.toPx(), linesAhead * style.lineHeight.toPx()) }
    }
}

/** Brings what stands here into the view of the box it scrolls in, once it is [read] aloud. */
@Composable
internal fun InViewWhile(read: Boolean, content: @Composable (Modifier) -> Unit) {
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(read) {
        if (!read) return@LaunchedEffect
        // Placed by then: a request before that would name the wrong spot.
        withFrameNanos {}
        requester.bringIntoView()
    }
    content(Modifier.bringIntoViewRequester(requester))
}

/**
 * Hears what in here asks to be brought into view, and tells [onAsk] where that stands in here. Nothing around it
 * hears of it, such as a feed whose pages this is one of.
 */
internal fun Modifier.keepsInViewItself(onAsk: (Rect) -> Unit): Modifier = this then InViewElement(onAsk)

private data class InViewElement(val onAsk: (Rect) -> Unit) : ModifierNodeElement<InViewNode>() {
    override fun create() = InViewNode(onAsk)

    override fun update(node: InViewNode) {
        node.onAsk = onAsk
    }
}

private class InViewNode(var onAsk: (Rect) -> Unit) :
    Modifier.Node(),
    BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) {
        val bounds = boundsProvider() ?: return
        if (!isAttached || !childCoordinates.isAttached) return
        onAsk(bounds.translate(requireLayoutCoordinates().localPositionOf(childCoordinates, Offset.Zero)))
    }
}

/**
 * Brings what is recited or read aloud fully out of the faded [edge]s, with the [marks] that hang below it, and what
 * comes [ahead] as far as there is room; from its beginning, if it is too tall.
 */
internal class ClearOf(private val edge: Float, private val marks: Float, private val ahead: Float = 0f) {
    /** How far to scroll, in a view of [height], what begins at [top] of it and is [tall]; nothing if it is clear. */
    fun distance(top: Float, tall: Float, height: Float): Float {
        val spare = height - tall - marks - 2 * edge
        val above = top - edge
        val below = above - spare + ahead.coerceIn(0f, spare.coerceAtLeast(0f))
        return when {
            above < 0f || spare < 0f -> above
            below > 0f -> below
            else -> 0f
        }
    }

    /**
     * How far to scroll so that what is [voiced] in a view of [height] is clear: nothing if it is, else until it
     * begins at [line], or as much higher as it takes to show all of it.
     */
    fun scrollOnto(line: Float, voiced: Rect, height: Float): Float {
        if (distance(voiced.top, voiced.height, height) == 0f) return 0f
        val highest = height - edge - marks - voiced.height
        return voiced.top - minOf(line, highest).coerceAtLeast(edge)
    }

    /** Where a text is scrolled to in a view of [height]: to [start], or as far on as shows [voiced] in it. */
    fun scrollFor(start: Int, voiced: Rect?, height: Int): Int {
        if (voiced == null) return start
        val on = distance(voiced.top - start, voiced.height, height.toFloat())
        return start + on.coerceAtLeast(0f).roundToInt()
    }
}

/** Fades the top or bottom edge that [scroll] can still move past; a text that fits is left as it is. */
private fun Modifier.fadeWhereMore(scroll: ScrollState): Modifier = this
    .graphicsLayer {
        compositingStrategy = if (scroll.maxValue > 0) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }
    .drawWithContent {
        drawContent()
        val edge = EDGE_FADE.toPx()
        val clearToSolid = listOf(Color.Transparent, Color.Black)
        if (scroll.canScrollBackward) {
            drawRect(Brush.verticalGradient(clearToSolid, 0f, edge), blendMode = BlendMode.DstIn)
        }
        if (scroll.canScrollForward) {
            val bottom = Brush.verticalGradient(clearToSolid.reversed(), size.height - edge, size.height)
            drawRect(bottom, blendMode = BlendMode.DstIn)
        }
    }

internal val EDGE_FADE = 36.dp

package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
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
import kotlin.math.roundToInt

/**
 * Where Quran text taller than its place scrolls along with its recitation. The box that holds it takes [scrolling],
 * and the text [topEdge]: an edge fades where there is more past it, and lines leave there as a whole.
 */
internal class FollowedText(scroll: ScrollState, density: Density, byHand: Boolean) {
    private var top by mutableFloatStateOf(0f)
    private val faded = with(density) { EDGE_FADE.toPx() } / 3

    val scrolling: Modifier = Modifier
        .onGloballyPositioned { top = it.positionInRoot().y }
        .fadeWhereMore(scroll)
        .verticalScroll(scroll, enabled = byHand)

    /** Down the window: what is above it can hardly be seen. */
    val topEdge: () -> Float = { top + faded }
}

/** A [FollowedText] that scrolls itself, or [byHand] too. */
@Composable
internal fun rememberFollowedText(scroll: ScrollState, byHand: Boolean = true): FollowedText {
    val density = LocalDensity.current
    return remember(scroll, density, byHand) { FollowedText(scroll, density, byHand) }
}

/**
 * Keeps what is recited or read aloud in [content] whole and clear of the faded edges, with the marks of the Arabic
 * in [style], and [linesAhead] of it in sight below where there is room.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FollowRecitation(
    style: TextStyle,
    linesAhead: Int = 1,
    scroll: ScrollState = rememberScrollState(),
    content: @Composable (FollowedText) -> Unit,
) {
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberClearOf(style, linesAhead)) {
        content(rememberFollowedText(scroll))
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
 * Hears what in here asks to be brought into view, and tells [onAsked] where that stands in here. Nothing around it
 * hears of it, such as a feed whose pages this is one of.
 */
internal fun Modifier.keepsInViewItself(onAsked: (Rect) -> Unit): Modifier = this then InViewElement(onAsked)

private data class InViewElement(val onAsked: (Rect) -> Unit) : ModifierNodeElement<InViewNode>() {
    override fun create() = InViewNode(onAsked)

    override fun update(node: InViewNode) {
        node.onAsked = onAsked
    }
}

private class InViewNode(var onAsked: (Rect) -> Unit) :
    Modifier.Node(),
    BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) {
        val bounds = boundsProvider() ?: return
        if (!isAttached || !childCoordinates.isAttached) return
        onAsked(bounds.translate(requireLayoutCoordinates().localPositionOf(childCoordinates, Offset.Zero)))
    }
}

/**
 * Brings what is recited or read aloud fully out of the faded [edge]s, with the [marks] that hang below it, and what
 * comes [ahead] as far as there is room; from its beginning, if it is too tall.
 */
@OptIn(ExperimentalFoundationApi::class)
internal class ClearOf(private val edge: Float, private val marks: Float, private val ahead: Float = 0f) :
    BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val spare = containerSize - size - marks - 2 * edge
        val above = offset - edge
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
        if (calculateScrollDistance(voiced.top, voiced.height, height) == 0f) return 0f
        val highest = height - edge - marks - voiced.height
        return voiced.top - minOf(line, highest).coerceAtLeast(edge)
    }

    /** Where a text is scrolled to in a view of [height]: to [start], or as far on as shows [voiced] in it. */
    fun scrollFor(start: Int, voiced: Rect?, height: Int): Int {
        if (voiced == null) return start
        val on = calculateScrollDistance(voiced.top - start, voiced.height, height.toFloat())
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

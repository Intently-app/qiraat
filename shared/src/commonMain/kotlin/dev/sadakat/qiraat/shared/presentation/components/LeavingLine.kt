package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.TextUnit
import kotlin.math.roundToInt

/** The line that is leaving at the top edge, from [start] to [end], and how much of its ink it has left. */
internal data class LeavingLine(val start: Int, val end: Int, val ink: Float)

/** Where a text with [modifier] stands against the [edge] it leaves at as it scrolls; no edge, and no line leaves. */
internal class LeavingEdge(private val edge: (() -> Float)?) {
    private var top by mutableFloatStateOf(0f)

    val modifier: Modifier =
        if (edge == null) Modifier else Modifier.onGloballyPositioned { top = it.positionInRoot().y }

    fun line(layout: TextLayoutResult?, recited: Int?): LeavingLine? =
        if (edge == null || layout == null) null else leavingLine(layout, edge() - top, recited)

    /** For a word over its meaning, in letters of [size]: both fade as one, [except] while it is recited. */
    fun fading(size: TextUnit, except: Boolean): Modifier = if (edge == null) {
        Modifier
    } else {
        Modifier.graphicsLayer {
            // What reaches out of the word's own box, as marks do, is not cut off.
            compositingStrategy = CompositingStrategy.ModulateAlpha
            alpha = if (except) 1f else ((top - edge()) / (LEAVING_EM * size.toPx())).coerceIn(0f, 1f)
        }
    }
}

@Composable
internal fun rememberLeavingEdge(edge: (() -> Float)?): LeavingEdge = remember(edge) { LeavingEdge(edge) }

/**
 * The first line still in sight when the text's top [cut] pixels are past the edge. It fades as its marks come near
 * the edge, all of it at once, so that no letters show without their marks and no marks without their letters. The
 * line with the word at [recited] never does.
 */
internal fun leavingLine(layout: TextLayoutResult, cut: Float, recited: Int?): LeavingLine {
    val em = with(layout.layoutInput) { with(density) { style.fontSize.toPx() } }
    for (line in 0 until layout.lineCount) {
        val start = layout.getLineStart(line)
        val end = layout.getLineEnd(line)
        val marks = layout.getLineBaseline(line) - PILL_ASCENT_EM * em
        val ink = if (recited in start until end) 1f else ((marks - cut) / (LEAVING_EM * em)).coerceIn(0f, 1f)
        // In steps: each one draws the text anew.
        val step = (ink * LEAVING_STEPS).roundToInt()
        if (step > 0) return LeavingLine(start, end, step.toFloat() / LEAVING_STEPS)
    }
    return layout.layoutInput.text.length.let { LeavingLine(it, it, 0f) }
}

/** This ink for what stands at [start], when [line] is on its way out. */
internal fun Color.leaving(start: Int, line: LeavingLine?): Color = when {
    line == null || start >= line.end -> this
    start < line.start -> Color.Transparent
    else -> copy(alpha = alpha * line.ink)
}

/** How far a line moves from its first loss of ink to the last, in ems. */
private const val LEAVING_EM = 0.5f
private const val LEAVING_STEPS = 8

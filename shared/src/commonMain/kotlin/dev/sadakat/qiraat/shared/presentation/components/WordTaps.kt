package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density

/** What a finger on an ayah's Arabic does: on a word (by index), beside the words, and held down. */
class WordTaps(val onWord: (word: Int) -> Unit, val onBeside: () -> Unit = {}, val onLongPress: () -> Unit = {})

/** The word under a finger at [at], or the nearest on its line if it is no further than a word's gap; else null. */
internal fun wordAt(layout: TextLayoutResult, words: List<IntRange>, at: Offset, fontSizePx: Float): Int? {
    val line = layout.getLineForVerticalPosition(at.y)
    val lineChars = layout.getLineStart(line) until layout.getLineEnd(line)
    return words.withIndex()
        .filter { (_, range) -> range.first <= lineChars.last && range.last >= lineChars.first }
        .mapNotNull { (index, range) ->
            wordPills(layout, range, fontSizePx)
                .filter { layout.getLineForVerticalPosition(it.center.y) == line }
                .minOfOrNull { maxOf(it.left - at.x, at.x - it.right, 0f) }
                ?.let { away -> index to away }
        }
        .minByOrNull { (_, away) -> away }
        ?.takeIf { (_, away) -> away <= fontSizePx * TAP_REACH_EM }
        ?.first
}

/** How far beside a word's pill a tap still means it, in ems. */
private const val TAP_REACH_EM = 0.5f

/** Answers [taps], the word being the one [wordAt] finds under the finger. */
@Composable
internal fun Modifier.wordTaps(key: Any, taps: WordTaps, wordAt: Density.(Offset) -> Int?): Modifier {
    // The pointer moves on while a finger is down: a new lambda must not end its gesture.
    val current by rememberUpdatedState(taps)
    val find by rememberUpdatedState(wordAt)
    return pointerInput(key) {
        detectTapGestures(
            onTap = { at -> find(at)?.let { current.onWord(it) } ?: current.onBeside() },
            onLongPress = { current.onLongPress() },
        )
    }
}

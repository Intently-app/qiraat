package dev.sadakat.qiraat.wear.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How much room to leave under Quran text in [style], an item of a list, for the marks that hang below its last
 * line: else the next item, a meaning or a button, covers them.
 */
@Composable
internal fun lowMarksRoom(style: TextStyle): Dp =
    with(LocalDensity.current) { (style.fontSize * MARKS_BELOW_EM).toDp() } - LIST_GAP

/** What a TransformingLazyColumn leaves between its items anyway. */
private val LIST_GAP = 4.dp

/** More than any word of the Quran's marks hang below its line in Amiri Quran, in ems (0.625). */
private const val MARKS_BELOW_EM = 0.7f

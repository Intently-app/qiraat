package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer

/**
 * Arabic [text] with some letters in other colours ([tints]). They are painted through a mask, never as spans:
 * Android shapes a word in pieces where a span begins inside it, and Amiri Quran's letters then lose their
 * joins (lam-alef falls apart) and their marks move. Each line is drawn by itself, as the low marks of one
 * reach in among the high marks of the next: a mask over both would colour both.
 */
@Composable
internal fun TintedText(
    text: AnnotatedString,
    tints: List<LetterTint>,
    style: TextStyle,
    modifier: Modifier = Modifier,
    onTextLayout: (TextLayoutResult) -> Unit = {},
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val measurer = rememberTextMeasurer(cacheSize = LINES_KEPT)
    val tinted = if (tints.isEmpty()) {
        Modifier
    } else {
        Modifier.drawWithCache {
            // A layout of the previous text can outlive it by a frame.
            val textLayout = layout?.takeIf { it.layoutInput.text.text == text.text }
                ?: return@drawWithCache onDrawWithContent { drawContent() }
            val lines = (0 until textLayout.lineCount).map { tintedLine(textLayout, it, tints, measurer) }
            onDrawWithContent { lines.forEach { drawLine(it) } }
        }
    }
    BasicText(
        text = text,
        modifier = modifier.then(tinted),
        style = style,
        onTextLayout = {
            layout = it
            onTextLayout(it)
        },
    )
}

/** One line of a text by itself: where it stands, as it is, without its own colours, and the tints' masks. */
private class TintedLine(
    val at: Offset,
    val text: TextLayoutResult,
    val plain: TextLayoutResult,
    val masks: Map<Color, Path>,
) {
    val tinted = Path().apply { masks.values.forEach { addPath(it) } }
}

private fun tintedLine(
    layout: TextLayoutResult,
    line: Int,
    tints: List<LetterTint>,
    measurer: TextMeasurer,
): TintedLine {
    val start = layout.getLineStart(line)
    val end = layout.getLineEnd(line, visibleEnd = true)
    val words = layout.layoutInput.text.subSequence(start, end)
    val style = layout.layoutInput.style
    val text = measurer.measure(words, style, softWrap = false)
    val masks = tints.filter { it.start < end && it.end > start }.groupBy { it.color }.mapValues { (_, letters) ->
        Path().apply {
            for (tint in letters) {
                addPath(lettersPath(text, maxOf(tint.start, start) - start, minOf(tint.end, end) - start))
            }
        }
    }
    val at = Offset(
        x = if (words.isEmpty()) 0f else layout.getBoundingBox(start).right - text.getBoundingBox(0).right,
        y = layout.getLineBaseline(line) - text.firstBaseline,
    )
    // Its own colours would win over the tint.
    val plain = if (masks.isEmpty()) text else measurer.measure(words.text, style, softWrap = false)
    return TintedLine(at, text, plain, masks)
}

private fun DrawScope.drawLine(line: TintedLine) = translate(line.at.x, line.at.y) {
    if (line.masks.isEmpty()) {
        drawText(line.text)
    } else {
        clipPath(line.tinted, ClipOp.Difference) { drawText(line.text) }
        for ((color, mask) in line.masks) clipPath(mask) { drawText(line.plain, color = color) }
    }
}

/**
 * Where the letters from [start] until [end] of a [line] are drawn, with all that stands over and under them.
 * When they begin with a mark (a tanween, a small alef) its letter isn't meant: of that one only the room
 * above it, or below, where the mark is.
 */
internal fun lettersPath(line: TextLayoutResult, start: Int, end: Int): Path {
    val text = line.layoutInput.text.text
    val path = Path()
    var from = start
    // A pause sign can wrap to the start of a line, away from its letter.
    val letter = (start downTo 0).firstOrNull { !text[it].isMark() }
    if (letter != null && letter < start) {
        from = text.letterEnd(letter)
        path.addRect(markRoom(line, letter, from, text[start]))
    }
    val until = text.letterEnd(end - 1)
    if (from < until) {
        val letters = line.getPathForRange(from, until).getBounds()
        path.addRect(Rect(letters.left, letters.top - line.em, letters.right, letters.bottom + line.em))
    }
    return path
}

/** The room of [mark] over, or under, the letter of a [line] from [letter] until [end]. */
private fun markRoom(line: TextLayoutResult, letter: Int, end: Int, mark: Char): Rect {
    val em = line.em
    val baseline = line.firstBaseline
    val bounds = line.getPathForRange(letter, end).getBounds()
    if (mark in LOW_MARKS) return Rect(bounds.left, baseline + LOW_EM * em, bounds.right, bounds.bottom + em)
    val height = if (line.layoutInput.text.text[letter] in TALL_LETTERS) OVER_TALL_EM else OVER_LOW_EM
    // A small alef stands after its letter, to the left of it.
    val left = if (mark == SMALL_ALEF) bounds.left - SMALL_ALEF_EM * em else bounds.left
    return Rect(left, bounds.top - em, bounds.right, baseline - height * em)
}

/** The text's size in pixels: marks can stand this far outside a line's own box, but no further. */
private val TextLayoutResult.em get() = with(layoutInput.density) { layoutInput.style.fontSize.toPx() }

private fun Char.isMark() = category == CharCategory.NON_SPACING_MARK

/** The end of the letter at [index] with its marks. */
private fun String.letterEnd(index: Int): Int = (index + 1..lastIndex).firstOrNull { !this[it].isMark() } ?: length

/** Lines kept laid out, as it is and plain: when the pointer moves on, only the lines it leaves and enters change. */
private const val LINES_KEPT = 64

private const val SMALL_ALEF = '\u0670'

/** Kasratan, kasra and the small meem below. */
private const val LOW_MARKS = "\u064D\u0650\u06ED"
private const val TALL_LETTERS = "\u0627\u0671\u0623\u0622\u0644\u0643\u0637\u0638"

/** How far from the baseline marks begin, in ems: under a letter, over a low one, over a tall one. */
private const val LOW_EM = 0.12f
private const val OVER_LOW_EM = 0.55f
private const val OVER_TALL_EM = 0.9f
private const val SMALL_ALEF_EM = 0.2f

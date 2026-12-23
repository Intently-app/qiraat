package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer

/**
 * Arabic [text] with some letters in other colours ([tints]). They are painted through a mask over the whole
 * text, never as spans: Android shapes a word in pieces where a span begins inside it, and Amiri Quran's
 * letters then lose their joins (lam-alef falls apart) and their marks move.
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
    val measurer = rememberTextMeasurer(cacheSize = 1)
    val tinted = if (tints.isEmpty()) {
        Modifier
    } else {
        Modifier.drawWithCache {
            // A layout of the previous text can outlive it by a frame.
            val textLayout = layout?.takeIf { it.layoutInput.text.text == text.text }
                ?: return@drawWithCache onDrawWithContent { drawContent() }
            val masks = tints.groupBy { it.color }.mapValues { (_, letters) ->
                Path().apply { letters.forEach { addPath(lettersPath(textLayout, it.start, it.end)) } }
            }
            val all = Path().apply { masks.values.forEach { addPath(it) } }
            // Without the text's own colours, which would win over the tint.
            val plain = measurer.measure(
                text = AnnotatedString(text.text),
                style = textLayout.layoutInput.style,
                constraints = textLayout.layoutInput.constraints,
            )
            onDrawWithContent {
                clipPath(all, ClipOp.Difference) { this@onDrawWithContent.drawContent() }
                for ((color, mask) in masks) clipPath(mask) { drawText(plain, color = color) }
            }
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

/**
 * Where the letters from [start] until [end] are drawn. When they begin with a mark (a tanween, a small alef)
 * its letter isn't meant: of that one only the room above it, or below, where the mark is.
 */
internal fun lettersPath(layout: TextLayoutResult, start: Int, end: Int): Path {
    val text = layout.layoutInput.text.text
    val path = Path()
    var from = start
    if (text[start].isMark()) {
        val letter = (start downTo 0).first { !text[it].isMark() }
        from = text.letterEnd(letter)
        path.addRect(markRoom(layout, letter, from, text[start]))
    }
    val until = text.letterEnd(end - 1)
    if (from < until) path.addPath(layout.getPathForRange(from, until))
    return path
}

/** The room of [mark] over, or under, the letter from [letter] until [end]. */
private fun markRoom(layout: TextLayoutResult, letter: Int, end: Int, mark: Char): Rect {
    val em = with(layout.layoutInput.density) { layout.layoutInput.style.fontSize.toPx() }
    val line = layout.getLineForOffset(letter)
    val baseline = layout.getLineBaseline(line)
    val bounds = layout.getPathForRange(letter, end).getBounds()
    if (mark in LOW_MARKS) return Rect(bounds.left, baseline + LOW_EM * em, bounds.right, layout.getLineBottom(line))
    val height = if (layout.layoutInput.text.text[letter] in TALL_LETTERS) OVER_TALL_EM else OVER_LOW_EM
    // A small alef stands after its letter, to the left of it.
    val left = if (mark == SMALL_ALEF) bounds.left - SMALL_ALEF_EM * em else bounds.left
    return Rect(left, layout.getLineTop(line), bounds.right, baseline - height * em)
}

private fun Char.isMark() = category == CharCategory.NON_SPACING_MARK

/** The end of the letter at [index] with its marks. */
private fun String.letterEnd(index: Int): Int = (index + 1..lastIndex).firstOrNull { !this[it].isMark() } ?: length

private const val SMALL_ALEF = '\u0670'

/** Kasratan, kasra and the small meem below. */
private const val LOW_MARKS = "\u064D\u0650\u06ED"
private const val TALL_LETTERS = "\u0627\u0671\u0623\u0622\u0644\u0643\u0637\u0638"

/** How far from the baseline marks begin, in ems: under a letter, over a low one, over a tall one. */
private const val LOW_EM = 0.12f
private const val OVER_LOW_EM = 0.55f
private const val OVER_TALL_EM = 0.9f
private const val SMALL_ALEF_EM = 0.2f

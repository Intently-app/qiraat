package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.model.ArabicWords
import dev.sadakat.qiraat.core.domain.model.TajweedMark
import dev.sadakat.qiraat.core.domain.model.within
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.TajweedColors

/** The word the pointer marks, recited or said on its own; null for none. */
private val WordPointer.marked: Int?
    get() = when (this) {
        is WordPointer.Reciting -> word
        is WordPointer.Saying -> word
        WordPointer.Off, WordPointer.Translating -> null
    }

/** The word pointer's inks: recited words, the word on the pill, words to come, and the pill. */
private class PointerInk(
    val recited: Color,
    val current: Color,
    val upcoming: Color,
    val pill: Color,
    val tajweed: TajweedColors,
)

@Composable
private fun pointerInk(): PointerInk {
    val colors = Celestial.colors
    return PointerInk(
        recited = colors.arabic,
        current = colors.onAccent,
        upcoming = colors.arabicUpcoming,
        pill = colors.accent,
        tajweed = colors.tajweed,
    )
}

/**
 * An ayah's Arabic with the word pointer: words already recited in full ink, the word being recited
 * on a gold pill, words still to come quieter. While the translation is read the whole Arabic steps
 * back. The current word is left out of the text and drawn on its pill behind it; only colours change, so
 * the text never reflows as the pointer moves. A mark above the pill, as every pause sign is, keeps the text's own ink:
 * a pill tall enough for it would cover the line above.
 *
 * With [keepCurrentLineInView], the line holding the current word is scrolled into view by the
 * nearest scrolling parent (long ayahs outgrow the screen). With [taps] the text answers taps word by word.
 * Letters under a mark of [tajweed] take its rule's colour, quieter in words to come; on the pill all are one ink.
 * With [topEdge], how far down the window the text goes out of sight as it scrolls, each line leaves there as a whole.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecitedArabicText(
    text: String,
    pointer: WordPointer,
    style: TextStyle,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Right,
    keepCurrentLineInView: Boolean = false,
    taps: WordTaps? = null,
    tajweed: List<TajweedMark> = emptyList(),
    topEdge: (() -> Float)? = null,
) {
    val ink = pointerInk()
    val words = remember(text) { ArabicWords.ranges(text) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val currentWord = pointer.marked?.let(words::getOrNull)
    val edge = rememberLeavingEdge(topEdge)
    val leaving by remember(edge, currentWord) { derivedStateOf { edge.line(layout, currentWord?.first) } }
    val annotated = remember(text, words, pointer, ink.upcoming, leaving) {
        pointedText(text, words, pointer, ink, leaving)
    }
    val tints = remember(text, words, pointer, ink.tajweed, tajweed, leaving) {
        pointedTints(text, words, pointer, ink, tajweed).map { it.copy(color = it.color.leaving(it.start, leaving)) }
    }
    val requester = remember { BringIntoViewRequester() }
    val measurer = rememberTextMeasurer(cacheSize = 1)

    if (keepCurrentLineInView) {
        LaunchedEffect(pointer, layout, words) {
            val word = (pointer as? WordPointer.Reciting)?.word ?: return@LaunchedEffect
            val textLayout = layout ?: return@LaunchedEffect
            val range = words.getOrNull(word) ?: return@LaunchedEffect
            val line = textLayout.getLineForOffset(range.first)
            requester.bringIntoView(
                Rect(0f, textLayout.getLineTop(line), textLayout.size.width.toFloat(), textLayout.getLineBottom(line)),
            )
        }
    }
    TintedText(
        text = annotated,
        tints = tints,
        style = style.copy(color = ink.recited, textAlign = textAlign),
        onTextLayout = { layout = it },
        modifier = modifier
            .then(edge.modifier)
            .bringIntoViewRequester(requester)
            .then(
                if (taps == null) {
                    Modifier
                } else {
                    Modifier.wordTaps(words, taps) { at ->
                        layout?.let { wordAt(it, words, at, style.fontSize.toPx()) }
                    }
                },
            )
            .drawWithCache {
                val textLayout = layout
                // A layout of the previous text can outlive it by a frame.
                val range = currentWord?.takeIf { textLayout != null && it.last < textLayout.layoutInput.text.length }
                if (textLayout == null || range == null) return@drawWithCache onDrawBehind {}
                val radius = CornerRadius(PILL_RADIUS_EM * style.fontSize.toPx())
                val pills = Path().apply {
                    for (rect in wordPills(textLayout, range, style.fontSize.toPx())) {
                        addRoundRect(RoundRect(rect, radius))
                    }
                }
                // The word alone, exactly where the text leaves it out: no neighbour's mark may take its ink.
                val word = measurer.measure(
                    text = onlyWord(textLayout.layoutInput.text.text, range),
                    style = textLayout.layoutInput.style,
                    constraints = textLayout.layoutInput.constraints,
                )
                onDrawBehind {
                    drawPath(pills, ink.pill)
                    clipPath(pills) { drawText(word, color = ink.current) }
                    clipPath(pills, ClipOp.Difference) { drawText(word, color = ink.recited) }
                }
            },
    )
}

/**
 * How much room to leave under Quran text in [style] for the marks that hang below its last line: else they run
 * into the meaning there, or a scrolling box cuts them off. Less what is [given] there anyway.
 */
@Composable
fun lowMarksRoom(style: TextStyle, given: Dp = 0.dp): Dp = roomBelow(style, MARKS_BELOW_EM, given)

/** As [lowMarksRoom], for a surah's name: a last jeem hangs lowest there, as in Al-Hajj. */
@Composable
internal fun lowNameRoom(style: TextStyle, given: Dp = 0.dp): Dp = roomBelow(style, NAMES_BELOW_EM, given)

@Composable
private fun roomBelow(style: TextStyle, ems: Float, given: Dp): Dp =
    (with(LocalDensity.current) { (style.fontSize * ems).toDp() } - given).coerceAtLeast(0.dp)

/** More than any word of the Quran's marks hang below its line in Amiri Quran, in ems (0.625). */
internal const val MARKS_BELOW_EM = 0.7f

/** More than any surah's name does (0.38). */
internal const val NAMES_BELOW_EM = 0.4f

/**
 * Where the pill behind the word at [range] goes: one rect per line the word is on (a pause mark
 * after a space can wrap to the next line), a little wider than the glyphs and as tall as the
 * stacked marks reach.
 */
internal fun wordPills(layout: TextLayoutResult, range: IntRange, fontSizePx: Float): List<Rect> {
    val end = range.last + 1
    val padding = fontSizePx * PILL_PADDING_EM
    return (layout.getLineForOffset(range.first)..layout.getLineForOffset(range.last)).mapNotNull { line ->
        val start = maxOf(range.first, layout.getLineStart(line))
        val lineEnd = minOf(end, layout.getLineEnd(line, visibleEnd = true))
        if (start >= lineEnd) return@mapNotNull null
        val glyphs = layout.getPathForRange(start, lineEnd).getBounds()
        val baseline = layout.getLineBaseline(line)
        Rect(
            left = glyphs.left - padding,
            top = baseline - fontSizePx * PILL_ASCENT_EM,
            right = glyphs.right + padding,
            bottom = baseline + fontSizePx * PILL_DESCENT_EM,
        )
    }
}

/** How far the pill reaches past the word's glyphs on each side, in ems: less than half a space. */
private const val PILL_PADDING_EM = 0.18f

/**
 * How far the pill reaches above and below the baseline, in ems: Amiri Quran's letters sit low in
 * the tall line, with marks stacked above them and a kasra below. Pause signs start higher, at 1.3.
 */
internal const val PILL_ASCENT_EM = 1.15f
private const val PILL_DESCENT_EM = 0.6f
private const val PILL_RADIUS_EM = 0.45f

private fun pointedText(
    text: String,
    words: List<IntRange>,
    pointer: WordPointer,
    ink: PointerInk,
    leaving: LeavingLine?,
): AnnotatedString = buildAnnotatedString {
    append(text)
    // Recited words keep the text's own ink.
    val upcoming = upcomingFrom(text, words, pointer)
    if (upcoming < text.length) addStyle(SpanStyle(color = ink.upcoming), upcoming, text.length)
    if (leaving != null && (leaving.start > 0 || leaving.ink < 1f)) {
        for (word in words.takeWhile { it.first < leaving.end }) {
            val own = if (word.first < upcoming) ink.recited else ink.upcoming
            addStyle(SpanStyle(color = own.leaving(word.first, leaving)), word.first, word.last + 1)
        }
    }
    // Drawn with its pill.
    pointer.marked?.let(words::getOrNull)?.let {
        addStyle(SpanStyle(color = Color.Transparent), it.first, it.last + 1)
    }
}

/** Where the words still to come begin; the end of [text] when none are. */
private fun upcomingFrom(text: String, words: List<IntRange>, pointer: WordPointer): Int = when (pointer) {
    WordPointer.Translating -> 0
    is WordPointer.Reciting -> words.getOrNull(pointer.word + 1)?.first ?: text.length
    WordPointer.Off, is WordPointer.Saying -> text.length
}

/** The colours of [tajweed]: quieter in words to come, and none in the word on the pill. */
private fun pointedTints(
    text: String,
    words: List<IntRange>,
    pointer: WordPointer,
    ink: PointerInk,
    tajweed: List<TajweedMark>,
): List<LetterTint> {
    val upcoming = upcomingFrom(text, words, pointer)
    return words.flatMapIndexed { index, word ->
        if (index == pointer.marked) return@flatMapIndexed emptyList()
        tajweed.within(word).map { mark ->
            val start = word.first + mark.start
            LetterTint(start, word.first + mark.end, ink.tint(mark, isUpcoming = start >= upcoming))
        }
    }
}

private fun PointerInk.tints(marks: List<TajweedMark>, isUpcoming: Boolean): List<LetterTint> =
    marks.map { LetterTint(it.start, it.end, tint(it, isUpcoming)) }

private fun PointerInk.tint(mark: TajweedMark, isUpcoming: Boolean): Color =
    tajweed.of(mark.rule).let { if (isUpcoming) it.copy(alpha = upcoming.alpha) else it }

/** [text] with all but the word at [range] left out, for the same layout. */
private fun onlyWord(text: String, range: IntRange): AnnotatedString = buildAnnotatedString {
    append(text)
    addStyle(SpanStyle(color = Color.Transparent), 0, range.first)
    addStyle(SpanStyle(color = Color.Transparent), range.last + 1, text.length)
}

/**
 * An ayah's Arabic word by word, each word over its meaning, flowing right to left, lit by the
 * word pointer as [RecitedArabicText] is. [meanings] holds one meaning per word of [text] as
 * [ArabicWords] splits it. Rows start at the right edge, or are [centred]. With [taps] a tap on a
 * word reports its index; one beside the words is left to the parent. [tajweed] colours letters as there, and with
 * [keepCurrentLineInView] and [topEdge] its rows follow the recitation and leave as the lines do there.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordByWordText(
    text: String,
    meanings: List<String>,
    pointer: WordPointer,
    style: TextStyle,
    modifier: Modifier = Modifier,
    centred: Boolean = false,
    taps: WordTaps? = null,
    tajweed: List<TajweedMark> = emptyList(),
    keepCurrentLineInView: Boolean = false,
    topEdge: (() -> Float)? = null,
) {
    val ink = pointerInk()
    val meaningInk = Celestial.colors.wordMeaning
    val words = remember(text, tajweed) {
        ArabicWords.ranges(text).map { text.substring(it) to tajweed.within(it) }
    }
    val current = pointer.marked
    // Right to left like the Arabic itself: the first word starts the row at the right edge.
    val emToDp = with(LocalDensity.current) { style.fontSize.toDp() }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        FlowRow(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(
                Celestial.spacing.xs,
                if (centred) Alignment.CenterHorizontally else Alignment.Start,
            ),
            // Room for a pill that reaches up over a pause sign, however large the Arabic.
            verticalArrangement = Arrangement.spacedBy(maxOf(Celestial.spacing.sm, emToDp * PAUSE_SIGN_ROOM_EM)),
        ) {
            words.forEachIndexed { index, (word, marks) ->
                val isCurrent = index == current
                val dimmed =
                    pointer == WordPointer.Translating || (pointer is WordPointer.Reciting && index > pointer.word)
                var baseline by remember { mutableFloatStateOf(0f) }
                val edge = rememberLeavingEdge(topEdge)
                InViewWhile(read = keepCurrentLineInView && isCurrent && pointer is WordPointer.Reciting) { inView ->
                    Column(
                        inView
                            .then(edge.modifier)
                            .then(edge.fading(style.fontSize, except = isCurrent))
                            .drawBehind { if (isCurrent) drawWordPill(word, style, baseline, ink.pill) }
                            .padding(horizontal = Celestial.spacing.xs, vertical = WORD_PADDING)
                            .then(if (taps == null) Modifier else Modifier.tapsOn(index, taps)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        WordOverMeaning(
                            word = word,
                            // None on the pill.
                            tints = if (isCurrent) emptyList() else ink.tints(marks, isUpcoming = dimmed),
                            meaning = meanings.getOrNull(index),
                            style = style.copy(color = ink.word(isCurrent, dimmed)),
                            meaningInk = when {
                                isCurrent -> ink.current
                                dimmed -> meaningInk.copy(alpha = ink.upcoming.alpha)
                                else -> meaningInk
                            },
                            onWordLayout = { baseline = it.firstBaseline },
                        )
                    }
                }
            }
        }
    }
}

private fun PointerInk.word(isCurrent: Boolean, dimmed: Boolean): Color = when {
    isCurrent -> current
    dimmed -> upcoming
    else -> recited
}

/** For the word at [index]: by touch, and for a screen reader. */
@Composable
private fun Modifier.tapsOn(index: Int, taps: WordTaps): Modifier =
    wordTaps(index, taps) { index }.semantics(mergeDescendants = true) {
        onClick {
            taps.onWord(index)
            true
        }
    }

/** The pill behind a [word] and its meaning; higher where a pause sign stands above the word's [baseline]. */
private fun DrawScope.drawWordPill(word: String, style: TextStyle, baseline: Float, pill: Color) {
    val high = if (ArabicWords.hasPauseSign(word)) PAUSE_SIGN_EM * style.fontSize.toPx() else 0f
    val above = (high - baseline - WORD_PADDING.toPx()).coerceAtLeast(0f)
    drawRoundRect(
        color = pill,
        topLeft = Offset(0f, -above),
        size = Size(size.width, size.height + above),
        cornerRadius = CornerRadius(WORD_PILL_RADIUS.toPx()),
    )
}

/**
 * One Arabic [word] over its [meaning], centred, for a column the caller lays out. The meaning reads left
 * to right whatever the row does: in a right-to-left row a bracket at its edge would jump to the other
 * side ("a punishment (of)"). The room between them is for the marks that hang below the letters.
 */
@Composable
internal fun ColumnScope.WordOverMeaning(
    word: String,
    meaning: String?,
    style: TextStyle,
    meaningInk: Color,
    tints: List<LetterTint> = emptyList(),
    onWordLayout: (TextLayoutResult) -> Unit = {},
) {
    TintedText(
        AnnotatedString(word),
        tints,
        modifier = Modifier.align(Alignment.CenterHorizontally),
        style = style.copy(textAlign = TextAlign.Center),
        onTextLayout = onWordLayout,
    )
    if (meaning == null) return
    Spacer(Modifier.height(lowMarksRoom(style, given = OVER_THE_MEANING)))
    BasicText(
        meaning,
        Modifier.align(Alignment.CenterHorizontally),
        style = Celestial.type.caption.copy(
            color = meaningInk,
            textAlign = TextAlign.Center,
            textDirection = TextDirection.Ltr,
        ),
    )
}

/** The space a meaning's own line has over its letters, less a little for brackets, which reach higher. */
internal val OVER_THE_MEANING = 2.5.dp

/** How far above the baseline Amiri Quran's pause signs reach, in ems (1.815), and a little gold over them. */
private const val PAUSE_SIGN_EM = 1.9f

/** The most a pause sign's pill can reach above its word's own room, in ems. */
private const val PAUSE_SIGN_ROOM_EM = 0.33f
private val WORD_PADDING = 2.dp
private val WORD_PILL_RADIUS = 12.dp

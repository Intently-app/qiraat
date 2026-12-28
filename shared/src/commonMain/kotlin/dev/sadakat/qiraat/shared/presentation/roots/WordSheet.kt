package dev.sadakat.qiraat.shared.presentation.roots

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialIcons
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialSheet
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.GlyphButton
import dev.sadakat.qiraat.shared.designsystem.kit.QuietButton
import dev.sadakat.qiraat.shared.presentation.components.countedText
import dev.sadakat.qiraat.shared.presentation.components.lowMarksRoom
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.ayah_actions_title
import dev.sadakat.qiraat.shared.resources.root_base
import dev.sadakat.qiraat.shared.resources.root_elsewhere
import dev.sadakat.qiraat.shared.resources.root_elsewhere_none
import dev.sadakat.qiraat.shared.resources.root_elsewhere_one
import dev.sadakat.qiraat.shared.resources.root_elsewhere_same_word
import dev.sadakat.qiraat.shared.resources.root_elsewhere_same_word_one
import dev.sadakat.qiraat.shared.resources.root_hear
import dev.sadakat.qiraat.shared.resources.root_kind
import dev.sadakat.qiraat.shared.resources.root_more
import dev.sadakat.qiraat.shared.resources.root_next
import dev.sadakat.qiraat.shared.resources.root_pattern
import dev.sadakat.qiraat.shared.resources.root_previous
import dev.sadakat.qiraat.shared.resources.root_root
import dev.sadakat.qiraat.shared.resources.root_source
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** A word of the Quran: its meaning, root and form, and the other places its root occurs. */
@Composable
fun WordSheet(state: WordSheetUi, actions: WordSheetActions, modifier: Modifier = Modifier) {
    CelestialSheet(onDismiss = actions.onDismiss, modifier = modifier.testTag("word_sheet")) {
        WordSheetContent(state, actions)
    }
}

@Composable
internal fun WordSheetContent(state: WordSheetUi, actions: WordSheetActions, modifier: Modifier = Modifier) {
    val colors = Celestial.colors
    Column(modifier.fillMaxWidth()) {
        Eyebrow(stringResource(Res.string.ayah_actions_title, state.surahName, state.word.surah, state.word.ayah))
        Spacer(Modifier.height(Celestial.spacing.sm))
        WordRow(state, actions)
        state.meaning?.let {
            BasicText(
                it,
                style = Celestial.type.title.copy(color = colors.wordMeaning, textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(Celestial.spacing.lg))
        state.grammar?.let { grammar ->
            Fact(Res.string.root_kind) { FactText(grammar.description()) }
            if (grammar.isDerived) grammar.root?.let { Fact(Res.string.root_root) { FactArabic(it.spaced()) } }
            // The Name isn't a form of another word.
            grammar.base?.takeIf { grammar.root != null }?.let { Fact(Res.string.root_base) { FactArabic(it) } }
            grammar.pattern?.let { Fact(Res.string.root_pattern) { FactArabic(it) } }
            // Nothing is said of other places until they are known.
            state.placeCount?.takeIf { grammar.root != null }?.let { Elsewhere(state, it, grammar.isDerived, actions) }
            Spacer(Modifier.height(Celestial.spacing.md))
            BasicText(
                stringResource(Res.string.root_source),
                style = Celestial.type.caption.copy(color = colors.inkMuted),
            )
        }
    }
}

/** The word between the way back and the way on: the next word stands to the left, as it does in the ayah. */
@Composable
private fun WordRow(state: WordSheetUi, actions: WordSheetActions) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        StepButton(
            isShown = state.word.word < state.wordCount - 1,
            label = stringResource(Res.string.root_next),
            icon = CelestialIcons.Back,
            onClick = { actions.onStep(1) },
        )
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            QuranWordText(state.arabic)
            // The button's own edge is room as well.
            val given = if (actions.onHear == null) 0.dp else Celestial.spacing.md
            Spacer(Modifier.height(lowMarksRoom(Celestial.quran.display, given)))
            actions.onHear?.let { GlyphButton(CelestialIcons.Listen, stringResource(Res.string.root_hear), it) }
        }
        StepButton(
            isShown = state.word.word > 0,
            label = stringResource(Res.string.root_previous),
            icon = CelestialIcons.Chevron,
            onClick = { actions.onStep(-1) },
        )
    }
}

/** The word on one line, smaller where it is too long for that: a word of the Quran is never broken in two. */
@Composable
private fun QuranWordText(arabic: String) {
    val style = Celestial.quran.display.copy(color = Celestial.colors.arabic, textAlign = TextAlign.Center)
    BasicText(
        arabic,
        style = style,
        softWrap = false,
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun StepButton(isShown: Boolean, label: String, icon: ImageVector, onClick: () -> Unit) {
    // The word stays in the middle at the ayah's ends.
    Box(Modifier.size(Celestial.shapes.touchTarget)) {
        if (isShown) GlyphButton(icon, label, onClick, tint = Celestial.colors.inkMuted)
    }
}

@Composable
private fun Fact(label: StringResource, value: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = Celestial.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Celestial.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            stringResource(label),
            style = Celestial.type.body.copy(color = Celestial.colors.inkMuted),
            modifier = Modifier.weight(LABEL_SHARE),
        )
        Box(Modifier.weight(1f)) { value() }
    }
}

@Composable
private fun FactText(text: String) = BasicText(text, style = Celestial.type.body.copy(color = Celestial.colors.ink))

@Composable
private fun FactArabic(text: String) = BasicText(
    text,
    style = Celestial.quran.label.copy(
        color = Celestial.colors.arabic,
        textAlign = TextAlign.Left,
        textDirection = TextDirection.Rtl,
    ),
)

@Composable
private fun Elsewhere(state: WordSheetUi, placeCount: Int, isDerived: Boolean, actions: WordSheetActions) {
    Column(Modifier.fillMaxWidth().padding(top = Celestial.spacing.lg)) {
        if (placeCount == 0) {
            FactText(stringResource(Res.string.root_elsewhere_none))
            return@Column
        }
        Eyebrow(
            countedText(
                placeCount,
                if (isDerived) Res.string.root_elsewhere_one else Res.string.root_elsewhere_same_word_one,
                if (isDerived) Res.string.root_elsewhere else Res.string.root_elsewhere_same_word,
                placeCount,
            ),
        )
        Spacer(Modifier.height(Celestial.spacing.sm))
        state.places.forEach { PlaceRow(it, onClick = { actions.onOpenPlace(it.word) }) }
        if (state.places.size < placeCount) {
            QuietButton(
                stringResource(Res.string.root_more),
                onClick = actions.onShowMore,
                modifier = Modifier.testTag("word_more"),
            )
        }
    }
}

@Composable
private fun PlaceRow(place: RootPlace, onClick: () -> Unit) {
    val colors = Celestial.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("word_place")
            .padding(vertical = Celestial.spacing.sm),
    ) {
        BasicText(
            buildAnnotatedString {
                append(place.arabic)
                addStyle(SpanStyle(color = colors.accent), place.range.first, place.range.last + 1)
            },
            style = Celestial.quran.label.copy(color = colors.arabic, textDirection = TextDirection.Rtl),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(lowMarksRoom(Celestial.quran.label)))
        val where =
            stringResource(Res.string.ayah_actions_title, place.surahName, place.word.surah, place.word.ayah)
        BasicText(
            place.meaning?.let { "$where · $it" } ?: where,
            style = Celestial.type.caption.copy(color = colors.inkMuted),
        )
    }
}

/** A root's letters apart, as dictionaries write them. */
private fun String.spaced(): String = toList().joinToString(" ")

private const val LABEL_SHARE = 0.5f

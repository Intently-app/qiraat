package dev.sadakat.qiraat.shared.presentation.hadith

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.hadith.Hadith
import dev.sadakat.qiraat.core.domain.hadith.HadithLanguage
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialIcons
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.kit.GlyphButton
import dev.sadakat.qiraat.shared.presentation.components.ScreenHeader
import dev.sadakat.qiraat.shared.presentation.components.lowMarksRoom
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.hadith_credit
import dev.sadakat.qiraat.shared.resources.hadith_explanation
import dev.sadakat.qiraat.shared.resources.hadith_lessons
import dev.sadakat.qiraat.shared.resources.hadith_share
import org.jetbrains.compose.resources.stringResource

/** One hadith, whole: its Arabic, its meaning, how it is graded, then its explanation and what it teaches. */
@Composable
fun HadithReaderScreen(state: HadithReaderUiState, actions: HadithActions, modifier: Modifier = Modifier) {
    val hadith = state.hadith
    HadithFrame(
        "hadith_reader",
        actions.onBack,
        modifier,
        actions = {
            if (hadith != null) {
                GlyphButton(
                    CelestialIcons.Share,
                    stringResource(Res.string.hadith_share),
                    { actions.onShare(hadithShareText(hadith, state.language)) },
                )
            }
        },
    ) {
        if (hadith == null) {
            fetching(state.fetch, actions.onRetry)
        } else {
            item(key = "title") { Title(hadith.title) }
            item(key = "text") { HadithText(hadith, state.language) }
            hadith.explanation?.let { explanation ->
                item(key = "explanation") {
                    Section(stringResource(Res.string.hadith_explanation))
                    Spacer(Modifier.height(Celestial.spacing.sm))
                    Reading(explanation)
                }
            }
            if (hadith.lessons.isNotEmpty()) {
                item(key = "lessons") {
                    Section(stringResource(Res.string.hadith_lessons))
                    Spacer(Modifier.height(Celestial.spacing.sm))
                    Column(verticalArrangement = Arrangement.spacedBy(Celestial.spacing.md)) {
                        hadith.lessons.forEach { Lesson(it) }
                    }
                }
            }
            item(key = "credit") {
                BasicText(
                    stringResource(Res.string.hadith_credit),
                    style = Celestial.type.caption.copy(color = Celestial.colors.inkMuted),
                    modifier = Modifier.padding(top = Celestial.spacing.md),
                )
            }
        }
    }
}

/** The hadith's first line: the source's titles run from a few words to several sentences, which no headline holds. */
@Composable
private fun Title(title: String) = if (title.length <= HEADLINE_LENGTH) ScreenHeader(title) else Section(title)

private const val HEADLINE_LENGTH = 70

@Composable
private fun HadithText(hadith: Hadith, language: HadithLanguage) {
    GlassSurface(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Celestial.spacing.gutter)) {
            BasicText(
                hadith.arabic,
                style = Celestial.quran.title.copy(color = Celestial.colors.arabic, textAlign = TextAlign.Right),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(lowMarksRoom(Celestial.quran.title)))
            BasicText(hadith.meaning, style = Celestial.type.body.copy(color = Celestial.colors.ink))
            Spacer(Modifier.height(Celestial.spacing.lg))
            Graded(hadith, language)
        }
    }
}

@Composable
private fun Reading(text: String, modifier: Modifier = Modifier) =
    BasicText(text, modifier, style = Celestial.type.body.copy(color = Celestial.colors.ink))

@Composable
private fun Lesson(text: String) {
    Row {
        Box(
            Modifier
                .padding(top = 8.dp)
                .size(6.dp)
                .background(Celestial.colors.accent, CircleShape),
        )
        Spacer(Modifier.width(Celestial.spacing.md))
        Reading(text, Modifier.weight(1f))
    }
}

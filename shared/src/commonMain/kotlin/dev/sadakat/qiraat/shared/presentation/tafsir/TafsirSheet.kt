package dev.sadakat.qiraat.shared.presentation.tafsir

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDirection
import dev.sadakat.qiraat.core.domain.repository.TafsirLanguage
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialSheet
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.PillTabs
import dev.sadakat.qiraat.shared.designsystem.kit.QuietButton
import dev.sadakat.qiraat.shared.presentation.components.lowMarksRoom
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.tafsir_bangla
import dev.sadakat.qiraat.shared.resources.tafsir_english
import dev.sadakat.qiraat.shared.resources.tafsir_next
import dev.sadakat.qiraat.shared.resources.tafsir_none
import dev.sadakat.qiraat.shared.resources.tafsir_previous
import dev.sadakat.qiraat.shared.resources.tafsir_source
import dev.sadakat.qiraat.shared.resources.tafsir_title
import dev.sadakat.qiraat.shared.resources.tafsir_title_range
import org.jetbrains.compose.resources.stringResource

/** An ayah's explanation, its source always beneath it. */
@Composable
fun TafsirSheet(
    state: TafsirUi,
    onLanguageChange: (TafsirLanguage) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Each ayah's explanation opens at its top, however far down the one before was read.
    val scroll = remember(state.surah, state.firstAyah) { ScrollState(0) }
    CelestialSheet(onDismiss = onDismiss, modifier = modifier.testTag("tafsir_sheet"), scroll = scroll) {
        TafsirContent(state, onLanguageChange, onPrevious, onNext)
    }
}

@Composable
internal fun TafsirContent(
    state: TafsirUi,
    onLanguageChange: (TafsirLanguage) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Celestial.colors
    Column(modifier.fillMaxWidth()) {
        Eyebrow(
            if (state.firstAyah == state.lastAyah) {
                stringResource(Res.string.tafsir_title, state.surahName, state.surah, state.firstAyah)
            } else {
                stringResource(
                    Res.string.tafsir_title_range,
                    state.surahName,
                    state.surah,
                    state.firstAyah,
                    state.lastAyah,
                )
            },
        )
        Spacer(Modifier.height(Celestial.spacing.md))
        BasicText(
            state.arabic,
            style = Celestial.quran.label.copy(color = colors.arabic, textDirection = TextDirection.Rtl),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(lowMarksRoom(Celestial.quran.label)))
        if (state.languages.size > 1) {
            PillTabs(
                options = state.languages,
                selected = state.language,
                onSelect = onLanguageChange,
                label = {
                    stringResource(
                        when (it) {
                            TafsirLanguage.ENGLISH -> Res.string.tafsir_english
                            TafsirLanguage.BANGLA -> Res.string.tafsir_bangla
                        },
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Celestial.spacing.md))
        }
        BasicText(
            state.text ?: stringResource(Res.string.tafsir_none),
            style = Celestial.type.body.copy(color = if (state.text == null) colors.inkMuted else colors.ink),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Celestial.spacing.md))
        BasicText(
            stringResource(Res.string.tafsir_source),
            style = Celestial.type.caption.copy(color = colors.inkMuted),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (state.hasPrevious) QuietButton(stringResource(Res.string.tafsir_previous), onPrevious)
            if (state.hasNext) QuietButton(stringResource(Res.string.tafsir_next), onNext)
        }
    }
}

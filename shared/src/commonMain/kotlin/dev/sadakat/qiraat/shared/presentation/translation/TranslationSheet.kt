package dev.sadakat.qiraat.shared.presentation.translation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.sadakat.qiraat.core.domain.model.TranslationPack
import dev.sadakat.qiraat.core.domain.repository.PackState
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialIcons
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialSheet
import dev.sadakat.qiraat.shared.designsystem.kit.ChoiceCard
import dev.sadakat.qiraat.shared.designsystem.kit.Glyph
import dev.sadakat.qiraat.shared.designsystem.kit.QuietButton
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.translation_cd_download
import dev.sadakat.qiraat.shared.resources.translation_downloading
import dev.sadakat.qiraat.shared.resources.translation_failed
import dev.sadakat.qiraat.shared.resources.translation_note
import dev.sadakat.qiraat.shared.resources.translation_pack_detail
import dev.sadakat.qiraat.shared.resources.translation_recited
import dev.sadakat.qiraat.shared.resources.translation_recited_detail
import dev.sadakat.qiraat.shared.resources.translation_remove
import dev.sadakat.qiraat.shared.resources.translation_title
import dev.sadakat.qiraat.shared.resources.translation_update
import dev.sadakat.qiraat.shared.resources.translation_version
import org.jetbrains.compose.resources.stringResource

/** Choosing the translation to read; one that isn't on the phone yet is downloaded first. */
@Composable
fun TranslationSheet(
    state: TranslationsUiState,
    actions: TranslationActions,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CelestialSheet(onDismiss, modifier.testTag("translation_sheet")) { TranslationSheetContent(state, actions) }
}

/** What [TranslationSheet] holds. */
@Composable
internal fun ColumnScope.TranslationSheetContent(state: TranslationsUiState, actions: TranslationActions) {
    BasicText(
        stringResource(Res.string.translation_title),
        style = Celestial.type.headline.copy(color = Celestial.colors.ink),
        modifier = Modifier.semantics { heading() },
    )
    Spacer(Modifier.height(Celestial.spacing.lg))
    Column(verticalArrangement = Arrangement.spacedBy(Celestial.spacing.sm)) {
        ChoiceCard(
            title = stringResource(Res.string.translation_recited),
            detail = stringResource(Res.string.translation_recited_detail),
            selected = state.chosen == null,
            onSelect = { actions.onChoose(null) },
            modifier = Modifier.testTag("translation_recited"),
        )
        state.rows.forEach { row -> PackCard(row, selected = state.chosen == row.pack, actions) }
    }
    Spacer(Modifier.height(Celestial.spacing.md))
    BasicText(
        stringResource(Res.string.translation_note),
        style = Celestial.type.caption.copy(color = Celestial.colors.inkMuted),
    )
}

@Composable
private fun PackCard(row: TranslationRow, selected: Boolean, actions: TranslationActions) {
    val pack = row.pack
    val by = stringResource(Res.string.translation_pack_detail, pack.nameEnglish, pack.translator)
    val now = when (val state = row.state) {
        PackState.Absent -> null
        PackState.Failed -> stringResource(Res.string.translation_failed)
        is PackState.Downloading -> stringResource(Res.string.translation_downloading, state.done * 100 / state.of)
        is PackState.Downloaded -> stringResource(Res.string.translation_version, state.version)
    }
    ChoiceCard(
        title = pack.name,
        detail = listOfNotNull(by, now).joinToString("\n"),
        selected = selected,
        onSelect = { actions.onChoose(pack) },
        modifier = Modifier.testTag("translation_${pack.key}"),
        trailing = {
            when (val state = row.state) {
                PackState.Absent, PackState.Failed -> Glyph(
                    CelestialIcons.Download,
                    tint = Celestial.colors.inkMuted,
                    description = stringResource(Res.string.translation_cd_download),
                )

                is PackState.Downloading -> Unit

                is PackState.Downloaded -> if (state.hasUpdate) {
                    QuietButton(stringResource(Res.string.translation_update), { actions.onUpdate(pack) })
                } else {
                    QuietButton(stringResource(Res.string.translation_remove), { actions.onRemove(pack) })
                }
            }
        },
    )
}

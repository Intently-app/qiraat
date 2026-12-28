package dev.sadakat.qiraat.shared.presentation.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.model.ArabicTextSize
import dev.sadakat.qiraat.core.domain.model.AyahLink
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.core.domain.model.WordByWord
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialSheet
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.PillTabs
import dev.sadakat.qiraat.shared.designsystem.kit.PrimaryButton
import dev.sadakat.qiraat.shared.designsystem.kit.QuietButton
import dev.sadakat.qiraat.shared.designsystem.kit.SheetAction
import dev.sadakat.qiraat.shared.designsystem.kit.SizeSteps
import dev.sadakat.qiraat.shared.designsystem.kit.ToggleRow
import dev.sadakat.qiraat.shared.presentation.components.RecitedArabicText
import dev.sadakat.qiraat.shared.presentation.components.WordByWordText
import dev.sadakat.qiraat.shared.presentation.components.WordTaps
import dev.sadakat.qiraat.shared.presentation.components.lowMarksRoom
import dev.sadakat.qiraat.shared.presentation.translation.TranslationCredit
import dev.sadakat.qiraat.shared.presentation.translation.forTranslation
import dev.sadakat.qiraat.shared.presentation.you.SettingsUiState
import dev.sadakat.qiraat.shared.presentation.you.YouTabActions
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.ayah_action_copy
import dev.sadakat.qiraat.shared.resources.ayah_action_play
import dev.sadakat.qiraat.shared.resources.ayah_action_repeat
import dev.sadakat.qiraat.shared.resources.ayah_action_share
import dev.sadakat.qiraat.shared.resources.ayah_actions_title
import dev.sadakat.qiraat.shared.resources.ayah_actions_words
import dev.sadakat.qiraat.shared.resources.ayah_share_reference
import dev.sadakat.qiraat.shared.resources.onboarding_arabic_size
import dev.sadakat.qiraat.shared.resources.onboarding_arabic_size_step
import dev.sadakat.qiraat.shared.resources.onboarding_show_translation
import dev.sadakat.qiraat.shared.resources.onboarding_wbw_bangla
import dev.sadakat.qiraat.shared.resources.onboarding_wbw_english
import dev.sadakat.qiraat.shared.resources.onboarding_wbw_off
import dev.sadakat.qiraat.shared.resources.onboarding_word_by_word
import dev.sadakat.qiraat.shared.resources.player_cancel
import dev.sadakat.qiraat.shared.resources.reader_quick_settings
import dev.sadakat.qiraat.shared.resources.reader_remove
import dev.sadakat.qiraat.shared.resources.remove_download_text
import dev.sadakat.qiraat.shared.resources.remove_download_title
import dev.sadakat.qiraat.shared.resources.send_to_watch
import dev.sadakat.qiraat.shared.resources.tafsir_open
import dev.sadakat.qiraat.shared.resources.you_follow_along
import dev.sadakat.qiraat.shared.resources.you_follow_along_detail
import org.jetbrains.compose.resources.stringResource

/**
 * A long-pressed ayah: its Arabic and meaning, what to do with it (play from it, repeat it, copy
 * or share it), and its words with their meanings.
 */
@Composable
fun AyahActionsSheet(
    surah: Surah,
    ayah: AyahActionsUi,
    actions: ReaderActions,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Celestial.colors
    val clipboard = LocalClipboardManager.current
    val reference = stringResource(Res.string.ayah_share_reference, surah.nameEnglish, surah.number, ayah.ayah)
    val shareText = ayahShareText(ayah.arabic, ayah.translation, reference, ayah.source?.credit)
    CelestialSheet(onDismiss = actions.onDismissAyahActions, modifier = modifier) {
        Eyebrow(stringResource(Res.string.ayah_actions_title, surah.nameEnglish, surah.number, ayah.ayah))
        Spacer(Modifier.height(Celestial.spacing.md))
        RecitedArabicText(
            ayah.arabic,
            WordPointer.Off,
            Celestial.quran.body,
            modifier = Modifier.fillMaxWidth(),
            tajweed = ayah.tajweed,
        )
        val given = if (ayah.translation == null) Celestial.spacing.md else 0.dp
        Spacer(Modifier.height(lowMarksRoom(Celestial.quran.body, given)))
        ayah.translation?.let {
            BasicText(
                it,
                style = Celestial.type.body.forTranslation(ayah.source).copy(color = colors.inkMuted),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        ayah.footnotes?.let {
            Spacer(Modifier.height(Celestial.spacing.sm))
            BasicText(
                it,
                style = Celestial.type.caption.forTranslation(ayah.source).copy(color = colors.inkMuted),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        ayah.source?.let {
            Spacer(Modifier.height(Celestial.spacing.xs))
            TranslationCredit(it)
        }
        Spacer(Modifier.height(Celestial.spacing.md))
        SheetAction(stringResource(Res.string.tafsir_open), onClick = {
            actions.onDismissAyahActions()
            actions.onExplain(ayah.ayah)
        })
        SheetAction(stringResource(Res.string.ayah_action_play), onClick = {
            actions.onDismissAyahActions()
            actions.onPlayAyah(ayah.ayah)
        })
        SheetAction(stringResource(Res.string.ayah_action_repeat), onClick = {
            actions.onDismissAyahActions()
            actions.onRepeatAyah(ayah.ayah)
        })
        SheetAction(stringResource(Res.string.ayah_action_copy), onClick = {
            clipboard.setText(AnnotatedString(shareText))
            actions.onDismissAyahActions()
            onCopy()
        })
        SheetAction(stringResource(Res.string.ayah_action_share), onClick = {
            actions.onDismissAyahActions()
            actions.onShareAyah("$shareText\n${AyahLink.of(surah, ayah.ayah)}")
        })
        if (ayah.words.any { it.meaning != null }) {
            Spacer(Modifier.height(Celestial.spacing.md))
            Eyebrow(stringResource(Res.string.ayah_actions_words))
            Spacer(Modifier.height(Celestial.spacing.sm))
            WordByWordText(
                text = ayah.words.joinToString(" ") { it.arabic },
                meanings = ayah.words.map { it.meaning.orEmpty() },
                pointer = WordPointer.Off,
                style = Celestial.quran.label,
                modifier = Modifier.fillMaxWidth(),
                taps = WordTaps(onWord = { word ->
                    actions.onDismissAyahActions()
                    actions.onStudyWord(ayah.ayah, word)
                }),
            )
        }
    }
}

/** The reader's quick text settings: what changes how the page reads, without leaving it. */
@Composable
fun ReaderQuickSettingsSheet(
    settings: SettingsUiState,
    actions: YouTabActions,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val prefs = settings.prefs
    CelestialSheet(onDismiss = onDismiss, modifier = modifier) {
        Eyebrow(stringResource(Res.string.reader_quick_settings))
        Spacer(Modifier.height(Celestial.spacing.md))
        BasicText(
            stringResource(Res.string.onboarding_arabic_size),
            style = Celestial.type.title.copy(color = Celestial.colors.ink),
        )
        Spacer(Modifier.height(Celestial.spacing.sm))
        val sizes = ArabicTextSize.entries
        SizeSteps(
            descriptions = sizes.indices.map {
                stringResource(Res.string.onboarding_arabic_size_step, it + 1, sizes.size)
            },
            selected = sizes.indexOf(prefs.arabicTextSize),
            onSelect = { actions.onArabicTextSizeChange(sizes[it]) },
        )
        ToggleRow(
            stringResource(Res.string.onboarding_show_translation),
            prefs.showTranslation,
            actions.onShowTranslationChange,
        )
        ToggleRow(
            title = stringResource(Res.string.you_follow_along),
            detail = stringResource(Res.string.you_follow_along_detail),
            checked = prefs.followAlong,
            onCheckedChange = actions.onFollowAlongChange,
        )
        TajweedSetting(prefs.tajweed, actions.onTajweedChange)
        BasicText(
            stringResource(Res.string.onboarding_word_by_word),
            style = Celestial.type.title.copy(color = Celestial.colors.ink),
        )
        Spacer(Modifier.height(Celestial.spacing.sm))
        val labels = mapOf(
            WordByWord.OFF to Res.string.onboarding_wbw_off,
            WordByWord.ENGLISH to Res.string.onboarding_wbw_english,
            WordByWord.BANGLA to Res.string.onboarding_wbw_bangla,
        )
        PillTabs(
            options = WordByWord.entries,
            selected = prefs.wordByWord,
            onSelect = actions.onWordByWordChange,
            label = { stringResource(labels.getValue(it)) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The reader's other actions: sending the surah to the watch. */
@Composable
fun ReaderMoreSheet(onSendToWatch: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    CelestialSheet(onDismiss = onDismiss, modifier = modifier) {
        SheetAction(stringResource(Res.string.send_to_watch), onClick = {
            onDismiss()
            onSendToWatch()
        })
    }
}

/** Removing a download asks first: it is a lot to fetch again. */
@Composable
fun RemoveDownloadSheet(surahName: String, onRemove: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    CelestialSheet(onDismiss = onDismiss, modifier = modifier) {
        BasicText(
            stringResource(Res.string.remove_download_title),
            style = Celestial.type.title.copy(color = Celestial.colors.ink),
        )
        Spacer(Modifier.height(Celestial.spacing.sm))
        BasicText(
            stringResource(Res.string.remove_download_text, surahName),
            style = Celestial.type.body.copy(color = Celestial.colors.inkMuted),
        )
        Spacer(Modifier.height(Celestial.spacing.lg))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuietButton(stringResource(Res.string.player_cancel), onClick = onDismiss)
            Spacer(Modifier.width(Celestial.spacing.sm))
            PrimaryButton(stringResource(Res.string.reader_remove), onClick = {
                onDismiss()
                onRemove()
            })
        }
    }
}

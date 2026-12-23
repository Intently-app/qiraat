package dev.sadakat.qiraat.shared.presentation.you

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import dev.sadakat.qiraat.core.domain.model.ArabicReciter
import dev.sadakat.qiraat.core.domain.model.ArabicTextSize
import dev.sadakat.qiraat.core.domain.model.BanglaVoice
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.ThemeMode
import dev.sadakat.qiraat.core.domain.model.WordByWord
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialIcons
import dev.sadakat.qiraat.shared.designsystem.kit.ChoiceCard
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.kit.Glyph
import dev.sadakat.qiraat.shared.designsystem.kit.PillTabs
import dev.sadakat.qiraat.shared.designsystem.kit.ProgressLine
import dev.sadakat.qiraat.shared.designsystem.kit.SizeSteps
import dev.sadakat.qiraat.shared.designsystem.kit.ToggleRow
import dev.sadakat.qiraat.shared.presentation.components.ScreenHeader
import dev.sadakat.qiraat.shared.presentation.components.listenTime
import dev.sadakat.qiraat.shared.presentation.player.reciterDetail
import dev.sadakat.qiraat.shared.presentation.player.reciterName
import dev.sadakat.qiraat.shared.presentation.progress.ProgressUiState
import dev.sadakat.qiraat.shared.presentation.reader.TajweedSetting
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.onboarding_arabic_size
import dev.sadakat.qiraat.shared.resources.onboarding_arabic_size_step
import dev.sadakat.qiraat.shared.resources.onboarding_reduce_motion
import dev.sadakat.qiraat.shared.resources.onboarding_reduce_motion_detail
import dev.sadakat.qiraat.shared.resources.onboarding_show_translation
import dev.sadakat.qiraat.shared.resources.onboarding_theme_auto
import dev.sadakat.qiraat.shared.resources.onboarding_theme_dawn
import dev.sadakat.qiraat.shared.resources.onboarding_theme_night
import dev.sadakat.qiraat.shared.resources.onboarding_voice_baezeed
import dev.sadakat.qiraat.shared.resources.onboarding_voice_baezeed_detail
import dev.sadakat.qiraat.shared.resources.onboarding_voice_if
import dev.sadakat.qiraat.shared.resources.onboarding_voice_if_detail
import dev.sadakat.qiraat.shared.resources.onboarding_voice_title
import dev.sadakat.qiraat.shared.resources.onboarding_voice_toha
import dev.sadakat.qiraat.shared.resources.onboarding_voice_toha_detail
import dev.sadakat.qiraat.shared.resources.onboarding_wbw_bangla
import dev.sadakat.qiraat.shared.resources.onboarding_wbw_english
import dev.sadakat.qiraat.shared.resources.onboarding_wbw_off
import dev.sadakat.qiraat.shared.resources.onboarding_word_by_word
import dev.sadakat.qiraat.shared.resources.progress_coverage_line
import dev.sadakat.qiraat.shared.resources.progress_of_ayahs_heard
import dev.sadakat.qiraat.shared.resources.reciter_title
import dev.sadakat.qiraat.shared.resources.saved_empty
import dev.sadakat.qiraat.shared.resources.translation_recited
import dev.sadakat.qiraat.shared.resources.translation_title
import dev.sadakat.qiraat.shared.resources.you_about
import dev.sadakat.qiraat.shared.resources.you_about_detail
import dev.sadakat.qiraat.shared.resources.you_follow_along
import dev.sadakat.qiraat.shared.resources.you_follow_along_detail
import dev.sadakat.qiraat.shared.resources.you_mode
import dev.sadakat.qiraat.shared.resources.you_mode_arabic
import dev.sadakat.qiraat.shared.resources.you_mode_bangla
import dev.sadakat.qiraat.shared.resources.you_mode_english
import dev.sadakat.qiraat.shared.resources.you_play_on
import dev.sadakat.qiraat.shared.resources.you_play_on_detail
import dev.sadakat.qiraat.shared.resources.you_progress_open
import dev.sadakat.qiraat.shared.resources.you_saved
import dev.sadakat.qiraat.shared.resources.you_settings_appearance
import dev.sadakat.qiraat.shared.resources.you_settings_listening
import dev.sadakat.qiraat.shared.resources.you_settings_reading
import dev.sadakat.qiraat.shared.resources.you_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * You: how far you've come (a card that opens Progress), then every setting, grouped by what it
 * changes (listening, reading, appearance), and the sources and credits.
 */
@Composable
fun YouTab(
    settings: SettingsUiState,
    progress: ProgressUiState,
    actions: YouTabActions,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val scroll = rememberScrollState()
    Box(modifier.fillMaxSize()) {
        CelestialSky(Modifier.fillMaxSize(), scroll = { scroll.value.toFloat() }, glowCenter = Offset(0.15f, 0.02f))
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(contentPadding)
                .padding(horizontal = Celestial.spacing.gutter)
                .testTag("you"),
        ) {
            Spacer(Modifier.height(Celestial.spacing.xl))
            ScreenHeader(stringResource(Res.string.you_title))
            Spacer(Modifier.height(Celestial.spacing.lg))
            ProgressCard(progress, onClick = actions.onOpenProgress)
            Spacer(Modifier.height(Celestial.spacing.md))
            GlassSurface(Modifier.fillMaxWidth().testTag("you_saved")) {
                Box(Modifier.padding(horizontal = Celestial.spacing.gutter)) {
                    LinkRow(
                        stringResource(Res.string.you_saved),
                        stringResource(Res.string.saved_empty),
                        actions.onOpenSaved,
                    )
                }
            }
            ListeningSection(settings, actions)
            ReadingSection(settings, actions)
            AppearanceSection(settings, actions)
            Section(Res.string.you_about) {
                LinkRow(
                    stringResource(Res.string.you_about),
                    stringResource(Res.string.you_about_detail),
                    actions.onOpenAbout,
                )
            }
            Spacer(Modifier.height(Celestial.spacing.xl))
        }
    }
}

@Composable
private fun ProgressCard(progress: ProgressUiState, onClick: () -> Unit) {
    val colors = Celestial.colors
    GlassSurface(Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("you_progress")) {
        Column(Modifier.padding(Celestial.spacing.gutter)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(stringResource(Res.string.you_progress_open))
                Spacer(Modifier.weight(1f))
                Glyph(CelestialIcons.Chevron, tint = colors.inkMuted, size = Celestial.spacing.lg)
            }
            Spacer(Modifier.height(Celestial.spacing.sm))
            Row(verticalAlignment = Alignment.Bottom) {
                BasicText(progress.ayahsHeard.toString(), style = Celestial.type.display.copy(color = colors.ink))
                Spacer(Modifier.width(Celestial.spacing.sm))
                BasicText(
                    stringResource(Res.string.progress_of_ayahs_heard, TOTAL_AYAHS),
                    style = Celestial.type.body.copy(color = colors.inkMuted),
                    modifier = Modifier.padding(bottom = Celestial.spacing.xs),
                )
            }
            Spacer(Modifier.height(Celestial.spacing.md))
            ProgressLine(progress.coverage, Modifier.fillMaxWidth().height(Celestial.spacing.xs))
            Spacer(Modifier.height(Celestial.spacing.sm))
            BasicText(
                stringResource(
                    Res.string.progress_coverage_line,
                    (progress.coverage * 100).roundToInt(),
                    listenTime(progress.listenedMs),
                ),
                style = Celestial.type.caption.copy(color = colors.inkMuted),
            )
        }
    }
}

private const val TOTAL_AYAHS = "6,236"

@Composable
private fun ColumnScope.Section(title: StringResource, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(Celestial.spacing.xl))
    Eyebrow(stringResource(title))
    Spacer(Modifier.height(Celestial.spacing.sm))
    GlassSurface(Modifier.fillMaxWidth(), radius = Celestial.shapes.tile) {
        Column(Modifier.padding(horizontal = Celestial.spacing.lg, vertical = Celestial.spacing.sm), content = content)
    }
}

private val voiceNames = listOf(
    Triple(BanglaVoice.ISLAMIC_FOUNDATION, Res.string.onboarding_voice_if, Res.string.onboarding_voice_if_detail),
    Triple(BanglaVoice.SAYED_ISMAT_TOHA, Res.string.onboarding_voice_toha, Res.string.onboarding_voice_toha_detail),
    Triple(
        BanglaVoice.SHAREEF_BAEZEED_MAHMOOD,
        Res.string.onboarding_voice_baezeed,
        Res.string.onboarding_voice_baezeed_detail,
    ),
)

@Composable
private fun ColumnScope.ListeningSection(settings: SettingsUiState, actions: YouTabActions) {
    Section(Res.string.you_settings_listening) {
        Label(Res.string.you_mode)
        val modes = mapOf(
            RecitationMode.ARABIC_ONLY to Res.string.you_mode_arabic,
            RecitationMode.ARABIC_ENGLISH to Res.string.you_mode_english,
            RecitationMode.ARABIC_BANGLA to Res.string.you_mode_bangla,
        )
        PillTabs(
            options = RecitationMode.entries,
            selected = settings.mode,
            onSelect = actions.onModeChange,
            label = { stringResource(modes.getValue(it)) },
            modifier = Modifier.fillMaxWidth(),
        )
        AnimatedVisibility(settings.mode == RecitationMode.ARABIC_ONLY) {
            Column {
                Label(Res.string.reciter_title)
                Column(verticalArrangement = Arrangement.spacedBy(Celestial.spacing.sm)) {
                    ArabicReciter.entries.forEach { reciter ->
                        ChoiceCard(
                            title = reciterName(reciter),
                            detail = reciterDetail(reciter),
                            selected = settings.voices.arabic == reciter,
                            onSelect = { actions.onReciterChange(reciter) },
                        )
                    }
                }
            }
        }
        AnimatedVisibility(settings.mode == RecitationMode.ARABIC_BANGLA) {
            Column {
                Label(Res.string.onboarding_voice_title)
                Column(verticalArrangement = Arrangement.spacedBy(Celestial.spacing.sm)) {
                    voiceNames.forEach { (voice, name, detail) ->
                        ChoiceCard(
                            title = stringResource(name),
                            detail = stringResource(detail),
                            selected = settings.voices.bangla == voice,
                            onSelect = { actions.onVoiceChange(voice) },
                        )
                    }
                }
            }
        }
        ToggleRow(
            title = stringResource(Res.string.you_play_on),
            detail = stringResource(Res.string.you_play_on_detail),
            checked = settings.playOn,
            onCheckedChange = actions.onPlayOnChange,
        )
    }
}

@Composable
private fun ColumnScope.ReadingSection(settings: SettingsUiState, actions: YouTabActions) {
    val prefs = settings.prefs
    Section(Res.string.you_settings_reading) {
        Label(Res.string.onboarding_arabic_size)
        val sizes = ArabicTextSize.entries
        SizeSteps(
            descriptions = sizes.indices.map {
                stringResource(Res.string.onboarding_arabic_size_step, it + 1, sizes.size)
            },
            selected = sizes.indexOf(prefs.arabicTextSize),
            onSelect = { actions.onArabicTextSizeChange(sizes[it]) },
        )
        ToggleRow(
            title = stringResource(Res.string.onboarding_show_translation),
            checked = prefs.showTranslation,
            onCheckedChange = actions.onShowTranslationChange,
        )
        LinkRow(
            stringResource(Res.string.translation_title),
            settings.translation?.name ?: stringResource(Res.string.translation_recited),
            actions.onOpenTranslations,
            Modifier.testTag("you_translation"),
        )
        ToggleRow(
            title = stringResource(Res.string.you_follow_along),
            detail = stringResource(Res.string.you_follow_along_detail),
            checked = prefs.followAlong,
            onCheckedChange = actions.onFollowAlongChange,
        )
        TajweedSetting(prefs.tajweed, actions.onTajweedChange)
        Label(Res.string.onboarding_word_by_word)
        val wordByWord = mapOf(
            WordByWord.OFF to Res.string.onboarding_wbw_off,
            WordByWord.ENGLISH to Res.string.onboarding_wbw_english,
            WordByWord.BANGLA to Res.string.onboarding_wbw_bangla,
        )
        PillTabs(
            options = WordByWord.entries,
            selected = prefs.wordByWord,
            onSelect = actions.onWordByWordChange,
            label = { stringResource(wordByWord.getValue(it)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Celestial.spacing.md))
    }
}

@Composable
private fun ColumnScope.AppearanceSection(settings: SettingsUiState, actions: YouTabActions) {
    val prefs = settings.prefs
    Section(Res.string.you_settings_appearance) {
        Spacer(Modifier.height(Celestial.spacing.sm))
        val themes = mapOf(
            ThemeMode.SYSTEM to Res.string.onboarding_theme_auto,
            ThemeMode.LIGHT to Res.string.onboarding_theme_dawn,
            ThemeMode.DARK to Res.string.onboarding_theme_night,
        )
        PillTabs(
            options = themes.keys.toList(),
            selected = if (prefs.themeMode == ThemeMode.SEPIA) ThemeMode.LIGHT else prefs.themeMode,
            onSelect = actions.onThemeModeChange,
            label = { stringResource(themes.getValue(it)) },
            modifier = Modifier.fillMaxWidth(),
        )
        ToggleRow(
            title = stringResource(Res.string.onboarding_reduce_motion),
            detail = stringResource(Res.string.onboarding_reduce_motion_detail),
            checked = prefs.reduceMotion,
            onCheckedChange = actions.onReduceMotionChange,
        )
    }
}

@Composable
private fun Label(text: StringResource) {
    BasicText(
        stringResource(text),
        style = Celestial.type.title.copy(color = Celestial.colors.ink),
        modifier = Modifier.padding(top = Celestial.spacing.md, bottom = Celestial.spacing.sm),
    )
}

@Composable
private fun LinkRow(title: String, detail: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = Celestial.colors
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = Celestial.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            BasicText(title, style = Celestial.type.title.copy(color = colors.ink))
            BasicText(detail, style = Celestial.type.caption.copy(color = colors.inkMuted))
        }
        Glyph(CelestialIcons.Chevron, tint = colors.inkMuted, size = Celestial.spacing.lg)
    }
}

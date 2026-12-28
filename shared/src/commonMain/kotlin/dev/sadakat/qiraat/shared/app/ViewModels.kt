@file:Suppress("TooManyFunctions") // One per ViewModel.

package dev.sadakat.qiraat.shared.app

import androidx.compose.runtime.Composable
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.sadakat.qiraat.core.domain.hifz.HifzTracker
import dev.sadakat.qiraat.core.domain.khatm.KhatmTracker
import dev.sadakat.qiraat.core.domain.stories.Story
import dev.sadakat.qiraat.shared.presentation.hifz.HifzSessionViewModel
import dev.sadakat.qiraat.shared.presentation.hifz.HifzViewModel
import dev.sadakat.qiraat.shared.presentation.home.HomeViewModel
import dev.sadakat.qiraat.shared.presentation.khatm.KhatmViewModel
import dev.sadakat.qiraat.shared.presentation.onboarding.OnboardingViewModel
import dev.sadakat.qiraat.shared.presentation.player.PlayerViewModel
import dev.sadakat.qiraat.shared.presentation.progress.ProgressViewModel
import dev.sadakat.qiraat.shared.presentation.reader.SurahReaderViewModel
import dev.sadakat.qiraat.shared.presentation.reels.ReelsViewModel
import dev.sadakat.qiraat.shared.presentation.roots.WordSheetViewModel
import dev.sadakat.qiraat.shared.presentation.stories.StoryViewModel
import dev.sadakat.qiraat.shared.presentation.tafsir.TafsirViewModel
import dev.sadakat.qiraat.shared.presentation.translation.TranslationsViewModel
import dev.sadakat.qiraat.shared.presentation.you.SettingsViewModel

// Each ViewModel built from the graph's ports, scoped (like any viewModel()) to the destination
// or screen that asks for it.

@Composable
internal fun QiraatGraph.homeViewModel(): HomeViewModel = viewModel {
    HomeViewModel(quranText, settings, downloads, player)
}

@Composable
internal fun QiraatGraph.progressViewModel(): ProgressViewModel =
    viewModel { ProgressViewModel(history, quranText, createSavedStateHandle(), now = ::now) }

@Composable
internal fun QiraatGraph.khatmViewModel(): KhatmViewModel = viewModel {
    KhatmViewModel(
        settings,
        KhatmTracker(settings, history, timings, today = ::today, background = background),
        quranText,
        player,
        khatmListening,
        now = ::now,
        background = background,
    )
}

private fun QiraatGraph.hifzTracker() = HifzTracker(settings, today = ::today, background = background)

@Composable
internal fun QiraatGraph.translationsViewModel(): TranslationsViewModel =
    viewModel { TranslationsViewModel(translations, settings) }

@Composable
internal fun QiraatGraph.hifzViewModel(): HifzViewModel = viewModel {
    HifzViewModel(hifzTracker(), quranText, now = ::now)
}

@Composable
internal fun QiraatGraph.hifzSessionViewModel(): HifzSessionViewModel =
    viewModel { HifzSessionViewModel(hifzTracker(), quranText, settings, player) }

@Composable
internal fun QiraatGraph.settingsViewModel(): SettingsViewModel = viewModel { SettingsViewModel(settings, player) }

@Composable
internal fun QiraatGraph.playerViewModel(): PlayerViewModel =
    viewModel { PlayerViewModel(player, quranText, settings, timings, wordMeanings) }

@Composable
internal fun QiraatGraph.readerViewModel(surah: Int, ayah: Int): SurahReaderViewModel = viewModel {
    SurahReaderViewModel(
        surah,
        ayah,
        quranText,
        settings,
        downloads,
        player,
        watch,
        history,
        wordMeanings,
        tajweedMarks,
        timings,
        wordAudio,
    )
}

@Composable
internal fun QiraatGraph.wordSheetViewModel(): WordSheetViewModel =
    viewModel { WordSheetViewModel(quranText, settings, wordMeanings, wordRoots, background) }

@Composable
internal fun QiraatGraph.tafsirViewModel(surah: Int): TafsirViewModel =
    viewModel { TafsirViewModel(surah, quranText, settings, tafsir, background) }

@Composable
internal fun QiraatGraph.reelsViewModel(): ReelsViewModel = viewModel {
    ReelsViewModel(player, quranText, settings, history, savedPassages, wordMeanings, now = ::now)
}

@Composable
internal fun QiraatGraph.storyViewModel(story: Story): StoryViewModel =
    viewModel { StoryViewModel(story, player, quranText, settings) }

@Composable
internal fun QiraatGraph.onboardingViewModel(): OnboardingViewModel =
    viewModel { OnboardingViewModel(settings, player, downloads, watch) }

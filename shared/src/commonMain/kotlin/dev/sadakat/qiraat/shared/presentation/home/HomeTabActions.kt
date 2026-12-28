package dev.sadakat.qiraat.shared.presentation.home

import dev.sadakat.qiraat.core.domain.stories.Story
import dev.sadakat.qiraat.shared.presentation.hifz.HifzActions
import dev.sadakat.qiraat.shared.presentation.khatm.KhatmActions

/** What Home's controls do. */
class HomeTabActions(
    val onOpenReader: (surah: Int, ayah: Int) -> Unit,
    val onContinuePlayPause: () -> Unit,
    val onOpenProgress: () -> Unit,
    val khatm: KhatmActions = KhatmActions(),
    val hifz: HifzActions = HifzActions(),
    val learn: LearnActions = LearnActions(),
)

/** What Home offers beside the Quran, where it does. */
data class LearnActions(val onOpenStory: (Story) -> Unit = {}, val onOpenHadith: () -> Unit = {})

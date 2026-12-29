package dev.sadakat.qiraat.shared.presentation.hadith

import dev.sadakat.qiraat.core.domain.hadith.HadithTopic

/** What the hadith's screens can do. */
data class HadithActions(
    val onQueryChange: (String) -> Unit = {},
    val onOpenTopic: (HadithTopic) -> Unit = {},
    val onOpenHadith: (id: Int) -> Unit = {},
    val onShare: (String) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onBack: () -> Unit = {},
)

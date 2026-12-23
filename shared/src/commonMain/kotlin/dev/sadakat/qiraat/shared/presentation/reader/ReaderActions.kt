package dev.sadakat.qiraat.shared.presentation.reader

import dev.sadakat.qiraat.core.domain.model.RecitationMode

/** What the reader's controls do; the route binds them to [SurahReaderViewModel] and navigation. */
data class ReaderActions(
    val onBack: () -> Unit = {},
    val onPlaySurah: () -> Unit = {},
    val onPlayAyah: (ayah: Int) -> Unit = {},
    /** Back to the reciting ayah, from the one the reader was opened at. */
    val onFollowRecitation: () -> Unit = {},
    /** On to the surah the recitation has gone on to. */
    val onTurnTo: (surah: Int) -> Unit = {},
    /** Says one word alone; offered only where the words' times are known. */
    val onSayWord: (ayah: Int, word: Int) -> Unit = { _, _ -> },
    /** Opens one word's root and form. */
    val onStudyWord: (ayah: Int, word: Int) -> Unit = { _, _ -> },
    val onShowAyahActions: (ayah: Int) -> Unit = {},
    val onDismissAyahActions: () -> Unit = {},
    /** Opens what an ayah means, explained. */
    val onExplain: (ayah: Int) -> Unit = {},
    val onRepeatAyah: (ayah: Int) -> Unit = {},
    val onShareAyah: (text: String) -> Unit = {},
    val onModeChange: (RecitationMode) -> Unit = {},
    val onDownload: () -> Unit = {},
    val onRemoveDownload: () -> Unit = {},
    /** Opens the reader's other actions; null where there are none (no watch app), which hides the button. */
    val onOpenMore: (() -> Unit)? = {},
    val onConsumeMessage: () -> Unit = {},
    val onOpenQuickSettings: () -> Unit = {},
    val onRetry: () -> Unit = {},
)

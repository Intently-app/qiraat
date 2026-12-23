package dev.sadakat.qiraat.shared.presentation.translation

import dev.sadakat.qiraat.core.domain.model.TranslationPack

/** What the translation sheet's rows do. */
data class TranslationActions(
    val onChoose: (TranslationPack?) -> Unit = {},
    val onUpdate: (TranslationPack) -> Unit = {},
    val onRemove: (TranslationPack) -> Unit = {},
)

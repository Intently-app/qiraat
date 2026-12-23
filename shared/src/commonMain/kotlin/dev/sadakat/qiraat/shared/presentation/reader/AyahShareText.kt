package dev.sadakat.qiraat.shared.presentation.reader

/**
 * An ayah as text to copy or share: the Arabic, its translation when there is one (with who it is by, where
 * [credit] says so), and where it's from ([reference], e.g. "— Al-Baqarah 2:255"), each a paragraph of its own.
 */
fun ayahShareText(arabic: String, translation: String?, reference: String, credit: String? = null): String {
    val meaning = translation?.trim()?.takeIf { it.isNotEmpty() }
    return listOfNotNull(
        arabic.trim(),
        meaning?.let { text -> credit?.let { "$text\n($it)" } ?: text },
        reference,
    ).joinToString("\n\n")
}

package dev.sadakat.qiraat.shared.presentation.translation

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.em
import dev.sadakat.qiraat.core.domain.model.Ayah
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.model.TranslationSource
import dev.sadakat.qiraat.shared.designsystem.Celestial

/**
 * This style for the ayahs' meaning out of [source], in its language: it runs right to left where that does, and
 * the phone picks the letters its readers expect (Nastaliq for Urdu, which needs taller lines). As it is where
 * [source] is null: the recitation's own translation.
 */
fun TextStyle.forTranslation(source: TranslationSource?): TextStyle =
    source?.let { inLanguage(it.pack.language) } ?: this

/** This style for text in [language] (ISO 639-1). */
private fun TextStyle.inLanguage(language: String): TextStyle = copy(
    localeList = LocaleList(language),
    textDirection = TextDirection.Content,
    lineHeight = if (language in NASTALIQ) NASTALIQ_LINE_HEIGHT.em else lineHeight,
)

/** Who the translation beside it is by, as [credit] says; nothing where that is null. */
@Composable
fun TranslationCredit(credit: String?, modifier: Modifier = Modifier, textAlign: TextAlign? = null) {
    if (credit == null) return
    BasicText(
        credit,
        modifier,
        style = Celestial.type.caption.copy(
            color = Celestial.colors.inkMuted,
            textAlign = textAlign ?: TextAlign.Unspecified,
        ),
    )
}

/** Whose the translations of these ayahs are, where they were chosen and not the recitation's own. */
val List<Ayah>.source: TranslationSource? get() = firstNotNullOfOrNull { it.chosen?.source }

/** Who the translations of these ayahs beside [track]'s recitation are by, chosen or the recitation's own. */
fun List<Ayah>.credit(track: Track): String? = source?.credit ?: firstOrNull()?.credit(track)

private val NASTALIQ = setOf("ur")
private const val NASTALIQ_LINE_HEIGHT = 2f

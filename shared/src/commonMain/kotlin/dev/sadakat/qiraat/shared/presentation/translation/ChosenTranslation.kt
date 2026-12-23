package dev.sadakat.qiraat.shared.presentation.translation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.em
import dev.sadakat.qiraat.core.domain.model.TranslationPack
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.translation_credit
import org.jetbrains.compose.resources.stringResource

private val LocalTranslation = staticCompositionLocalOf<TranslationPack?> { null }

/** Everything in [content] reads the ayahs' meaning in [pack]; null for the recitation's own translation. */
@Composable
fun ReadingIn(pack: TranslationPack?, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalTranslation provides pack, content = content)

/**
 * This style for the ayahs' meaning, in the language it is read in: it runs right to left where the language
 * does, and the phone picks the letters its readers expect (Nastaliq for Urdu, which needs taller lines).
 */
@Composable
@ReadOnlyComposable
fun TextStyle.forTranslation(): TextStyle = LocalTranslation.current?.let { inLanguage(it.language) } ?: this

/** This style for text in [language] (ISO 639-1). */
private fun TextStyle.inLanguage(language: String): TextStyle = copy(
    localeList = LocaleList(language),
    textDirection = TextDirection.Content,
    lineHeight = if (language in NASTALIQ) NASTALIQ_LINE_HEIGHT.em else lineHeight,
)

/** "Muhammad Junagarhi, QuranEnc.com": who a chosen translation is by; null for the recitation's own. */
@Composable
fun translationCredit(): String? = LocalTranslation.current?.let {
    stringResource(Res.string.translation_credit, it.translator)
}

private val NASTALIQ = setOf("ur")
private const val NASTALIQ_LINE_HEIGHT = 2f

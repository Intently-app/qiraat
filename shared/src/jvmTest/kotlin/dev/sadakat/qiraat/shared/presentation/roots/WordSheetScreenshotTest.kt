package dev.sadakat.qiraat.shared.presentation.roots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.sadakat.qiraat.core.domain.model.ArabicWords
import dev.sadakat.qiraat.core.domain.model.GrammaticalGender
import dev.sadakat.qiraat.core.domain.model.GrammaticalNumber
import dev.sadakat.qiraat.core.domain.model.VerbPerson
import dev.sadakat.qiraat.core.domain.model.VerbTense
import dev.sadakat.qiraat.core.domain.model.WordGrammar
import dev.sadakat.qiraat.core.domain.model.WordKind
import dev.sadakat.qiraat.core.domain.player.QuranWord
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.phoneSnapshot
import org.junit.Test

/** The word sheet over words of Al-Falaq and Al-Ikhlas, from the bundled text and analysis. */
class WordSheetScreenshotTest {

    private val created = WordSheetUi(
        word = QuranWord(113, 2, 3),
        surahName = "Al-Falaq",
        arabic = "خَلَقَ",
        meaning = "He created",
        wordCount = 4,
        grammar = WordGrammar(
            WordKind.VERB,
            VerbTense.PAST,
            VerbPerson(3, GrammaticalGender.MASCULINE, GrammaticalNumber.SINGULAR),
            root = "خلق",
            base = "خَلَقَ يَخْلُقُ",
            pattern = "فَعَلَ",
        ),
        placeCount = 260,
        places = listOf(
            place(QuranWord(96, 1, 4), "Al-Alaq", "ٱقْرَأْ بِٱسْمِ رَبِّكَ ٱلَّذِى خَلَقَ", 4, "created"),
            place(QuranWord(96, 2, 0), "Al-Alaq", "خَلَقَ ٱلْإِنسَٰنَ مِنْ عَلَقٍ", 0, "He created"),
        ),
    )

    @Test
    fun verbAtNight() = sheet("word_sheet_verb_night", night = true, created)

    @Test
    fun verbAtDawn() = sheet("word_sheet_verb_dawn", night = false, created)

    @Test
    fun theNameAtNight() = sheet(
        "word_sheet_name_night",
        night = true,
        WordSheetUi(
            word = QuranWord(112, 2, 0),
            surahName = "Al-Ikhlaas",
            arabic = "ٱللَّهُ",
            meaning = "Allah",
            wordCount = 2,
            grammar = WordGrammar(WordKind.ALLAH, base = "ٱللَّه"),
        ),
    )

    private fun place(word: QuranWord, surah: String, arabic: String, index: Int, meaning: String) =
        RootPlace(word, surah, arabic, ArabicWords.ranges(arabic)[index], meaning)

    private fun sheet(name: String, night: Boolean, state: WordSheetUi) = phoneSnapshot(name, night = night) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            CelestialSky(Modifier.fillMaxSize())
            GlassSurface(Modifier.padding(Celestial.spacing.sm), strong = true) {
                WordSheetContent(
                    state,
                    WordSheetActions(onHear = {}),
                    Modifier.padding(Celestial.spacing.gutter),
                )
            }
        }
    }
}

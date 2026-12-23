package dev.sadakat.qiraat.shared.presentation.translation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.sadakat.qiraat.core.domain.model.Ayah
import dev.sadakat.qiraat.core.domain.model.TranslatedAyah
import dev.sadakat.qiraat.core.domain.model.TranslationPacks
import dev.sadakat.qiraat.core.domain.model.TranslationSource
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.repository.PackState
import dev.sadakat.qiraat.core.testing.TestQuran
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.phoneSnapshot
import dev.sadakat.qiraat.shared.presentation.reader.ReaderActions
import dev.sadakat.qiraat.shared.presentation.reader.ReaderScreen
import dev.sadakat.qiraat.shared.presentation.reader.SurahReaderUiState
import org.junit.Test

/** Choosing a translation, and a page read in one that runs from the right. */
class TranslationScreenshotTest {

    private val states = listOf(
        PackState.Downloaded("1.1.3"),
        PackState.Downloading(49, 114),
        PackState.Failed,
        PackState.Downloaded("1.1.5", hasUpdate = true),
    )
    private val state = TranslationsUiState(
        chosen = TranslationPacks.all.first(),
        rows = TranslationPacks.all.mapIndexed { i, pack ->
            TranslationRow(pack, states.getOrElse(i) { PackState.Absent })
        },
    )

    @Test
    fun sheet() = phoneSnapshot("translation_sheet_night", night = true) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            CelestialSky(Modifier.fillMaxSize())
            GlassSurface(Modifier.padding(Celestial.spacing.sm), strong = true) {
                Column(Modifier.padding(Celestial.spacing.gutter)) {
                    TranslationSheetContent(state, TranslationActions())
                }
            }
        }
    }

    @Test
    fun rightToLeft() = phoneSnapshot("translation_reader_urdu_dawn", night = false) {
        ReaderScreen(
            state = SurahReaderUiState(surah = TestQuran.surah(112), ayahs = IKHLAS),
            pointer = WordPointer.Off,
            actions = ReaderActions(),
        )
    }

    private companion object {
        /** Al-Ikhlas as bundled, with the Urdu of Muhammad Junagarhi (QuranEnc.com, urdu_junagarhi 1.1.3). */
        val IKHLAS = listOf(
            "قُلْ هُوَ ٱللَّهُ أَحَدٌ" to
                "آپ کہہ دیجئے کہ وه اللہ تعالیٰ ایک (ہی) ہے.",
            "ٱللَّهُ ٱلصَّمَدُ" to
                "اللہ تعالیٰ بے نیاز ہے.[1]",
            "لَمْ يَلِدْ وَلَمْ يُولَدْ" to
                "نہ اس سے کوئی پیدا ہوا نہ وه کسی سے پیدا ہوا.[1]",
            "وَلَمْ يَكُن لَّهُۥ كُفُوًا أَحَدٌۢ" to
                "اور نہ کوئی اس کا ہمسر ہے.[1]",
        ).mapIndexed { index, (arabic, urdu) ->
            Ayah(
                112,
                index + 1,
                6222 + index,
                arabic,
                "",
                "",
                TranslatedAyah(urdu, TranslationSource(TranslationPacks.all.first(), "1.1.3")),
            )
        }
    }
}

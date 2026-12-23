package dev.sadakat.qiraat.shared.presentation.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.sadakat.qiraat.core.domain.model.Ayah
import dev.sadakat.qiraat.core.domain.model.TajweedMark
import dev.sadakat.qiraat.core.domain.model.TajweedRule
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.testing.TestQuran
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.phoneSnapshot
import org.junit.Test

/** Al-Falaq in tajweed colours, still and under the word pointer, and what the colours mean. */
class TajweedScreenshotTest {

    private val state = SurahReaderUiState(
        surah = TestQuran.surah(113),
        ayahs = FALAQ.mapIndexed { index, (arabic, _) -> Ayah(113, index + 1, 6226 + index, arabic, "", "") },
        tajweed = FALAQ.withIndex().associate { (index, ayah) -> index + 1 to marks(ayah.second) },
        showTranslation = false,
    )

    @Test
    fun readingAtNight() = reader("tajweed_reader_night", night = true, WordPointer.Off)

    @Test
    fun readingAtDawn() = reader("tajweed_reader_dawn", night = false, WordPointer.Off)

    @Test
    fun recitingAtNight() = reader("tajweed_reciting_night", night = true, WordPointer.Reciting(2), playing = 3)

    @Test
    fun recitingAtDawn() = reader("tajweed_reciting_dawn", night = false, WordPointer.Reciting(2), playing = 3)

    @Test
    fun legendAtNight() = legend("tajweed_legend_night", night = true)

    @Test
    fun legendAtDawn() = legend("tajweed_legend_dawn", night = false)

    private fun reader(name: String, night: Boolean, pointer: WordPointer, playing: Int? = null) =
        // Without the sky's motion, which the reader's own pictures show: two of these took over a minute.
        phoneSnapshot(name, night = night, reduceMotion = true) {
            ReaderScreen(state.copy(playingAyah = playing, followAlong = false), pointer, ReaderActions())
        }

    private fun legend(name: String, night: Boolean) = phoneSnapshot(name, night = night) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            CelestialSky(Modifier.fillMaxSize())
            GlassSurface(Modifier.padding(Celestial.spacing.sm), strong = true) {
                Column(Modifier.padding(Celestial.spacing.gutter)) { TajweedLegend() }
            }
        }
    }

    private companion object {
        /** The bundled text and marks (`quran/text`, `quran/tajweed`) of surah 113. */
        val FALAQ = listOf(
            "قُلْ أَعُوذُ بِرَبِّ ٱلْفَلَقِ" to "s21-22,q28-29",
            "مِن شَرِّ مَا خَلَقَ" to "k2-6,q18-19",
            "وَمِن شَرِّ غَاسِقٍ إِذَا وَقَبَ" to "k4-8,q30-31",
            "وَمِن شَرِّ ٱلنَّفَّٰثَٰتِ فِى ٱلْعُقَدِ" to "k4-8,s12-13,s13-14,g14-17,t20-21,t23-24,s31-32,q38-39",
            "وَمِن شَرِّ حَاسِدٍ إِذَا حَسَدَ" to "k4-8,q30-31",
        )

        val RULES = mapOf(
            's' to TajweedRule.SILENT,
            't' to TajweedRule.MADD_2,
            'v' to TajweedRule.MADD_2_4_6,
            'f' to TajweedRule.MADD_4_5,
            'x' to TajweedRule.MADD_6,
            'g' to TajweedRule.GHUNNAH,
            'd' to TajweedRule.IDGHAM,
            'k' to TajweedRule.IKHFA,
            'b' to TajweedRule.IQLAB,
            'q' to TajweedRule.QALQALAH,
        )

        fun marks(row: String): List<TajweedMark> = row.split(',').map { mark ->
            val (start, end) = mark.drop(1).split('-').map(String::toInt)
            TajweedMark(start, end, RULES.getValue(mark.first()))
        }
    }
}

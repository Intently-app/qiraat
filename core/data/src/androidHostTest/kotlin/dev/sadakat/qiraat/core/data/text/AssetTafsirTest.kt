package dev.sadakat.qiraat.core.data.text

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.core.data.quranAssets
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.repository.TafsirLanguage
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The bundled explanations. */
@RunWith(AndroidJUnit4::class)
class AssetTafsirTest {

    private val tafsir = AssetTafsir(ApplicationProvider.getApplicationContext<Context>().quranAssets())

    @Test
    fun `every ayah is explained once in each language`() = runTest {
        for (language in TafsirLanguage.entries) {
            for (surah in 1..QuranMeta.SURAH_COUNT) {
                val explained = tafsir.explanations(surah, language).flatMap { it.firstAyah..it.lastAyah }
                assertEquals("$surah in $language", (1..QuranMeta.ayahCount(surah)).toList(), explained)
            }
        }
    }

    @Test
    fun `the Bangla begins with its words, and no letter in it is broken`() = runTest {
        for (surah in 1..QuranMeta.SURAH_COUNT) {
            for (explanation in tafsir.explanations(surah, TafsirLanguage.BANGLA)) {
                val where = "$surah:${explanation.firstAyah}"
                assertTrue(where, explanation.text.first() !in '০'..'৯')
                assertTrue(where, explanation.text.all { it in BANGLA || it in ARABIC || it in SIGNS })
            }
        }
    }

    private companion object {
        val BANGLA = '\u0980'..'\u09ff'
        val ARABIC = '\u0600'..'\u06ff'

        /** Around the words; a dash only stands between them, and none in the Bangla does. */
        const val SIGNS = " \n।,.;:!?()[]‘’“”-\ufd3e\ufd3f"
    }
}

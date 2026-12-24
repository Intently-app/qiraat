package dev.sadakat.qiraat.core.data.text

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.core.data.quranAssets
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.TajweedMark
import dev.sadakat.qiraat.core.domain.model.TajweedRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The bundled tajweed against the bundled text. */
@RunWith(AndroidJUnit4::class)
class AssetTajweedMarksTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val tajweed = AssetTajweedMarks(context.quranAssets())
    private val text = AssetQuranText(context.quranAssets())

    @Test
    fun `every mark lies on its ayah's letters, in order, and qalqalah on its five`() = runTest {
        for (surah in 1..QuranMeta.SURAH_COUNT) {
            val marks = tajweed.marks(surah)
            val ayahs = text.ayahs(surah)
            assertEquals(ayahs.map { it.number }.toSet(), marks.keys)
            for (ayah in ayahs) {
                var last = 0
                for (mark in marks.getValue(ayah.number)) {
                    val where = "$surah:${ayah.number} $mark"
                    assertTrue(where, mark.start in last until mark.end && mark.end <= ayah.arabic.length)
                    if (mark.rule == TajweedRule.QALQALAH) assertTrue(where, ayah.arabic[mark.start] in "قطبجد")
                    last = mark.end
                }
            }
        }
    }

    @Test
    fun `marks are read by their letter, and an unknown one is refused`() {
        assertEquals(
            mapOf(1 to listOf(TajweedMark(3, 5, TajweedRule.QALQALAH)), 2 to emptyList()),
            TajweedParser.parse("""["q3-5",""]"""),
        )
        assertThrows(IllegalArgumentException::class.java) { TajweedParser.parse("""["z3-5"]""") }
    }
}

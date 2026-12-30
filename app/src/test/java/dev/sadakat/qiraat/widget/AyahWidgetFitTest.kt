package dev.sadakat.qiraat.widget

import android.app.Application
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.action.action
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.core.data.quranAssets
import dev.sadakat.qiraat.core.data.text.AssetQuranText
import dev.sadakat.qiraat.core.domain.model.ThemeMode
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.reels.AyahOfTheDay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The widget measures its texts before the home screen draws them: what it counts on must be what is drawn. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w411dp-h891dp-mdpi")
class AyahWidgetFitTest {

    private val look = WidgetLook(ThemeMode.LIGHT)
    private var named = 0

    @Test
    fun `no text is cut in English, whatever the ayah and the size`() =
        nothingIsCut(Track.ENGLISH, "Saheeh International")

    @Test
    fun `no text is cut in Bangla, whatever the ayah and the size`() = nothingIsCut(Track.BANGLA, "Muhiuddin Khan")

    private fun nothingIsCut(language: Track, translator: String) {
        val cut = listOf(1f, LARGE).flatMap { scale ->
            RuntimeEnvironment.setFontScale(scale)
            cutAt(scale, language, translator)
        }
        assertEquals("${cut.size} cut", emptyList<String>(), cut)
        assertTrue("the translator is named where there is room, not $named times", named > AyahOfTheDay.ayahs.size)
    }

    private fun cutAt(scale: Float, language: Track, translator: String): List<String> = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val text = AssetQuranText(context.quranAssets())
        val home = FrameLayout(context)
        AyahOfTheDay.ayahs.flatMap { ref ->
            val ayah = text.ayahs(ref.surah)[ref.ayah - 1]
            val state = AyahState(ref, "Al-Baqara", ayah.arabic, ayah.translation(language).orEmpty(), translator)
            SIZES.flatMap { size ->
                home.show(context, size) { AyahContent(state, look, action {}) }
                val texts = home.all().filterIsInstance<TextView>().filter { it.visibility == View.VISIBLE }.toList()
                if (texts.any { it.text.toString() == translator }) named++
                texts.filter { it.layout.height > it.height }.map {
                    "$ref at $size x$scale: ${it.layout.height - it.height} px of ${it.text.take(SHOWN)}"
                }
            }
        }
    }

    private companion object {
        const val LARGE = 1.3f
        const val SHOWN = 20
        val SIZES = listOf(220.dp, 290.dp).flatMap { width ->
            listOf(180.dp, 220.dp, 260.dp, 300.dp).map { DpSize(width, it) }
        }
    }
}

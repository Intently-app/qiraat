package dev.sadakat.qiraat.widget

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.core.data.quranAssets
import dev.sadakat.qiraat.core.data.text.AssetQuranText
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.reels.AyahOfTheDay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w411dp-h891dp-mdpi")
class ArabicPictureTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val pictures = ArabicPicture(context)

    @Test
    fun `text is as large as it fits, and nothing is drawn where it can't be whole`() {
        val text = "فَإِنَّ مَعَ ٱلْعُسْرِ يُسْرًا"
        val large = pictures.fitting(text, width = 300, height = 200)!!
        val small = pictures.fitting(text, width = 300, height = large.height - 1)!!
        assertTrue(small.height < large.height)
        assertNull(pictures.fitting(text, width = 300, height = 10))
        assertTrue(pictures.smallest(text, width = 60).height > small.height)
    }

    /** In four cells by two, the size the widget is first given, as Android counts them for a phone (276 by 220 dp). */
    @Test
    fun `every ayah of the day fits with its translation`() = runBlocking {
        val text = AssetQuranText(context.quranAssets())
        val width = 276 - 32
        val cut = AyahOfTheDay.ayahs.filter { ref ->
            val ayah = text.ayahs(ref.surah)[ref.ayah - 1]
            val room = 220 - 32 - pictures.above("Al-Baqara 2:152", width)
            listOf(Track.ENGLISH, Track.BANGLA).any { language ->
                val below = pictures.below(ayah.translation(language).orEmpty(), width)
                pictures.fitting(ayah.arabic, width, room - below) == null
            }
        }
        assertEquals(emptyList<Any>(), cut)
    }
}

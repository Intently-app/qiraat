package dev.sadakat.qiraat

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.shared.app.AppOpening
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class OpeningIntentTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `an intent says which place to open`() {
        for (opening in listOf(
            AppOpening.Home,
            AppOpening.Player,
            AppOpening.Progress,
            AppOpening.Reader(surah = 2, ayah = 255),
        )) {
            assertEquals(opening, MainActivity.openingOf(MainActivity.opening(context, opening)))
        }
    }

    @Test
    fun `a shared link opens its ayah, and Android gives the app only links to surahs`() {
        fun link(path: String) = Intent(Intent.ACTION_VIEW, "https://qiraat.liveintently.app$path".toUri())
            .addCategory(Intent.CATEGORY_BROWSABLE).setPackage(context.packageName)

        fun opens(path: String) = context.packageManager.resolveActivity(link(path), 0) != null
        assertEquals(AppOpening.Reader(18, 10), MainActivity.openingOf(link("/surah/18-al-kahf/#ayah-10")))
        assertEquals(AppOpening.Reader(18, 0), MainActivity.openingOf(link("/surah/18-al-kahf/")))
        assertTrue(opens("/surah/18-al-kahf/#ayah-10"))
        for (page in listOf("/", "/surah/", "/privacy/")) assertFalse(page, opens(page))
    }

    @Test
    fun `an intent from elsewhere, or of an ayah there isn't, opens nothing in particular`() {
        assertNull(MainActivity.openingOf(null))
        assertNull(MainActivity.openingOf(Intent(Intent.ACTION_MAIN)))
        for ((surah, ayah) in listOf(0 to 1, 115 to 1, 1 to 8, 2 to 0)) {
            assertNull(MainActivity.openingOf(MainActivity.opening(context, AppOpening.Reader(surah, ayah))))
        }
        val odd = MainActivity.opening(context, AppOpening.Home)
        odd.putExtra(odd.extras!!.keySet().single(), "2:255:3")
        assertNull(MainActivity.openingOf(odd))
    }
}

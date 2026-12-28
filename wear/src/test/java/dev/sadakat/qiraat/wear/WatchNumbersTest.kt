package dev.sadakat.qiraat.wear

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The watch's text is English in every language, and its numbers are written the same way. */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class WatchNumbersTest {

    @Test
    fun `numbers don't change with the watch's language`() {
        for (language in listOf("en", "bn", "ar", "fa")) {
            RuntimeEnvironment.setQualifiers(language)
            val watch = ApplicationProvider.getApplicationContext<Application>()
            assertEquals(language, "Ayah 12 of 286", watch.getString(R.string.tile_progress, 12, 286))
            assertEquals(language, "64%", watch.getString(R.string.download_progress, 64))
            assertEquals(language, "Day 3 of 30", watch.getString(R.string.khatm_tile_day, 3, 30))
        }
    }
}

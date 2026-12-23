package dev.sadakat.qiraat.service

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.media3.session.MediaBrowser
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class QuranPlaybackServiceTest {

    @get:Rule
    val hilt = HiltAndroidRule(this)

    @Inject
    lateinit var session: MediaLibrarySession

    @Inject
    lateinit var settings: QuranSettings

    @Before
    fun inject() = hilt.inject()

    /** A session's id is its process's: the next test makes its own. */
    @After
    fun release() = session.release()

    @Test
    fun `the service registers its session so Media3 posts the media notification`() {
        // Media3 only adds a session (and with it the notification + foreground handling) when a
        // controller connects. The app drives its player directly, so nothing ever connects:
        // found on a Galaxy Watch, where playback ran with no notification or controls.
        val service = Robolectric.buildService(QuranPlaybackService::class.java).create().get()

        assertEquals(1, service.sessions.size)
    }

    @Test
    fun `a media browser finds the lists, and playing an item queues the surah`() {
        Robolectric.buildService(QuranPlaybackService::class.java).create()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val service = ComponentName(context, QuranPlaybackService::class.java)
        shadowOf(context as Application).setComponentNameAndServiceForBindService(
            service,
            Robolectric.setupService(QuranPlaybackService::class.java)
                .onBind(Intent("androidx.media3.session.MediaLibraryService").setComponent(service)),
        )
        val browser = MediaBrowser.Builder(context, SessionToken(context, service)).buildAsync().await()

        val root = browser.getLibraryRoot(null).await().value!!
        val lists = browser.getChildren(root.mediaId, 0, Int.MAX_VALUE, null).await().value!!
        assertEquals(listOf("recent", "surahs", "downloaded"), lists.map { it.mediaId })
        val surahs = browser.getChildren("surahs", 0, Int.MAX_VALUE, null).await().value!!
        assertEquals(114, surahs.size)

        browser.setMediaItem(surahs[17])
        awaitMain { browser.currentMediaItem?.mediaId?.startsWith("18:") == true }
        assertTrue(browser.mediaMetadata.title.toString().startsWith("Al-Kahf"))
        // The place is saved on this thread: left halfway, the next test would wait for it for ever.
        awaitMain { runBlocking { settings.lastPosition.first() }?.ref?.surah == 18 }
        browser.release()
    }

    private fun <T> ListenableFuture<T>.await(): T {
        awaitMain { isDone }
        return get()
    }

    private fun awaitMain(done: () -> Boolean) {
        val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(20)
        while (!done()) {
            check(System.nanoTime() < end) { "Timed out" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }
}

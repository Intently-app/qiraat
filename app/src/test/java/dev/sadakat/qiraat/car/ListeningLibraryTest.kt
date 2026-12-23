package dev.sadakat.qiraat.car

import android.app.Application
import androidx.media3.common.MediaItem
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.repository.LastPosition
import dev.sadakat.qiraat.core.domain.repository.SurahDownloadState
import dev.sadakat.qiraat.core.testing.FakeListeningHistory
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import dev.sadakat.qiraat.core.testing.FakeSurahDownloads
import dev.sadakat.qiraat.core.testing.TestQuran
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class ListeningLibraryTest {

    private val settings = FakeQuranSettings(mode = RecitationMode.ARABIC_ENGLISH)
    private val history = FakeListeningHistory()
    private val downloads = FakeSurahDownloads()
    private val text = FakeQuranText(
        TestQuran.allSurahs.map { if (it.number == 36) it.copy(nameEnglish = "Yaseen") else it },
    )
    private val library =
        ListeningLibrary(ApplicationProvider.getApplicationContext(), text, settings, history, downloads)

    private suspend fun ids(parent: String, personal: Boolean = true) =
        library.children(parent, personal)?.map(MediaItem::mediaId)

    @Test
    fun `a car gets three lists, which open and don't play`() = runTest {
        val lists = library.children(ListeningLibrary.ROOT, personal = true)!!

        assertEquals(listOf("recent", "surahs", "downloaded"), lists.map(MediaItem::mediaId))
        for (list in lists) {
            assertEquals(true, list.mediaMetadata.isBrowsable)
            assertEquals(false, list.mediaMetadata.isPlayable)
            assertEquals("android.resource", list.mediaMetadata.artworkUri?.scheme)
        }
    }

    @Test
    fun `any other app sees the surahs, and nothing of what was heard or downloaded`() = runTest {
        settings.saveLastPosition(LastPosition(AyahRef(2, 255), RecitationMode.ARABIC_ONLY))

        assertEquals(listOf("surahs"), ids(ListeningLibrary.ROOT, personal = false))
        assertNull(ids(ListeningLibrary.RECENT, personal = false))
        assertNull(ids(ListeningLibrary.DOWNLOADED, personal = false))
        assertNull(library.item(ListeningLibrary.CONTINUE, personal = false))
        assertEquals(114, ids(ListeningLibrary.SURAHS, personal = false)?.size)
    }

    @Test
    fun `recent begins with where it was last, then the surahs heard, the latest first`() = runTest {
        assertEquals(emptyList<String>(), ids(ListeningLibrary.RECENT))

        settings.saveLastPosition(LastPosition(AyahRef(2, 255), RecitationMode.ARABIC_ONLY))
        history.recordHeard(AyahRef(18, 1), atMs = 1)
        history.recordHeard(AyahRef(2, 1), atMs = 2)

        assertEquals(listOf("continue", "surah/2", "surah/18"), ids(ListeningLibrary.RECENT))
        val item = library.item(ListeningLibrary.CONTINUE, personal = true)!!
        assertTrue(item.mediaMetadata.subtitle.toString().endsWith("2:255"))
        assertEquals(Start(2, 255, RecitationMode.ARABIC_ONLY), library.startOf(ListeningLibrary.CONTINUE))
    }

    @Test
    fun `downloaded holds a surah once every recording the chosen way needs is there`() = runTest {
        downloads.setState(36, Track.ARABIC, SurahDownloadState.Downloaded)
        assertEquals(emptyList<String>(), ids(ListeningLibrary.DOWNLOADED))

        downloads.setState(36, Track.ENGLISH, SurahDownloadState.Downloaded)
        assertEquals(listOf("surah/36"), ids(ListeningLibrary.DOWNLOADED))
    }

    @Test
    fun `a surah begins with its basmala, where it has one`() = runTest {
        assertEquals(Start(18, 0, RecitationMode.ARABIC_ENGLISH), library.startOf("surah/18"))
        assertEquals(Start(9, 1, RecitationMode.ARABIC_ENGLISH), library.startOf("surah/9"))
        for (id in listOf("surah/0", "surah/115", "surah/x", "surahs", "")) assertNull(id, library.startOf(id))
        assertNull(library.children("elsewhere", personal = true))
    }

    @Test
    fun `spoken words play the surah they name, else where it was last, else Al-Fatiha`() = runTest {
        assertEquals(1, library.startOfSpoken("some recitation").surah)
        settings.saveLastPosition(LastPosition(AyahRef(2, 255), RecitationMode.ARABIC_ONLY))

        assertEquals(36, library.startOfSpoken("play surah Yasin").surah)
        assertEquals(255, library.startOfSpoken("").ayah)
        assertEquals("surah/36", library.search("yaseen").single().mediaId)
    }
}

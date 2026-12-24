package dev.sadakat.qiraat.core.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.core.domain.hifz.HifzMark
import dev.sadakat.qiraat.core.domain.hifz.HifzPlan
import dev.sadakat.qiraat.core.domain.hifz.HifzRecord
import dev.sadakat.qiraat.core.domain.hifz.HifzSchedule
import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.domain.khatm.KhatmPlan
import dev.sadakat.qiraat.core.domain.model.ArabicReciter
import dev.sadakat.qiraat.core.domain.model.ArabicTextSize
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.BanglaVoice
import dev.sadakat.qiraat.core.domain.model.ReadingPrefs
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.ThemeMode
import dev.sadakat.qiraat.core.domain.model.UiStyle
import dev.sadakat.qiraat.core.domain.model.WordByWord
import dev.sadakat.qiraat.core.domain.player.PlaybackSpeed
import dev.sadakat.qiraat.core.domain.rating.RatingMemory
import dev.sadakat.qiraat.core.domain.reels.ReelQueue
import dev.sadakat.qiraat.core.domain.reels.ReelsPrefs
import dev.sadakat.qiraat.core.domain.repository.LastPosition
import dev.sadakat.qiraat.core.domain.repository.voices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * The `preferencesDataStore` delegate is process-wide and keeps its state in memory between test
 * methods, so the tests that read unwritten state must run before the ones that write.
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
@RunWith(AndroidJUnit4::class)
class DataStoreQuranSettingsTest {

    private lateinit var settings: DataStoreQuranSettings

    @Before
    fun setUp() {
        settings = quranSettings(ApplicationProvider.getApplicationContext<Context>())
    }

    @Test
    fun `a new install, with no settings yet, has not been onboarded`() = runTest {
        assertFalse(settings.onboardingDone.first())
    }

    @Test
    fun `banglaVoice defaults to the islamic foundation`() = runTest {
        assertEquals(BanglaVoice.ISLAMIC_FOUNDATION, settings.banglaVoice.first())
    }

    @Test
    fun `lastPosition is null before anything has played`() = runTest {
        assertNull(settings.lastPosition.first())
    }

    @Test
    fun `mode defaults to arabic and bangla`() = runTest {
        assertEquals(RecitationMode.ARABIC_BANGLA, settings.mode.first())
    }

    @Test
    fun `saveLastPosition round trips the last position`() = runTest {
        val position = LastPosition(AyahRef(surah = 2, ayah = 255), RecitationMode.ARABIC_ENGLISH)

        settings.saveLastPosition(position)

        assertEquals(position, settings.lastPosition.first())
    }

    @Test
    fun `setMode round trips the chosen mode`() = runTest {
        settings.setMode(RecitationMode.ARABIC_ONLY)

        assertEquals(RecitationMode.ARABIC_ONLY, settings.mode.first())
    }

    @Test
    fun `playbackSpeed defaults to normal speed`() = runTest {
        assertEquals(PlaybackSpeed.X1, settings.playbackSpeed.first())
    }

    @Test
    fun `readingPrefs default to the comfortable middle`() = runTest {
        assertEquals(ReadingPrefs(), settings.readingPrefs.first())
    }

    @Test
    fun `reels start with no queue and default prefs`() = runTest {
        assertNull(settings.reelQueue.first())
        assertEquals(ReelsPrefs(), settings.reelsPrefs.first())
    }

    @Test
    fun `saveReelQueue round trips the round and position`() = runTest {
        val queue = ReelQueue(order = listOf(4, 2, 0, 1, 3), position = 2, round = 3)

        settings.saveReelQueue(queue)

        assertEquals(queue, settings.reelQueue.first())
    }

    @Test
    fun `updateReelsPrefs round trips loop and the hint`() = runTest {
        settings.updateReelsPrefs { it.copy(loop = true) }
        settings.updateReelsPrefs { it.copy(hintSeen = true) }

        assertEquals(ReelsPrefs(loop = true, hintSeen = true), settings.reelsPrefs.first())
    }

    @Test
    fun `setKhatmPlan round trips a plan, and its end`() = runTest {
        val plan = KhatmPlan(KhatmGoal.JuzRange(29, 30), days = 7, startDay = 20_000, startedAtMs = 5)

        settings.setKhatmPlan(plan)
        assertEquals(plan, settings.khatmPlan.first())

        settings.setKhatmPlan(null)
        assertNull(settings.khatmPlan.first())
    }

    @Test
    fun `updateHifzPlan round trips a plan with its ayahs, and its end`() = runTest {
        val plan = HifzPlan(
            KhatmGoal.JuzRange(30, 30),
            newPerDay = 3,
            repeats = 5,
            lastSurahFirst = true,
            records = mapOf(
                6236 to HifzRecord(6236, step = 2, learnedDay = 20_000, reviewedDay = 20_004, dueDay = 20_011),
            ),
        )

        settings.updateHifzPlan { plan }
        assertEquals(plan, settings.hifzPlan.first())

        settings.updateHifzPlan { null }
        assertNull(settings.hifzPlan.first())
    }

    @Test
    fun `marks made at once are all kept, and none brings an ended plan back`() = runTest {
        val plan = HifzPlan(KhatmGoal.JuzRange(30, 30), newPerDay = 3, repeats = 5, lastSurahFirst = false)
        settings.updateHifzPlan { plan }
        (1..MARKS).map { n ->
            launch(Dispatchers.Default) {
                settings.updateHifzPlan { it?.let { plan -> HifzSchedule.marked(plan, n, HifzMark.SOLID, 20_000) } }
            }
        }.joinAll()
        assertEquals((1..MARKS).toSet(), settings.hifzPlan.first()!!.records.keys)

        val late = (1..MARKS).map { n ->
            launch(Dispatchers.Default) {
                settings.updateHifzPlan { it?.let { plan -> HifzSchedule.marked(plan, n, HifzMark.SHAKY, 20_001) } }
            }
        }
        settings.updateHifzPlan { null }
        late.joinAll()
        assertNull(settings.hifzPlan.first())
    }

    @Test
    fun `updateRatingMemory round trips, from nothing used or asked`() = runTest {
        assertEquals(RatingMemory(), settings.ratingMemory.first())

        settings.updateRatingMemory { it.used(nowMs = 5).asked(nowMs = 7) }

        assertEquals(RatingMemory(daysUsed = 1, lastDayAtMs = 5, lastAskedAtMs = 7), settings.ratingMemory.first())
    }

    @Test
    fun `the reciter is Alafasy until another is chosen`() = runTest {
        assertEquals(ArabicReciter.ALAFASY, settings.arabicReciter.first())

        settings.setArabicReciter(ArabicReciter.HUSARY_MUALLIM)

        assertEquals(ArabicReciter.HUSARY_MUALLIM, settings.voices.first().arabic)
    }

    @Test
    fun `setBanglaVoice round trips the chosen voice`() = runTest {
        settings.setBanglaVoice(BanglaVoice.SAYED_ISMAT_TOHA)

        assertEquals(BanglaVoice.SAYED_ISMAT_TOHA, settings.banglaVoice.first())
    }

    @Test
    fun `the next surah follows until turned off`() = runTest {
        assertEquals(true, settings.playOn.first())

        settings.setPlayOn(false)

        assertEquals(false, settings.playOn.first())
    }

    @Test
    fun `setPlaybackSpeed round trips the chosen speed`() = runTest {
        settings.setPlaybackSpeed(PlaybackSpeed.X1_25)

        assertEquals(PlaybackSpeed.X1_25, settings.playbackSpeed.first())
    }

    @Test
    fun `updateReadingPrefs round trips every field and builds on the stored prefs`() = runTest {
        val changed = ReadingPrefs(
            arabicTextSize = ArabicTextSize.XLARGE,
            showTranslation = false,
            followAlong = false,
            wordByWord = WordByWord.BANGLA,
            tajweed = true,
            themeMode = ThemeMode.LIGHT,
            dynamicColor = true,
            uiStyle = UiStyle.GLASS,
            reduceMotion = true,
        )
        settings.updateReadingPrefs { changed }
        settings.updateReadingPrefs { it.copy(showTranslation = true) }

        assertEquals(changed.copy(showTranslation = true), settings.readingPrefs.first())
    }

    @Test
    fun `a page saved as sepia is dawn, and an unknown one is the default`() {
        assertEquals(ThemeMode.LIGHT, themeMode("SEPIA"))
        assertEquals(ThemeMode.entries, ThemeMode.entries.map { themeMode(it.name) })
        assertNull(themeMode("PAPYRUS"))
    }

    // Runs after the tests above have written settings (names in ascending order), like an update
    // from a version without onboarding.
    @Test
    fun `then someone who already has settings counts as onboarded`() = runTest {
        assertTrue(settings.onboardingDone.first())
    }

    @Test
    fun `then setOnboardingDone round trips, over the settings' fallback`() = runTest {
        settings.setOnboardingDone(false)
        assertFalse(settings.onboardingDone.first())

        settings.setOnboardingDone(true)
        assertTrue(settings.onboardingDone.first())
    }

    @Test
    fun `the chosen translation is kept until it is let go`() = runTest {
        assertNull(settings.translation.first())
        settings.setTranslation("urdu_junagarhi")
        assertEquals("urdu_junagarhi", settings.translation.first())
        settings.setTranslation(null)
        assertNull(settings.translation.first())
    }

    private companion object {
        const val MARKS = 50
    }
}

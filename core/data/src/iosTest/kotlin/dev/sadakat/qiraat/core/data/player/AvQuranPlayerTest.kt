package dev.sadakat.qiraat.core.data.player

import dev.sadakat.qiraat.core.data.applicationSupportDirectory
import dev.sadakat.qiraat.core.data.audio.UrlSessionSurahDownloads
import dev.sadakat.qiraat.core.domain.audio.QuranAudioUrls
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.PlaybackProgress
import dev.sadakat.qiraat.core.domain.player.RepeatSetting
import dev.sadakat.qiraat.core.domain.player.SleepOption
import dev.sadakat.qiraat.core.domain.player.SleepTimerStatus
import dev.sadakat.qiraat.core.domain.repository.LastPosition
import dev.sadakat.qiraat.core.testing.FakeAudioTimings
import dev.sadakat.qiraat.core.testing.FakeListeningHistory
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import dev.sadakat.qiraat.core.testing.SlowQuranSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import platform.Foundation.NSDate
import platform.Foundation.NSRunLoop
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.runUntilDate
import platform.Foundation.timeIntervalSinceNow
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * [AvQuranPlayer] with the real AVPlayer, in the simulator (`scripts/local-ci/ios-player-tests.sh`): Al-Ikhlaas
 * as four silent files of two seconds. A test waits for what should happen and never for a time, so a busy Mac
 * makes it slower, not red.
 */
class AvQuranPlayerTest {

    private val files = applicationSupportDirectory().toString().toPath() / "quran_audio"
    private val settings = FakeQuranSettings(mode = RecitationMode.ARABIC_ONLY).apply { playOn.value = false }

    /** The settings as the player reads them: at once, unless a test lets a queue wait. */
    private val slow = SlowQuranSettings(settings).apply { ready.complete(Unit) }
    private val history = FakeListeningHistory()
    private val scope = CoroutineScope(Dispatchers.Main)
    private val player: AvQuranPlayer

    /** What a screen would show, and all it has shown. */
    private var shown = PlaybackProgress.START
    private val places = mutableListOf<Pair<Int, Long>>()
    private val states = mutableListOf<NowPlaying>()

    init {
        FileSystem.SYSTEM.deleteRecursively(files)
        FileSystem.SYSTEM.createDirectories(files)
        for (ayah in 1..AYAHS) writeSilence(ayah)
        player = AvQuranPlayer(
            FakeQuranText(),
            slow,
            FakeAudioTimings(defaultDurationMs = AYAH_MS),
            history,
            UrlSessionSurahDownloads(),
        )
        scope.launch {
            player.progress.collect {
                shown = it
                // The ayah by the position itself: the state may have moved on since it was sent.
                places += (it.surahPositionMs / AYAH_MS).toInt() to it.itemPositionMs
            }
        }
        scope.launch { player.nowPlaying.collect { playing -> playing?.let(states::add) } }
    }

    @AfterTest
    fun tearDown() {
        player.stop()
        scope.cancel()
        FileSystem.SYSTEM.deleteRecursively(files)
    }

    @Test
    fun the_position_runs_while_an_ayah_plays() {
        play(ayah = 2)

        await("the position runs") { shown.itemPositionMs > 500 }

        assertEquals(startOf(2) + shown.itemPositionMs, shown.surahPositionMs)
        assertEquals((AYAHS + 1) * AYAH_MS, shown.surahDurationMs)
    }

    @Test
    fun an_ayahs_end_leads_to_the_next_and_counts_as_heard() {
        play(ayah = 2)

        await("ayah 3 plays") { now.isPlaying && ranIn(ayah = 3) }

        assertEquals(listOf(0, 1, 0, 0), heard())
        assertTrue(states.dropWhile { !it.isPlaying }.all { it.isPlaying }, "It never looks paused in between")
    }

    @Test
    fun a_pause_keeps_the_place_and_play_goes_on_from_there() {
        play(ayah = 2)
        await("half a second in") { shown.itemPositionMs > 500 }

        player.togglePlayPause()
        await("it is paused") { !now.isPlaying }
        letPass(seconds = 0.3)
        val place = shown.itemPositionMs
        letPass(seconds = 0.5)
        assertEquals(place, shown.itemPositionMs, "It stands")

        places.clear()
        player.togglePlayPause()
        await("it plays on") { now.isPlaying && shown.itemPositionMs > place + 200 }
        assertEquals(2, now.ayah)
        assertTrue(places.all { (_, ms) -> ms >= place }, "From $place, not from the start: $places")
    }

    @Test
    fun moving_to_another_ayah_while_paused_shows_the_chosen_place_at_once() {
        play(ayah = 2)
        player.togglePlayPause()
        await("it is paused") { !now.isPlaying }

        val shownPlaces = mutableSetOf<Long>()
        val watch = scope.launch { player.progress.collect { shownPlaces += it.surahPositionMs } }
        // More than one, as a file that is ready at once leaves no time for a wrong place to show.
        for (ayah in listOf(4, 3, 1, 4, 2)) {
            letPass(seconds = 0.3)
            shownPlaces.clear()
            player.seekTo(startOf(ayah) + 1200)
            await("ayah $ayah is shown") { now.ayah == ayah && shown.surahPositionMs == startOf(ayah) + 1200 }
            letPass(seconds = 0.3)

            assertEquals(setOf(startOf(ayah) + 1200), shownPlaces.toSet(), "Not the ayah's start first")
            assertFalse(now.isPlaying)
        }
        watch.cancel()
    }

    @Test
    fun moving_while_it_plays_goes_on_from_the_chosen_place() {
        play(ayah = 1)

        places.clear()
        player.seekTo(startOf(3) + 1000)
        await("it plays from the middle of ayah 3") { now.ayah == 3 && now.isPlaying && shown.itemPositionMs > 1100 }
        assertTrue(places.none { (of, ms) -> of == 3 && ms < 1000 }, "Not from the ayah's start: $places")

        await("ayah 4 follows") { now.ayah == 4 }
        assertEquals(0, heard()[0], "Most of ayah 1 was skipped")
    }

    @Test
    fun a_passage_stops_at_its_last_ayah() {
        player.playPassage(SURAH, fromAyah = 2, toAyah = 3, RecitationMode.ARABIC_ONLY)

        await("the passage is over") { state?.ended == true && !now.isPlaying }

        assertEquals(listOf(2, 3), states.map { it.ayah }.distinct())
        await("both ayahs are written") { heard() == listOf(0, 1, 1, 0) }
    }

    @Test
    fun a_passage_made_again_goes_on_where_it_was() {
        player.playPassage(SURAH, fromAyah = 2, toAyah = 3, RecitationMode.ARABIC_ONLY)
        await("its second ayah plays") { state?.ayah == 3 && now.isPlaying }

        states.clear()
        player.requeue(mode = null)
        await("the passage is over") { state?.ended == true }

        assertEquals(setOf(3), states.map { it.ayah }.toSet(), "It doesn't start over")
        assertTrue(now.isPassage)
    }

    @Test
    fun nothing_starts_after_a_stop_that_was_asked_for_before_it() {
        val ready = CompletableDeferred<Unit>()
        slow.ready = ready
        player.playPassage(SURAH, fromAyah = 1, toAyah = 2, RecitationMode.ARABIC_ONLY)
        letPass(seconds = 0.1)

        player.stop()
        ready.complete(Unit)
        letPass(seconds = 0.5)

        assertNull(state)
        assertTrue(states.isEmpty(), "Nothing was shown in between: $states")
    }

    @Test
    fun the_listeners_own_place_comes_back_after_a_passage_that_never_got_to_play() {
        settings.lastPosition.value = LastPosition(AyahRef(SURAH, 3), RecitationMode.ARABIC_ONLY)
        val ready = CompletableDeferred<Unit>()
        slow.ready = ready
        player.playPassage(SURAH, fromAyah = 1, toAyah = 2, RecitationMode.ARABIC_ONLY)
        letPass(seconds = 0.1)

        player.stop()
        player.restoreLast(playWhenReady = false)
        ready.complete(Unit)
        await("the own place is back") { state != null }
        letPass(seconds = 0.5)

        assertEquals(setOf(3), states.map { it.ayah }.toSet())
        assertTrue(states.none { it.isPlaying }, "It stays paused: $states")
    }

    @Test
    fun play_asked_for_while_the_own_place_is_still_being_restored_plays() {
        settings.lastPosition.value = LastPosition(AyahRef(SURAH, 3), RecitationMode.ARABIC_ONLY)
        val ready = CompletableDeferred<Unit>()
        slow.ready = ready
        player.restoreLast(playWhenReady = false)
        letPass(seconds = 0.1)

        player.restoreLast(playWhenReady = true)
        ready.complete(Unit)

        await("it plays from there") { state?.ayah == 3 && now.isPlaying }
    }

    @Test
    fun a_passage_is_held_from_when_it_is_asked_for_until_something_else_is() {
        val ready = CompletableDeferred<Unit>()
        slow.ready = ready
        player.playPassage(SURAH, fromAyah = 1, toAyah = 2, RecitationMode.ARABIC_ONLY)
        assertTrue(player.holdsPassage(SURAH, 1..2), "while it is prepared")
        ready.complete(Unit)
        await("it plays") { state?.isPlaying == true }
        assertTrue(player.holdsPassage(SURAH, 1..2), "while it plays")

        player.play(SURAH, fromAyah = 1, RecitationMode.ARABIC_ONLY)
        assertFalse(player.holdsPassage(SURAH, 1..2), "its surah, asked for by someone else")
    }

    @Test
    fun of_two_asked_for_the_later_one_plays_also_when_the_first_is_ready_last() {
        val first = CompletableDeferred<Unit>()
        slow.ready = first
        player.play(SURAH, fromAyah = 1, RecitationMode.ARABIC_ONLY)
        letPass(seconds = 0.1)

        slow.ready = CompletableDeferred(Unit)
        play(ayah = 3)
        states.clear()
        first.complete(Unit)
        letPass(seconds = 0.5)

        assertTrue(states.none { it.ayah < 3 }, "The first one never comes: $states")
        assertTrue(now.ayah >= 3)
    }

    @Test
    fun a_repeated_ayah_plays_as_often_as_asked_without_a_blink() {
        player.repeatAyah(SURAH, ayah = 2, RecitationMode.ARABIC_ONLY, times = 3)
        await("the first round is over") { heard()[1] == 1 }
        places.clear()
        await("the second round runs") { ranIn(ayah = 2) }

        await("the repeat is over") { state?.repeat == RepeatSetting.Off && !now.isPlaying }
        await("the third round is written") { heard()[1] == 3 }

        val whilePlaying = states.dropWhile { !it.isPlaying }.dropLastWhile { !it.isPlaying }
        assertTrue(whilePlaying.all { it.isPlaying }, "It never looks paused between two rounds")
    }

    @Test
    fun an_ended_surah_plays_its_last_ayah_again() {
        play(ayah = 4)
        await("the surah is over") { now.ended && !now.isPlaying }

        // The last place of the first round may still be on its way.
        letPass(seconds = 0.3)
        places.clear()
        player.togglePlayPause()
        await("it is heard again") { heard()[3] == 2 }

        assertTrue(places.first().second < START_MS, "From its start, not ${places.first()}")
        assertTrue(ranIn(ayah = 4), "The position ran: $places")
    }

    @Test
    fun a_whole_surah_counts_every_ayah_and_its_time() {
        play(ayah = 1)

        await("the surah is over") { now.ended }
        await("its time is written") { listenedMs() >= AYAHS * AYAH_MS - SLACK_MS }

        assertEquals(listOf(1, 1, 1, 1), heard())
    }

    @Test
    fun the_sleep_timer_stops_at_the_surahs_end_though_another_would_follow() {
        settings.playOn.value = true
        play(ayah = 4)

        player.setSleepTimer(SleepOption.EndOfSurah)
        await("the timer is over") { !now.isPlaying && player.sleepTimer.value == SleepTimerStatus.Off }
        letPass(seconds = 0.5)

        assertEquals(SURAH, now.surah)
        assertFalse(now.isPlaying)
    }

    @Test
    fun a_file_that_cant_be_played_is_reported_and_tried_again() {
        val file = fileOf(ayah = 2)
        FileSystem.SYSTEM.write(file) { writeUtf8("no audio") }
        player.play(SURAH, fromAyah = 2, RecitationMode.ARABIC_ONLY)
        await("the failure is told") { player.error.value != null }
        assertFalse(now.isPlaying)

        writeSilence(ayah = 2)
        player.retry()
        await("it plays") { now.isPlaying && shown.itemPositionMs > 200 }

        assertEquals(2, now.ayah)
        assertEquals(null, player.error.value)
    }

    // -- Helpers --

    private val state: NowPlaying? get() = player.nowPlaying.value
    private val now: NowPlaying get() = assertNotNull(state)

    private fun play(ayah: Int) {
        player.play(SURAH, ayah, RecitationMode.ARABIC_ONLY)
        await("ayah $ayah plays") { state?.ayah == ayah && now.isPlaying && !now.isBuffering }
    }

    /** Runs the main queue, where the player lives, until [happened]. */
    private fun await(what: String, happened: () -> Boolean) {
        val deadline = NSDate.dateWithTimeIntervalSinceNow(TIMEOUT_S)
        while (!happened()) {
            if (deadline.timeIntervalSinceNow < 0) {
                fail("Not in $TIMEOUT_S s: $what. Now: $state at $shown, error ${player.error.value}, heard ${heard()}")
            }
            letPass(seconds = 0.005)
        }
    }

    private fun letPass(seconds: Double) =
        NSRunLoop.mainRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(seconds))

    /** Whether the position was seen inside [ayah], off its start and short of its end. */
    private fun ranIn(ayah: Int): Boolean = places.any { (of, ms) -> of == ayah && ms in START_MS..<AYAH_MS }

    /** How often each ayah was heard. */
    private fun heard(): List<Int> = (1..AYAHS).map { history.counts.value.count(QuranMeta.globalAyah(SURAH, it)) }

    private fun listenedMs(): Long = history.counts.value.listenedMs[SURAH] ?: 0

    /** Where [ayah] begins in the surah; the basmala comes first and is as long. */
    private fun startOf(ayah: Int): Long = ayah * AYAH_MS

    private fun fileOf(ayah: Int): Path =
        files / "${QuranAudioUrls.verse(Track.ARABIC, QuranMeta.globalAyah(SURAH, ayah)).id.replace('/', '_')}.mp3"

    /** Silent MP3 frames (128 kbit/s, 44.1 kHz): a header, then zeros. */
    private fun writeSilence(ayah: Int) {
        val frame = ByteArray(FRAME_BYTES)
        FRAME_HEADER.copyInto(frame)
        FileSystem.SYSTEM.write(fileOf(ayah)) { repeat(FRAMES) { write(frame) } }
    }

    private companion object {
        const val SURAH = 112
        const val AYAHS = 4
        const val FRAMES = 77
        const val FRAME_BYTES = 417

        /** 77 frames of 1,152 samples each. */
        const val AYAH_MS = 2011L
        const val SLACK_MS = 400L
        const val START_MS = 100L
        const val TIMEOUT_S = 40.0
        val FRAME_HEADER = byteArrayOf(-1, -5, -112, 100)
    }
}

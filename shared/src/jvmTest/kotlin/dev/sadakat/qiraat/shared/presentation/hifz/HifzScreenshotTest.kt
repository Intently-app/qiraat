package dev.sadakat.qiraat.shared.presentation.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.sadakat.qiraat.core.domain.hifz.HifzDay
import dev.sadakat.qiraat.core.domain.hifz.HifzPlan
import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.phoneSnapshot
import org.junit.Test

/** Memorising: Home's card, the plan's sheet, and each step of a session. */
class HifzScreenshotTest {

    private val plan = HifzPlan(KhatmGoal.JuzRange(30, 30), newPerDay = 3, repeats = 5, lastSurahFirst = true)
    private val day =
        HifzDay(List(5) { it + 1 }, new = listOf(7, 8), reviewed = 2, learned = 1, begun = 24, solid = 9, goal = 564)
    private val done = day.copy(review = emptyList(), new = emptyList(), reviewed = 7, learned = 3)

    private fun state(day: HifzDay?) =
        HifzUiState(isLoading = false, plan = plan.takeIf { day != null }, day = day, tomorrow = this.day)

    /** Al-Mulk 67:2 after 67:1, as bundled (Uthmani, Saheeh International). */
    private val ayah = HifzAyahUi(
        ref = AyahRef(67, 2),
        surahName = "Al-Mulk",
        kind = HifzKind.NEW,
        arabic = "ٱلَّذِى خَلَقَ ٱلْمَوْتَ وَٱلْحَيَوٰةَ لِيَبْلُوَكُمْ أَيُّكُمْ أَحْسَنُ " +
            "عَمَلًۭا ۚ وَهُوَ ٱلْعَزِيزُ ٱلْغَفُورُ",
        translation = "[He] who created death and life to test you [as to] which of you is best in deed - " +
            "and He is the Exalted in Might, the Forgiving -",
        before = "تَبَـٰرَكَ ٱلَّذِى بِيَدِهِ ٱلْمُلْكُ وَهُوَ عَلَىٰ كُلِّ شَىْءٍۢ قَدِيرٌ",
    )

    private fun session(phase: HifzPhase) =
        HifzSessionUiState(isLoading = false, ayah = ayah, phase = phase, number = 4, count = 8, repeats = 5)

    @Composable
    private fun Cards() = Box(Modifier.fillMaxSize()) {
        CelestialSky(Modifier.fillMaxSize())
        Column(
            Modifier.padding(Celestial.spacing.gutter),
            verticalArrangement = Arrangement.spacedBy(Celestial.spacing.md),
        ) {
            HifzCard(state(null), HifzActions())
            HifzCard(state(day), HifzActions())
            HifzCard(state(done), HifzActions())
            HifzCard(state(done.copy(begun = 564)), HifzActions())
        }
    }

    @Test
    fun cards() = phoneSnapshot("hifz_cards_night", night = true) { Cards() }

    @Test
    fun cardsDawn() = phoneSnapshot("hifz_cards_dawn", night = false) { Cards() }

    @Test
    fun sheet() = phoneSnapshot("hifz_sheet_night", night = true) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            CelestialSky(Modifier.fillMaxSize())
            GlassSurface(Modifier.padding(Celestial.spacing.sm), strong = true) {
                Column(Modifier.padding(Celestial.spacing.gutter)) {
                    HifzPlanSheetContent(state(null), {}, onEnd = {}, onDone = {})
                }
            }
        }
    }

    private fun screen(
        name: String,
        state: HifzSessionUiState,
        night: Boolean = true,
        pointer: WordPointer = WordPointer.Off,
    ) = phoneSnapshot("hifz_session_$name", night) { HifzSessionScreen(state, pointer, HifzSessionActions()) }

    @Test
    fun listen() =
        screen("listen_night", session(HifzPhase.LISTEN).copy(isPlaying = true), pointer = WordPointer.Reciting(2))

    @Test
    fun recite() = screen("recite_night", session(HifzPhase.RECITE).copy(hinted = true))

    @Test
    fun check() = screen("check_dawn", session(HifzPhase.CHECK), night = false)

    @Test
    fun done() =
        screen("done_night", HifzSessionUiState(isLoading = false, count = 8, number = 9, learned = 3, reviewed = 5))
}

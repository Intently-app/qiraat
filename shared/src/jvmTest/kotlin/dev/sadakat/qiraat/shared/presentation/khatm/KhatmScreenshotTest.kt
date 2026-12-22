package dev.sadakat.qiraat.shared.presentation.khatm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.domain.khatm.KhatmPiece
import dev.sadakat.qiraat.core.domain.khatm.KhatmStatus
import dev.sadakat.qiraat.core.domain.model.Revelation
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.phoneSnapshot
import org.junit.Test

/** The Khatm card in each of its states (Home itself is in MainTabsScreenshotTest), and the plan's sheet. */
class KhatmScreenshotTest {

    private val surahs = listOf(
        Surah(1, "سُورَةُ ٱلْفَاتِحَةِ", "Al-Faatiha", "The Opening", 7, Revelation.MECCAN),
        Surah(2, "سُورَةُ ٱلْبَقَرَةِ", "Al-Baqara", "The Cow", 286, Revelation.MEDINAN),
        Surah(3, "سُورَةُ آلِ عِمۡرَانَ", "Aal-i-Imraan", "The Family of Imraan", 200, Revelation.MEDINAN),
        Surah(4, "سُورَةُ النِّسَاءِ", "An-Nisaa", "The Women", 176, Revelation.MEDINAN),
        Surah(5, "سُورَةُ المَائـِدَةِ", "Al-Maaida", "The Table", 120, Revelation.MEDINAN),
        Surah(6, "سُورَةُ الأَنۡعَامِ", "Al-An'aam", "The Cattle", 165, Revelation.MECCAN),
    )

    private val today = KhatmStatus(
        day = 3,
        days = 30,
        portion = listOf(KhatmPiece(2, 253, 286), KhatmPiece(3, 0, 92)),
        portionHeard = 0.4f,
        portionLeftMs = 74 * 60_000,
        goalHeard = 0.08f,
        left = listOf(KhatmPiece(3, 0, 92)),
    )

    private fun state(status: KhatmStatus?, goal: KhatmGoal = KhatmGoal.WholeQuran, playing: Boolean = false) =
        KhatmUiState(
            isLoading = false,
            goal = goal.takeIf { status != null },
            days = 30,
            status = status,
            isPlaying = playing,
            surahs = surahs,
        )

    private val heard = today.copy(portionHeard = 1f, portionLeftMs = 0, left = emptyList())

    @Composable
    private fun Cards() {
        Box(Modifier.fillMaxSize()) {
            CelestialSky(Modifier.fillMaxSize())
            Column(
                Modifier.padding(Celestial.spacing.gutter),
                verticalArrangement = Arrangement.spacedBy(Celestial.spacing.md),
            ) {
                KhatmCard(state(null), KhatmActions())
                KhatmCard(state(today, playing = true), KhatmActions())
                KhatmCard(state(heard), KhatmActions())
                KhatmCard(
                    state(today.copy(day = 32, goalHeard = 0.97f, portion = listOf(KhatmPiece(2, 253, 286)))),
                    KhatmActions(),
                )
                KhatmCard(
                    state(today.copy(portion = listOf(KhatmPiece(1, 1, 7), KhatmPiece(5, 0, 120)))),
                    KhatmActions(),
                )
                KhatmCard(state(heard.copy(portion = emptyList(), goalHeard = 1f)), KhatmActions())
            }
        }
    }

    @Test
    fun cards() = phoneSnapshot("khatm_cards_night", night = true) { Cards() }

    @Test
    fun cardsDawn() = phoneSnapshot("khatm_cards_dawn", night = false) { Cards() }

    private fun sheet(name: String, night: Boolean, state: KhatmUiState) = phoneSnapshot(name, night) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            CelestialSky(Modifier.fillMaxSize())
            GlassSurface(Modifier.padding(Celestial.spacing.sm), strong = true) {
                Column(Modifier.padding(Celestial.spacing.gutter)) {
                    KhatmPlanSheetContent(state, { _, _ -> 118L * 60_000 }, { _, _ -> }, onEnd = {}, onDone = {})
                }
            }
        }
    }

    @Test
    fun newPlan() = sheet("khatm_sheet_new_night", night = true, state(null))

    @Test
    fun juzPlan() = sheet("khatm_sheet_juz_dawn", night = false, state(today, KhatmGoal.JuzRange(28, 30)))

    @Test
    fun surahPlan() = sheet("khatm_sheet_surahs_night", night = true, state(today, KhatmGoal.Surahs(setOf(2, 3))))
}

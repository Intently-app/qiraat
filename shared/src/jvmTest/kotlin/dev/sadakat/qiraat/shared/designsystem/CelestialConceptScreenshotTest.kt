package dev.sadakat.qiraat.shared.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.neural.NeuralBrain
import dev.sadakat.qiraat.shared.designsystem.neural.NeuralMotion
import org.junit.Test

/** The look as a whole, for review: Home at night and at dawn, the Quran tab, and the neural brain concept. */
class CelestialConceptScreenshotTest {

    @Test
    fun homeNight() = phoneSnapshot("concept_home_night", night = true) { HomeConcept() }

    @Test
    fun homeDawn() = phoneSnapshot("concept_home_dawn", night = false) { HomeConcept() }

    @Test
    fun quranNight() = phoneSnapshot("concept_quran_night", night = true) { QuranConcept() }

    @Test
    fun neuralBrain() = phoneSnapshot("concept_neural_brain", night = true) {
        Box(Modifier.fillMaxSize()) {
            CelestialSky(Modifier.fillMaxSize(), glowCenter = Offset(0.5f, 0.45f))
            NeuralBrain(Modifier.fillMaxSize(), motion = { NeuralMotion(time = GOLDEN_SECONDS) })
        }
    }
}

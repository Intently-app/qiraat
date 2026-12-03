package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.shared.designsystem.Celestial

/**
 * The voice's energy, for the arches: a swell on each newly recited word that eases back down, so the light
 * breathes with the recitation. Idle when nothing is being recited, and with Reduce motion.
 */
@Composable
internal fun rememberWordPulse(pointer: WordPointer): Animatable<Float, *> {
    val pulse = remember { Animatable(PULSE_REST) }
    val word = (pointer as? WordPointer.Reciting)?.word
    val breathe = !Celestial.reduceMotion
    LaunchedEffect(word, breathe) {
        if (word != null && breathe) {
            pulse.snapTo(1f)
            pulse.animateTo(PULSE_REST, tween(PULSE_MS))
        }
    }
    return pulse
}

private const val PULSE_REST = 0.3f
private const val PULSE_MS = 700

package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.arches.ArchesMotion
import dev.sadakat.qiraat.shared.designsystem.arches.VoiceArches

/** The [VoiceArches] with text running across them, dimmed to [strength]. */
@Composable
internal fun ArchesBehindText(motion: () -> ArchesMotion, strength: ArchesStrength, modifier: Modifier = Modifier) {
    VoiceArches(motion, Celestial.colors.arches, modifier.graphicsLayer { alpha = strength.alpha })
}

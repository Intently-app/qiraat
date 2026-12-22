package dev.sadakat.qiraat.shared.designsystem.kit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.stepper_less
import dev.sadakat.qiraat.shared.resources.stepper_more
import org.jetbrains.compose.resources.stringResource

/** A whole number in [range], one less or one more at a tap. */
@Composable
fun Stepper(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = Celestial.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BasicText(label, Modifier.weight(1f), style = Celestial.type.title.copy(color = colors.ink))
        Step("−", stringResource(Res.string.stepper_less, label), enabled = value > range.first) { onChange(value - 1) }
        BasicText(
            value.toString(),
            Modifier.widthIn(min = 44.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = Celestial.type.title.copy(color = colors.accent, textAlign = TextAlign.Center),
        )
        Step("+", stringResource(Res.string.stepper_more, label), enabled = value < range.last) { onChange(value + 1) }
    }
}

@Composable
private fun Step(sign: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = Celestial.colors
    Box(
        Modifier
            .size(Celestial.shapes.touchTarget)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            sign,
            style = Celestial.type.headline.copy(color = if (enabled) colors.ink else colors.inkMuted),
        )
    }
}

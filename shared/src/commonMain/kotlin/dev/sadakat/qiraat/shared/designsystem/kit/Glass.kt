package dev.sadakat.qiraat.shared.designsystem.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.shared.designsystem.Celestial

/**
 * A pane of glass over the sky: a translucent fill, lit along its top edge and fading to a faint
 * rim below, the way light catches glass held under a lamp. [strong] is for what floats above
 * content (the player, the tab bar, dialogs): dense enough to read over what scrolls beneath.
 *
 * On a pale sky glass alone barely separates from it, so the pane also casts the theme's
 * [cardShadow][dev.sadakat.qiraat.shared.designsystem.CelestialColors.cardShadow] (none at night).
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    radius: Dp = Celestial.shapes.card,
    strong: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = Celestial.colors
    val shape = RoundedCornerShape(radius)
    val shadow = colors.cardShadow
    Box(
        modifier
            .then(
                if (shadow == Color.Transparent) {
                    Modifier
                } else {
                    Modifier.shadow(
                        elevation = if (strong) STRONG_ELEVATION else CARD_ELEVATION,
                        shape = shape,
                        clip = false,
                        ambientColor = shadow,
                        spotColor = shadow,
                    )
                },
            )
            .clip(shape)
            .background(if (strong) colors.chrome else colors.glass)
            .border(
                width = Celestial.shapes.hairline,
                brush = Brush.verticalGradient(listOf(colors.glassHighlight, colors.glassEdge)),
                shape = shape,
            ),
        content = content,
    )
}

private val CARD_ELEVATION = 6.dp
private val STRONG_ELEVATION = 3.dp

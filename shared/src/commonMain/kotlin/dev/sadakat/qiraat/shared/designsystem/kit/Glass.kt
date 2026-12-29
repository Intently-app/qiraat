// Whether a pane lies on another one is known only to the kit's own glass, wherever screens nest it.
@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package dev.sadakat.qiraat.shared.designsystem.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.shared.designsystem.Celestial

/**
 * A pane of glass over the sky: a translucent fill, lit along its top edge and fading to a faint
 * rim below, the way light catches glass held under a lamp. [strong] is for what floats above
 * content (the player, the tab bar, dialogs): dense enough to read over what scrolls beneath.
 *
 * At night a pane inside another one is only its rim. A second fill over the first would be too light, under
 * the sky's glow, to read muted text on.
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
    val fill = when {
        strong -> colors.chrome
        LocalOnGlass.current && colors.isNight -> Color.Transparent
        else -> colors.glass
    }
    Box(
        modifier
            .then(
                if (shadow == Color.Transparent) {
                    Modifier
                } else {
                    Modifier.dropShadow(
                        shape,
                        if (strong) paneShadow(shadow, STRONG_LIFT) else paneShadow(shadow, CARD_LIFT),
                    )
                },
            )
            .clip(shape)
            .background(fill)
            .border(
                width = Celestial.shapes.hairline,
                brush = Brush.verticalGradient(listOf(colors.glassHighlight, colors.glassEdge)),
                shape = shape,
            ),
    ) {
        CompositionLocalProvider(LocalOnGlass provides !strong) { content() }
    }
}

private val LocalOnGlass = staticCompositionLocalOf { false }

/**
 * The shadow of a pane held [lift] over the sky. Drawn by the kit, not by the platform's elevation: that one changes
 * with the pane's place on the screen, and from one platform and one Compose to the next.
 */
private fun paneShadow(color: Color, lift: Dp) = Shadow(
    radius = lift * 2,
    color = color,
    offset = DpOffset(
        0.dp,
        lift / 2,
    ),
)

private val CARD_LIFT = 6.dp
private val STRONG_LIFT = 3.dp

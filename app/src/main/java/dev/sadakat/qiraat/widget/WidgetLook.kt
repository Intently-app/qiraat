package dev.sadakat.qiraat.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.sadakat.qiraat.R
import dev.sadakat.qiraat.core.domain.model.ThemeMode
import dev.sadakat.qiraat.shared.designsystem.CelestialColors
import dev.sadakat.qiraat.shared.designsystem.CelestialPalette
import dev.sadakat.qiraat.shared.designsystem.CelestialShapes
import dev.sadakat.qiraat.shared.designsystem.CelestialSpacing
import dev.sadakat.qiraat.shared.designsystem.CelestialTextSizes

/** The Celestial colours for a widget: the theme the app is set to, or the phone's own as it changes. */
class WidgetLook(private val theme: ThemeMode) {

    val panel = color { it.sky.top }
    val ink = color { it.ink }
    val inkMuted = color { it.inkMuted }
    val arabic = color { it.arabic }
    val accent = color { it.accent }
    val onAccent = color { it.onAccent }

    val track = color { it.track }

    val eyebrow = TextStyle(accent, CelestialTextSizes.label, FontWeight.Medium)
    val title = TextStyle(ink, CelestialTextSizes.title, FontWeight.Medium)
    val body = TextStyle(inkMuted, CelestialTextSizes.body)
    val caption = TextStyle(inkMuted, CelestialTextSizes.caption)
    val figure = TextStyle(ink, CelestialTextSizes.display, FontWeight.Medium)

    private fun color(pick: (CelestialColors) -> Color): ColorProvider {
        val night = pick(CelestialPalette.night)
        val dawn = pick(CelestialPalette.dawn)
        return when (theme) {
            ThemeMode.SYSTEM -> ColorProvider(day = dawn, night = night)
            ThemeMode.DARK -> ColorProvider(day = night, night = night)
            ThemeMode.LIGHT, ThemeMode.SEPIA -> ColorProvider(day = dawn, night = dawn)
        }
    }
}

internal val Space = CelestialSpacing()

/** The space between a widget's edge and what it shows. */
internal val PanelPadding: Dp = Space.lg

/** A widget one row high keeps its room for what it shows. */
internal val Low: Dp = CelestialShapes().touchTarget * 2
private val LowPadding: Dp = Space.sm

/** A widget's panel, the colour of the sky's top; a tap anywhere on it does [onClick]. */
@Composable
internal fun WidgetPanel(look: WidgetLook, onClick: Action, content: @Composable () -> Unit) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_panel), colorFilter = ColorFilter.tint(look.panel))
            .clickable(onClick)
            .padding(
                horizontal = PanelPadding,
                vertical = if (LocalSize.current.height <
                    Low
                ) {
                    LowPadding
                } else {
                    PanelPadding
                },
            ),
        contentAlignment = Alignment.CenterStart,
        content = content,
    )
}

package dev.sadakat.qiraat.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import dev.sadakat.qiraat.core.designsystem.color.QiraatColors
import dev.sadakat.qiraat.core.designsystem.color.watchQiraatColors
import dev.sadakat.qiraat.core.designsystem.scale.QiraatRadius
import dev.sadakat.qiraat.core.designsystem.shape.shape
import dev.sadakat.qiraat.core.designsystem.skin.QiraatSkin
import dev.sadakat.qiraat.core.designsystem.skin.QiraatSkins
import dev.sadakat.qiraat.core.designsystem.skin.QiraatStyle
import dev.sadakat.qiraat.core.designsystem.skin.QiraatTone
import dev.sadakat.qiraat.core.designsystem.type.QiraatUiType
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A visual specimen of every skin: the roles of its scheme, its badge, type and radius, and the
 * page's Arabic. The lead reviews the images; ContrastTest holds the numbers.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h900dp-xhdpi")
class DesignSystemSpecimenTest {

    @Test
    fun skins() {
        QiraatStyle.entries.forEach { style ->
            QiraatTone.entries.forEach { tone ->
                val skin = QiraatSkins.of(style, tone)
                // The mushaf light and dark specimens keep their original file names.
                val name = if (style == QiraatStyle.MUSHAF && tone != QiraatTone.SEPIA) {
                    tone.name.lowercase()
                } else {
                    "${style.name.lowercase()}_${tone.name.lowercase()}"
                }
                capture(name, skin)
            }
        }
    }

    @Test
    fun watch() = captureColors("watch", watchQiraatColors())

    private fun capture(name: String, skin: QiraatSkin) {
        captureRoboImage("src/test/screenshots/designsystem_specimen_$name.png") {
            ProvideQiraatTokens(skin) { Specimen() }
        }
    }

    private fun captureColors(name: String, colors: QiraatColors) {
        captureRoboImage("src/test/screenshots/designsystem_specimen_$name.png") {
            ProvideQiraatTokens(colors) { Specimen() }
        }
    }
}

@Composable
private fun Specimen() {
    val colors = QiraatTheme.colors
    val surfaces = QiraatTheme.surfaces
    val spacing = QiraatTheme.spacing
    val radius = QiraatTheme.radius
    val ui = QiraatTheme.type
    Column(
        modifier = Modifier
            .background(colors.background)
            .padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        ChromeBar(ui, radius)
        BasicText("Al-Baqarah", style = ui.headlineMedium.copy(color = colors.onSurface))
        BasicText("The Cow · 286 ayahs · Medinan", style = ui.bodyMedium.copy(color = colors.onSurfaceVariant))
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            NumberBadge(ui)
            Swatch("primary", colors.primary, colors.onPrimary, ui.labelMedium, radius)
            Swatch("tertiary", colors.tertiary, colors.onTertiary, ui.labelMedium, radius)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Swatch("container", colors.primaryContainer, colors.onPrimaryContainer, ui.labelMedium, radius)
            Swatch("secondary", colors.secondaryContainer, colors.onSecondaryContainer, ui.labelMedium, radius)
            Swatch("gold", colors.tertiaryContainer, colors.onTertiaryContainer, ui.labelMedium, radius)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Swatch("low", colors.surfaceContainerLow, colors.onSurface, ui.labelMedium, radius)
            Swatch("mid", colors.surfaceContainer, colors.onSurface, ui.labelMedium, radius)
            Swatch("high", colors.surfaceContainerHigh, colors.onSurface, ui.labelMedium, radius)
        }
        Column(
            modifier = Modifier
                .background(colors.playingAyahHighlight, RoundedCornerShape(radius.lg))
                .padding(spacing.md),
        ) {
            BasicText(
                "ٱللَّهُ لَآ إِلَـٰهَ إِلَّا هُوَ ٱلْحَىُّ ٱلْقَيُّومُ",
                style = QiraatTheme.arabic.body.copy(color = colors.onPlayingAyahHighlight),
            )
            BasicText(
                "Allah — there is no deity except Him, the Ever-Living, the Sustainer of existence.",
                style = ui.bodyMedium.copy(color = colors.onPlayingAyahHighlight),
            )
        }
        BasicText(
            "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ",
            style = QiraatTheme.arabic.title.copy(color = colors.arabicText),
        )
        BasicText("مَـٰلِكِ يَوْمِ ٱلدِّينِ", style = QiraatTheme.arabic.label.copy(color = colors.arabicText))
    }
}

/** A bar of chrome as the look makes it: frosted over the page when the look is glass. */
@Composable
private fun ChromeBar(ui: QiraatUiType, radius: QiraatRadius) {
    val colors = QiraatTheme.colors
    val surfaces = QiraatTheme.surfaces
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                colors.surfaceContainer.compositeOver(colors.background, surfaces.chromeAlpha),
                RoundedCornerShape(radius.xl),
            )
            .border(
                surfaces.hairline,
                colors.outline.copy(alpha = surfaces.hairlineAlpha),
                RoundedCornerShape(radius.xl),
            )
            .padding(QiraatTheme.spacing.sm),
    ) {
        BasicText("Qira'at · Al-Baqarah", style = ui.titleMedium.copy(color = colors.onSurface))
    }
}

/** The look's number badge: an ornament outline, or a filled tonal container. */
@Composable
private fun NumberBadge(ui: QiraatUiType) {
    val colors = QiraatTheme.colors
    val badge = QiraatTheme.badge
    Box(
        modifier = Modifier
            .size(QiraatTheme.sizes.numberBadge)
            .then(
                if (badge.filled) {
                    Modifier.background(colors.primaryContainer, badge.shape.shape)
                } else {
                    Modifier.border(QiraatTheme.sizes.ornamentStroke, colors.ornament, badge.shape.shape)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            "255",
            style = ui.labelMedium.copy(color = if (badge.filled) colors.onPrimaryContainer else colors.onSurface),
        )
    }
}

@Composable
private fun Swatch(label: String, container: Color, content: Color, style: TextStyle, radius: QiraatRadius) {
    Box(
        modifier = Modifier
            .width(96.dp)
            .background(container, RoundedCornerShape(radius.md))
            .padding(QiraatTheme.spacing.sm),
    ) {
        BasicText(label, style = style.copy(color = content))
    }
}

/** [surface] as a translucent layer at [alpha] over [backdrop], blended per sRGB channel. */
private fun Color.compositeOver(backdrop: Color, alpha: Float): Color = Color(
    red = red * alpha + backdrop.red * (1 - alpha),
    green = green * alpha + backdrop.green * (1 - alpha),
    blue = blue * alpha + backdrop.blue * (1 - alpha),
)

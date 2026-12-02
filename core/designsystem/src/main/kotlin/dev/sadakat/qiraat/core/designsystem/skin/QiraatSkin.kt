package dev.sadakat.qiraat.core.designsystem.skin

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.designsystem.color.QiraatColors
import dev.sadakat.qiraat.core.designsystem.color.darkQiraatColors
import dev.sadakat.qiraat.core.designsystem.color.lightQiraatColors
import dev.sadakat.qiraat.core.designsystem.color.withExpressiveContainers
import dev.sadakat.qiraat.core.designsystem.color.withSepiaPage
import dev.sadakat.qiraat.core.designsystem.ref.QiraatPaletteSet
import dev.sadakat.qiraat.core.designsystem.scale.QiraatMotion
import dev.sadakat.qiraat.core.designsystem.scale.QiraatRadius
import dev.sadakat.qiraat.core.designsystem.scale.QiraatSprings
import dev.sadakat.qiraat.core.designsystem.scale.QiraatSurfaces
import dev.sadakat.qiraat.core.designsystem.shape.QiraatBadge
import dev.sadakat.qiraat.core.designsystem.shape.QiraatBadgeShape
import dev.sadakat.qiraat.core.designsystem.type.QiraatUiType

/**
 * Everything that makes a look: one [QiraatStyle] on one [QiraatTone]. Components read these tokens and
 * never ask which style is on, so a new look is a new value here, with no component code.
 *
 * Spacing, sizes, elevation and the Arabic styles are the same in every look: the page's rhythm and
 * the Quran's text don't change with the chrome.
 */
@Immutable
data class QiraatSkin(
    val style: QiraatStyle,
    val tone: QiraatTone,
    val colors: QiraatColors,
    val type: QiraatUiType = QiraatUiType(),
    val radius: QiraatRadius = QiraatRadius(),
    val surfaces: QiraatSurfaces = QiraatSurfaces(),
    val motion: QiraatMotion = QiraatMotion(),
    val badge: QiraatBadge = QiraatBadge(),
)

/** The skins the apps can show. */
object QiraatSkins {

    /** The skin of [style] on [tone]. */
    fun of(style: QiraatStyle, tone: QiraatTone): QiraatSkin = when (style) {
        QiraatStyle.MUSHAF -> mushaf(tone)
        QiraatStyle.MATERIAL -> material(tone)
        QiraatStyle.EXPRESSIVE -> expressive(tone)
        QiraatStyle.GLASS -> glass(tone)
    }

    /** Every style on every tone, for tests that must hold for all of them. */
    val all: List<QiraatSkin>
        get() = QiraatStyle.entries.flatMap { style -> QiraatTone.entries.map { tone -> of(style, tone) } }

    /** The brand: serif headings, the rub el hizb, opaque paper. */
    private fun mushaf(tone: QiraatTone) = QiraatSkin(
        style = QiraatStyle.MUSHAF,
        tone = tone,
        colors = colors(QiraatStyle.MUSHAF, tone),
    )

    /** Stock Material 3: the baseline palette, the platform sans, round filled badges. */
    private fun material(tone: QiraatTone) = QiraatSkin(
        style = QiraatStyle.MATERIAL,
        tone = tone,
        colors = colors(QiraatStyle.MATERIAL, tone),
        type = QiraatUiType.sans(),
        badge = QiraatBadge(QiraatBadgeShape.CIRCLE, filled = true),
    )

    /** Material 3 Expressive: bolder shapes, springy motion, emphasized type, cookie badges. */
    private fun expressive(tone: QiraatTone) = QiraatSkin(
        style = QiraatStyle.EXPRESSIVE,
        tone = tone,
        colors = colors(QiraatStyle.EXPRESSIVE, tone),
        type = QiraatUiType.emphasized(),
        radius = QiraatRadius(xs = 8.dp, sm = 12.dp, md = 16.dp, lg = 20.dp, xl = 32.dp),
        surfaces = QiraatSurfaces(floatingInset = 12.dp, shadow = 6.dp),
        motion = QiraatMotion(springs = QiraatSprings.Expressive),
        badge = QiraatBadge(QiraatBadgeShape.COOKIE, filled = true),
    )

    /** Frosted glass: translucent blurred chrome, sans headings at medium weight. */
    private fun glass(tone: QiraatTone) = QiraatSkin(
        style = QiraatStyle.GLASS,
        tone = tone,
        colors = colors(QiraatStyle.GLASS, tone),
        type = QiraatUiType.sans(headingWeight = FontWeight.Medium),
        radius = QiraatRadius(xs = 8.dp, sm = 12.dp, md = 16.dp, lg = 24.dp, xl = 32.dp),
        surfaces = glassSurfaces(tone),
    )

    /** One skin's colors: its palette set's scheme on the page tone, Expressive's ink on top. */
    private fun colors(style: QiraatStyle, tone: QiraatTone): QiraatColors {
        val palettes = when (style) {
            QiraatStyle.MUSHAF, QiraatStyle.GLASS -> QiraatPaletteSet.Mushaf
            QiraatStyle.MATERIAL, QiraatStyle.EXPRESSIVE -> QiraatPaletteSet.Baseline
        }
        val scheme = when (tone) {
            QiraatTone.LIGHT, QiraatTone.SEPIA -> lightQiraatColors(palettes)
            QiraatTone.DARK -> darkQiraatColors(palettes)
        }
        val page = if (tone == QiraatTone.SEPIA) scheme.withSepiaPage() else scheme
        return if (style == QiraatStyle.EXPRESSIVE) page.withExpressiveContainers(palettes) else page
    }

    /**
     * Frosted glass: translucent, blurred chrome with a hairline edge instead of a shadow. The
     * alphas keep `onSurface` and `onSurfaceVariant` readable over every backdrop the page can
     * show under the chrome (GlassContrastTest holds them to 4.5:1).
     */
    private fun glassSurfaces(tone: QiraatTone) = QiraatSurfaces(
        chromeAlpha = if (tone == QiraatTone.DARK) 0.8f else 0.82f,
        chromeFallbackAlpha = 0.9f,
        sheetAlpha = 0.9f,
        cardAlpha = 0.85f,
        blurRadius = 24.dp,
        noise = 0.05f,
        hairline = 1.dp,
        hairlineAlpha = if (tone == QiraatTone.DARK) 0.18f else 0.35f,
        floatingInset = 12.dp,
        shadow = 0.dp,
        backdropWash = 0.35f,
    )
}

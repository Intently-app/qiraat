// The token locals below are the design system itself, the one place CompositionLocals belong.
// (An editorconfig allowlist can't name them: ktlint lower-cases that property's value.)
@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package dev.sadakat.qiraat.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import dev.sadakat.qiraat.core.designsystem.color.QiraatColors
import dev.sadakat.qiraat.core.designsystem.color.lightQiraatColors
import dev.sadakat.qiraat.core.designsystem.scale.QiraatElevation
import dev.sadakat.qiraat.core.designsystem.scale.QiraatMotion
import dev.sadakat.qiraat.core.designsystem.scale.QiraatRadius
import dev.sadakat.qiraat.core.designsystem.scale.QiraatSizes
import dev.sadakat.qiraat.core.designsystem.scale.QiraatSpacing
import dev.sadakat.qiraat.core.designsystem.scale.QiraatSurfaces
import dev.sadakat.qiraat.core.designsystem.shape.QiraatBadge
import dev.sadakat.qiraat.core.designsystem.skin.QiraatSkin
import dev.sadakat.qiraat.core.designsystem.type.QiraatArabicType
import dev.sadakat.qiraat.core.designsystem.type.QiraatUiType

// Static locals: the values change only when the theme or the text size setting changes, and then
// everything below should recompose anyway.
private val LocalQiraatColors = staticCompositionLocalOf { lightQiraatColors() }
private val LocalQiraatSpacing = staticCompositionLocalOf { QiraatSpacing() }
private val LocalQiraatRadius = staticCompositionLocalOf { QiraatRadius() }
private val LocalQiraatElevation = staticCompositionLocalOf { QiraatElevation() }
private val LocalQiraatSizes = staticCompositionLocalOf { QiraatSizes() }
private val LocalQiraatMotion = staticCompositionLocalOf { QiraatMotion() }
private val LocalQiraatArabicType = staticCompositionLocalOf { QiraatArabicType() }
private val LocalQiraatUiType = staticCompositionLocalOf { QiraatUiType() }
private val LocalQiraatSurfaces = staticCompositionLocalOf { QiraatSurfaces() }
private val LocalQiraatBadge = staticCompositionLocalOf { QiraatBadge() }

/**
 * The design tokens of the current theme. Screens read these (and MaterialTheme's typography and
 * shapes, which the apps build from the same tokens) instead of spelling out colors and sizes.
 */
object QiraatTheme {
    val colors: QiraatColors
        @Composable @ReadOnlyComposable
        get() = LocalQiraatColors.current

    val spacing: QiraatSpacing
        @Composable @ReadOnlyComposable
        get() = LocalQiraatSpacing.current

    val radius: QiraatRadius
        @Composable @ReadOnlyComposable
        get() = LocalQiraatRadius.current

    val elevation: QiraatElevation
        @Composable @ReadOnlyComposable
        get() = LocalQiraatElevation.current

    val sizes: QiraatSizes
        @Composable @ReadOnlyComposable
        get() = LocalQiraatSizes.current

    val motion: QiraatMotion
        @Composable @ReadOnlyComposable
        get() = LocalQiraatMotion.current

    /** The Arabic styles, already scaled by the reader's text size setting. */
    val arabic: QiraatArabicType
        @Composable @ReadOnlyComposable
        get() = LocalQiraatArabicType.current

    /** The Latin type scale of the current look; the phone also maps it onto MaterialTheme. */
    val type: QiraatUiType
        @Composable @ReadOnlyComposable
        get() = LocalQiraatUiType.current

    /** How the current look makes its surfaces: opaque, or frosted glass. */
    val surfaces: QiraatSurfaces
        @Composable @ReadOnlyComposable
        get() = LocalQiraatSurfaces.current

    /** The outline around surah and ayah numbers in the current look. */
    val badge: QiraatBadge
        @Composable @ReadOnlyComposable
        get() = LocalQiraatBadge.current
}

/**
 * Provides every token of [skin] to [content], with the Arabic styles scaled by [arabicScale]. The
 * phone's theme calls this around its MaterialTheme.
 */
@Composable
fun ProvideQiraatTokens(skin: QiraatSkin, arabicScale: Float = 1f, content: @Composable () -> Unit) {
    val arabic = remember(arabicScale) { QiraatArabicType().scaled(arabicScale) }
    CompositionLocalProvider(
        LocalQiraatColors provides skin.colors,
        LocalQiraatUiType provides skin.type,
        LocalQiraatRadius provides skin.radius,
        LocalQiraatSurfaces provides skin.surfaces,
        LocalQiraatMotion provides skin.motion,
        LocalQiraatBadge provides skin.badge,
        LocalQiraatArabicType provides arabic,
        content = content,
    )
}

/**
 * Provides [colors] for the current light/dark/dynamic scheme and the Arabic styles scaled by
 * [arabicScale]; every other token keeps the brand's value. The watch's theme calls this: it always
 * wears the mushaf look.
 */
@Composable
fun ProvideQiraatTokens(colors: QiraatColors, arabicScale: Float = 1f, content: @Composable () -> Unit) {
    val arabic = remember(arabicScale) { QiraatArabicType().scaled(arabicScale) }
    CompositionLocalProvider(
        LocalQiraatColors provides colors,
        LocalQiraatArabicType provides arabic,
        content = content,
    )
}

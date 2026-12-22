package dev.sadakat.qiraat.shared.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp

/** Spacing: one rhythm for every screen. [gutter] is the page's side margin. */
@Immutable
data class CelestialSpacing(
    val xs: Dp = SpacingValues.xs,
    val sm: Dp = SpacingValues.sm,
    val md: Dp = SpacingValues.md,
    val lg: Dp = SpacingValues.lg,
    val xl: Dp = SpacingValues.xl,
    val xxl: Dp = SpacingValues.xxl,
    val gutter: Dp = SpacingValues.gutter,
)

/** Corner radii and the sizes components share. */
@Immutable
data class CelestialShapes(
    val card: Dp = ShapeValues.card,
    val tile: Dp = ShapeValues.tile,
    val control: Dp = ShapeValues.control,
    /** The floating player and tab bar: tall enough to thumb, low enough to float. */
    val barHeight: Dp = ShapeValues.barHeight,
    val touchTarget: Dp = ShapeValues.touchTarget,
    val hairline: Dp = ShapeValues.hairline,
)

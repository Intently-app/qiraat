package dev.sadakat.qiraat.core.designsystem.shape

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape

/** The outline around surah and ayah numbers. */
enum class QiraatBadgeShape { OCTAGRAM, CIRCLE, COOKIE }

/**
 * The number badge: its [shape], drawn as an ornament line ([filled] false) or as a solid tonal
 * container ([filled] true).
 */
@Immutable
data class QiraatBadge(val shape: QiraatBadgeShape = QiraatBadgeShape.OCTAGRAM, val filled: Boolean = false)

/** The [Shape] that draws this outline. */
val QiraatBadgeShape.shape: Shape
    get() = when (this) {
        QiraatBadgeShape.OCTAGRAM -> OctagramShape
        QiraatBadgeShape.CIRCLE -> CircleBadgeShape
        QiraatBadgeShape.COOKIE -> CookieShape
    }

package dev.sadakat.qiraat.shared.designsystem.kit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Qira'at's own line icons, on a 24-unit grid with a 1.8 stroke (filled where noted). Drawn in
 * black; tint them where they are shown.
 */
object CelestialIcons {
    /** Home: a mihrab's arch. */
    val Home: ImageVector by lazy {
        stroked("Home") {
            moveTo(5f, 20.5f)
            verticalLineTo(11f)
            curveTo(5f, 7f, 8f, 4.2f, 12f, 3f)
            curveTo(16f, 4.2f, 19f, 7f, 19f, 11f)
            verticalLineTo(20.5f)
            close()
            moveTo(9.5f, 20.5f)
            verticalLineTo(15f)
            curveTo(9.5f, 13.4f, 10.6f, 12.3f, 12f, 12.3f)
            curveTo(13.4f, 12.3f, 14.5f, 13.4f, 14.5f, 15f)
            verticalLineTo(20.5f)
        }
    }

    /** The Quran: an open book. */
    val Quran: ImageVector by lazy {
        stroked("Quran") {
            moveTo(3f, 5.5f)
            curveTo(6f, 4.6f, 9f, 4.9f, 12f, 6.6f)
            curveTo(15f, 4.9f, 18f, 4.6f, 21f, 5.5f)
            verticalLineTo(19f)
            curveTo(18f, 18.1f, 15f, 18.4f, 12f, 20f)
            curveTo(9f, 18.4f, 6f, 18.1f, 3f, 19f)
            close()
            moveTo(12f, 6.6f)
            verticalLineTo(20f)
        }
    }

    /** Speakers: a screen's corner with waves reaching it. */
    val Speakers: ImageVector by lazy {
        stroked("Speakers") {
            moveTo(3f, 8f)
            verticalLineTo(5f)
            horizontalLineTo(21f)
            verticalLineTo(19f)
            horizontalLineTo(14f)
            moveTo(3f, 12f)
            curveTo(6.9f, 12f, 10f, 15.1f, 10f, 19f)
            moveTo(3f, 15.8f)
            curveTo(4.8f, 15.8f, 6.2f, 17.2f, 6.2f, 19f)
            moveTo(3f, 19f)
            horizontalLineTo(3.1f)
        }
    }

    /** You: a person. */
    val You: ImageVector by lazy {
        stroked("You") {
            moveTo(12f, 4.5f)
            curveTo(13.9f, 4.5f, 15.5f, 6.1f, 15.5f, 8f)
            curveTo(15.5f, 9.9f, 13.9f, 11.5f, 12f, 11.5f)
            curveTo(10.1f, 11.5f, 8.5f, 9.9f, 8.5f, 8f)
            curveTo(8.5f, 6.1f, 10.1f, 4.5f, 12f, 4.5f)
            close()
            moveTo(5f, 20f)
            curveTo(5.8f, 16.2f, 8.6f, 14f, 12f, 14f)
            curveTo(15.4f, 14f, 18.2f, 16.2f, 19f, 20f)
        }
    }

    val Search: ImageVector by lazy {
        stroked("Search") {
            moveTo(11f, 4.5f)
            curveTo(14.6f, 4.5f, 17.5f, 7.4f, 17.5f, 11f)
            curveTo(17.5f, 14.6f, 14.6f, 17.5f, 11f, 17.5f)
            curveTo(7.4f, 17.5f, 4.5f, 14.6f, 4.5f, 11f)
            curveTo(4.5f, 7.4f, 7.4f, 4.5f, 11f, 4.5f)
            close()
            moveTo(15.8f, 15.8f)
            lineTo(20f, 20f)
        }
    }

    /** Back: a chevron pointing to where you came from. */
    val Back: ImageVector by lazy {
        stroked("Back") {
            moveTo(15f, 5f)
            lineTo(8f, 12f)
            lineTo(15f, 19f)
        }
    }

    /** Onward: a chevron on rows that open something. */
    val Chevron: ImageVector by lazy {
        stroked("Chevron") {
            moveTo(9f, 5f)
            lineTo(16f, 12f)
            lineTo(9f, 19f)
        }
    }

    /** A tick, for what is chosen. */
    val Check: ImageVector by lazy {
        stroked("Check") {
            moveTo(5f, 12.5f)
            lineTo(10f, 17.5f)
            lineTo(19f, 7f)
        }
    }

    /** Down: closes what rose from the bottom. */
    val Down: ImageVector by lazy {
        stroked("Down") {
            moveTo(5f, 9f)
            lineTo(12f, 16f)
            lineTo(19f, 9f)
        }
    }

    /** Filled: the previous ayah. */
    val Previous: ImageVector by lazy {
        filled("Previous") {
            moveTo(19f, 6.2f)
            curveTo(19f, 5.4f, 18.1f, 4.9f, 17.4f, 5.4f)
            lineTo(9.6f, 10.9f)
            curveTo(9f, 11.3f, 9f, 12.2f, 9.6f, 12.6f)
            lineTo(17.4f, 18.1f)
            curveTo(18.1f, 18.6f, 19f, 18.1f, 19f, 17.3f)
            close()
            roundedBar(5.5f, width = 2.5f)
        }
    }

    /** Download: an arrow into a tray. */
    val Download: ImageVector by lazy {
        stroked("Download") {
            moveTo(12f, 4f)
            verticalLineTo(15f)
            moveTo(7.5f, 10.5f)
            lineTo(12f, 15f)
            lineTo(16.5f, 10.5f)
            moveTo(5f, 19.5f)
            horizontalLineTo(19f)
        }
    }

    /** Text settings: two letters, small and large. */
    val TextSize: ImageVector by lazy {
        stroked("TextSize") {
            moveTo(3f, 19f)
            lineTo(7.5f, 9f)
            lineTo(12f, 19f)
            moveTo(4.6f, 15.5f)
            horizontalLineTo(10.4f)
            moveTo(12.5f, 19f)
            lineTo(16.5f, 5f)
            lineTo(20.5f, 19f)
            moveTo(14f, 14f)
            horizontalLineTo(19f)
        }
    }

    /** More actions: three dots. */
    val More: ImageVector by lazy {
        filled("More") {
            dot(12f, 5.5f)
            dot(12f, 12f)
            dot(12f, 18.5f)
        }
    }

    /** Filled. */
    val Play: ImageVector by lazy {
        filled("Play") {
            moveTo(8f, 5.2f)
            curveTo(8f, 4.4f, 8.9f, 3.9f, 9.6f, 4.3f)
            lineTo(19.2f, 10.3f)
            curveTo(19.9f, 10.7f, 19.9f, 11.7f, 19.2f, 12.1f)
            lineTo(9.6f, 18.1f)
            curveTo(8.9f, 18.5f, 8f, 18f, 8f, 17.2f)
            close()
        }
    }

    /** Filled. */
    val Pause: ImageVector by lazy {
        filled("Pause") {
            roundedBar(6.5f)
            roundedBar(13.5f)
        }
    }

    /** Filled: the next ayah. */
    val Next: ImageVector by lazy {
        filled("Next") {
            moveTo(5f, 6.2f)
            curveTo(5f, 5.4f, 5.9f, 4.9f, 6.6f, 5.4f)
            lineTo(14.4f, 10.9f)
            curveTo(15f, 11.3f, 15f, 12.2f, 14.4f, 12.6f)
            lineTo(6.6f, 18.1f)
            curveTo(5.9f, 18.6f, 5f, 18.1f, 5f, 17.3f)
            close()
            roundedBar(16f, width = 2.5f)
        }
    }

    /** Reels: a tall card with an arch in it, the app's mark in a frame. */
    val Reels: ImageVector by lazy {
        stroked("Reels") {
            moveTo(8f, 3f)
            horizontalLineTo(16f)
            curveTo(17.4f, 3f, 18.5f, 4.1f, 18.5f, 5.5f)
            verticalLineTo(18.5f)
            curveTo(18.5f, 19.9f, 17.4f, 21f, 16f, 21f)
            horizontalLineTo(8f)
            curveTo(6.6f, 21f, 5.5f, 19.9f, 5.5f, 18.5f)
            verticalLineTo(5.5f)
            curveTo(5.5f, 4.1f, 6.6f, 3f, 8f, 3f)
            close()
            moveTo(9.5f, 16.5f)
            verticalLineTo(11.5f)
            curveTo(9.5f, 9.9f, 10.5f, 8.6f, 12f, 7.8f)
            curveTo(13.5f, 8.6f, 14.5f, 9.9f, 14.5f, 11.5f)
            verticalLineTo(16.5f)
        }
    }

    /** Save: a bookmark, outlined. */
    val Bookmark: ImageVector by lazy { stroked("Bookmark") { bookmark() } }

    /** Saved: the bookmark, filled. */
    val BookmarkFilled: ImageVector by lazy { filled("BookmarkFilled") { bookmark() } }

    /** Share: an arrow rising out of a tray. */
    val Share: ImageVector by lazy {
        stroked("Share") {
            moveTo(8.5f, 9.5f)
            horizontalLineTo(7f)
            curveTo(6.2f, 9.5f, 5.5f, 10.2f, 5.5f, 11f)
            verticalLineTo(19f)
            curveTo(5.5f, 19.8f, 6.2f, 20.5f, 7f, 20.5f)
            horizontalLineTo(17f)
            curveTo(17.8f, 20.5f, 18.5f, 19.8f, 18.5f, 19f)
            verticalLineTo(11f)
            curveTo(18.5f, 10.2f, 17.8f, 9.5f, 17f, 9.5f)
            horizontalLineTo(15.5f)
            moveTo(12f, 14f)
            verticalLineTo(3.5f)
            moveTo(8.5f, 7f)
            lineTo(12f, 3.5f)
            lineTo(15.5f, 7f)
        }
    }

    /** Loop: two arrows chasing each other round. */
    val Loop: ImageVector by lazy {
        stroked("Loop") {
            moveTo(4.5f, 12f)
            curveTo(4.5f, 9.5f, 6.5f, 7.5f, 9f, 7.5f)
            horizontalLineTo(18f)
            moveTo(15f, 4.5f)
            lineTo(18f, 7.5f)
            lineTo(15f, 10.5f)
            moveTo(19.5f, 12f)
            curveTo(19.5f, 14.5f, 17.5f, 16.5f, 15f, 16.5f)
            horizontalLineTo(6f)
            moveTo(9f, 13.5f)
            lineTo(6f, 16.5f)
            lineTo(9f, 19.5f)
        }
    }

    /** Listen: headphones. */
    val Listen: ImageVector by lazy {
        stroked("Listen") {
            moveTo(4.5f, 16f)
            verticalLineTo(12.5f)
            curveTo(4.5f, 8.4f, 7.9f, 5f, 12f, 5f)
            curveTo(16.1f, 5f, 19.5f, 8.4f, 19.5f, 12.5f)
            verticalLineTo(16f)
            moveTo(4.5f, 14f)
            horizontalLineTo(7f)
            verticalLineTo(19.5f)
            horizontalLineTo(5.5f)
            curveTo(4.9f, 19.5f, 4.5f, 19.1f, 4.5f, 18.5f)
            close()
            moveTo(19.5f, 14f)
            horizontalLineTo(17f)
            verticalLineTo(19.5f)
            horizontalLineTo(18.5f)
            curveTo(19.1f, 19.5f, 19.5f, 19.1f, 19.5f, 18.5f)
            close()
        }
    }

    private fun PathBuilder.bookmark() {
        moveTo(7f, 4.5f)
        curveTo(7f, 3.9f, 7.4f, 3.5f, 8f, 3.5f)
        horizontalLineTo(16f)
        curveTo(16.6f, 3.5f, 17f, 3.9f, 17f, 4.5f)
        verticalLineTo(20.5f)
        lineTo(12f, 16.8f)
        lineTo(7f, 20.5f)
        close()
    }

    private fun PathBuilder.dot(x: Float, y: Float, r: Float = 1.8f) {
        moveTo(x, y - r)
        curveTo(x + r * 1.33f, y - r, x + r * 1.33f, y + r, x, y + r)
        curveTo(x - r * 1.33f, y + r, x - r * 1.33f, y - r, x, y - r)
        close()
    }

    private fun PathBuilder.roundedBar(left: Float, width: Float = 4f) {
        val r = width / 2f
        moveTo(left + r, 5f)
        curveTo(left + width, 5f, left + width, 5f, left + width, 5f + r)
        verticalLineTo(19f - r)
        curveTo(left + width, 19f, left + width, 19f, left + r, 19f)
        curveTo(left, 19f, left, 19f, left, 19f - r)
        verticalLineTo(5f + r)
        curveTo(left, 5f, left, 5f, left + r, 5f)
        close()
    }

    private fun stroked(name: String, block: PathBuilder.() -> Unit) = icon(name) {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }

    private fun filled(name: String, block: PathBuilder.() -> Unit) = icon(name) {
        path(fill = SolidColor(Color.Black), pathBuilder = block)
    }

    private fun icon(name: String, block: ImageVector.Builder.() -> ImageVector.Builder) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).block().build()
}

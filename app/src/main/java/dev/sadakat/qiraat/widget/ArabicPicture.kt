package dev.sadakat.qiraat.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.util.TypedValue
import androidx.compose.ui.unit.TextUnit
import dev.sadakat.qiraat.shared.designsystem.CelestialTextSizes

/**
 * An ayah drawn in the app's Quran font. A home screen draws a widget's text itself, in fonts of its own,
 * so the Arabic goes to it as a picture: white, for the widget to tint.
 */
internal class ArabicPicture(private val context: Context) {

    private val font: Typeface by lazy { Typeface.createFromAsset(context.assets, FONT) }

    /**
     * [text] in the largest size with which it fits [width] by [height] px, whole; null if none does.
     */
    fun fitting(text: String, width: Int, height: Int): Bitmap? = CelestialTextSizes.quran.asSequence()
        .map { layout(text, width, it) }
        .firstOrNull { it.height <= height }
        ?.let(::draw)

    /** [text] in the smallest size, however high it comes out. */
    fun smallest(text: String, width: Int): Bitmap = draw(layout(text, width, CelestialTextSizes.quran.last()))

    private fun layout(text: String, width: Int, size: TextUnit): StaticLayout {
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            typeface = font
            color = Color.WHITE
            textSize = px(size)
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .build()
    }

    private fun draw(layout: StaticLayout): Bitmap =
        Bitmap.createBitmap(layout.width, layout.height, Bitmap.Config.ARGB_8888).also { layout.draw(Canvas(it)) }

    private fun px(size: TextUnit): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size.value, context.resources.displayMetrics)

    /** An ayah's [picture] with its translation under it in [translationSize], [height] px together. */
    class WithTranslation(val picture: Bitmap, val translationSize: TextUnit, val height: Int)

    /** [arabic] with its [translation], both whole in [room] px: the translation goes a size smaller before it goes. */
    fun withTranslation(arabic: String, translation: String, width: Int, room: Int): WithTranslation? =
        listOf(CelestialTextSizes.body, CelestialTextSizes.caption).firstNotNullOfOrNull { size ->
            val below = height(translation, width, size)
            fitting(arabic, width, room - below)?.let { WithTranslation(it, size, it.height + below) }
        }

    /** How much height [reference] takes over the picture, and [translator] under the translation, with a gap. */
    fun above(reference: String, width: Int): Int = height(reference, width, CelestialTextSizes.label)

    fun under(translator: String, width: Int): Int = height(translator, width, CelestialTextSizes.caption)

    /** In the phone's own font, with its lines broken and spaced as the home screen's text view does it. */
    private fun height(text: String, width: Int, size: TextUnit): Int {
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply { textSize = px(size) }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setBreakStrategy(LineBreaker.BREAK_STRATEGY_HIGH_QUALITY)
            .apply {
                // Bangla comes from another font than the phone's first: its lines are higher, and its letters reach
                // beyond their width.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) setUseLineSpacingFromFallbacks(true)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) setUseBoundsForWidth(true)
            }
            .build()
        return layout.height + context.px(Space.sm)
    }

    private companion object {
        /** Where Compose Multiplatform packs the shared UI's font. */
        const val FONT = "composeResources/dev.sadakat.qiraat.shared.resources/font/amiri_quran.ttf"
    }
}

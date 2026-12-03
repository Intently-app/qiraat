package dev.sadakat.qiraat.shared.presentation.reels

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.ByteArrayOutputStream

internal actual fun ImageBitmap.toPng(): ByteArray = ByteArrayOutputStream().use { out ->
    asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out)
    out.toByteArray()
}

/** PNG ignores the quality; Android asks for one anyway. */
private const val PNG_QUALITY = 100

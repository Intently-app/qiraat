package dev.sadakat.qiraat.shared.presentation.reels

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.arches.ArchesMotion
import dev.sadakat.qiraat.shared.designsystem.arches.VoiceArches
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.reels_share_reference
import org.jetbrains.compose.resources.stringResource

/** A PNG file's bytes of this image. */
internal expect fun ImageBitmap.toPng(): ByteArray

/**
 * A passage as a picture to share, 9:16 like a story: the sky and the voice arches, the passage's
 * Arabic in the app's Quran script (from the bundled text, never retyped), its translation, where
 * it is in the Quran, and the app's name, small.
 */
@Composable
fun ShareCard(passage: ReelPassage, text: PassageText, translation: Track?, modifier: Modifier = Modifier) {
    val colors = Celestial.colors
    Box(modifier) {
        CelestialSky(Modifier.fillMaxSize(), glowCenter = Offset(0.5f, 0.2f))
        Column(
            Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 36.dp),
            verticalArrangement = Arrangement.spacedBy(Celestial.spacing.lg, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            VoiceArches(
                motion = { ArchesMotion(time = 0f, energy = 0.5f) },
                colors = colors.arches,
                modifier = Modifier.size(132.dp),
            )
            text.ayahs.forEach { ayah ->
                BasicText(
                    ayah.arabic,
                    style = Celestial.quran.title.copy(color = colors.arabic, textAlign = TextAlign.Center),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            val meaning = translation?.let { track ->
                text.ayahs.mapNotNull { it.translation(track) }.joinToString(" ")
            }
            if (!meaning.isNullOrBlank()) {
                BasicText(
                    meaning,
                    style = Celestial.type.body.copy(color = colors.inkMuted, textAlign = TextAlign.Center),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Eyebrow(
                stringResource(
                    Res.string.reels_share_reference,
                    text.surah.nameEnglish,
                    passage.surah,
                    passage.ayahRange(),
                ),
            )
        }
        BasicText(
            "Qira'at",
            style = Celestial.type.label.copy(color = colors.inkFaint),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
        )
    }
}

/**
 * Draws [content] off screen at [SHARE_WIDTH_PX] x [SHARE_HEIGHT_PX] (laid out as a 360 x 640 dp
 * phone, whatever this screen's density), and hands the picture to [onCapture] once drawn. Nothing
 * of it shows on screen.
 */
@Composable
internal fun CaptureOffScreen(onCapture: (ImageBitmap) -> Unit, content: @Composable () -> Unit) {
    val layer = rememberGraphicsLayer()
    val captured by rememberUpdatedState(onCapture)
    CompositionLocalProvider(LocalDensity provides Density(SHARE_DENSITY, fontScale = 1f)) {
        Box(
            Modifier
                .requiredSize(SHARE_WIDTH_DP.dp, SHARE_HEIGHT_DP.dp)
                // Recorded into the layer, never drawn here.
                .drawWithContent { layer.record { this@drawWithContent.drawContent() } },
        ) { content() }
    }
    LaunchedEffect(layer) {
        // Two frames: the first lays the card out and records it, the second has it whole.
        withFrameNanos { }
        withFrameNanos { }
        captured(layer.toImageBitmap())
    }
}

private const val SHARE_DENSITY = 3f
private const val SHARE_WIDTH_DP = 360
private const val SHARE_HEIGHT_DP = 640

/** The share picture's size: a 1080 x 1920 story. */
internal const val SHARE_WIDTH_PX = SHARE_WIDTH_DP * 3
internal const val SHARE_HEIGHT_PX = SHARE_HEIGHT_DP * 3

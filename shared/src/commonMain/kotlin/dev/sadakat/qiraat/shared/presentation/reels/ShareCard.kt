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
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.arches.ArchesMotion
import dev.sadakat.qiraat.shared.designsystem.arches.VoiceArches
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.presentation.translation.forTranslation
import dev.sadakat.qiraat.shared.presentation.translation.translationCredit
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.reels_share_reference
import org.jetbrains.compose.resources.stringResource

/** A PNG file's bytes of this image. */
internal expect fun ImageBitmap.toPng(): ByteArray

/**
 * A passage as a picture to share, 9:16 like a story: the sky and the voice arches, the passage's
 * Arabic in the app's Quran script (from the bundled text, never retyped) with each ayah's end
 * marked, its translation, where it is in the Quran, and the app's name, small. The Arabic and the
 * translation shrink to fit, so a long passage keeps its reference on the card; the longest give
 * the whole card to the Arabic.
 */
@Composable
fun ShareCard(passage: ReelPassage, text: PassageText, translation: Track?, modifier: Modifier = Modifier) {
    val colors = Celestial.colors
    val arabic = text.ayahs.joinToString(" ") { "${it.arabic} ﴿${arabicDigits(it.number)}﴾" }
    // A very long passage gives the card to its Arabic: the translation still goes with the shared text.
    val meaning = translation?.takeIf { arabic.length <= ROOM_FOR_TRANSLATION }
        ?.let { track -> text.ayahs.mapNotNull { it.translation(track) }.joinToString(" ") }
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
                modifier = Modifier.size(120.dp),
            )
            val arabicStyle = Celestial.quran.title.copy(
                color = colors.arabic,
                textAlign = TextAlign.Center,
                // Spacing that shrinks with the text, so fitting the text fits its lines too.
                lineHeight = ARABIC_LINE_HEIGHT.em,
            )
            BasicText(
                arabic,
                style = arabicStyle,
                // Never cut short: the Quran's text is shown whole or not at all, so it only shrinks.
                autoSize = TextAutoSize.StepBased(
                    minFontSize = 8.sp,
                    maxFontSize = arabicStyle.fontSize,
                    stepSize = 0.5.sp,
                ),
                modifier = Modifier.fillMaxWidth().weight(ARABIC_SHARE, fill = false),
            )
            if (!meaning.isNullOrBlank()) {
                val meaningStyle = Celestial.type.body.copy(lineHeight = MEANING_LINE_HEIGHT.em).forTranslation()
                    .copy(color = colors.inkMuted, textAlign = TextAlign.Center)
                BasicText(
                    meaning,
                    style = meaningStyle,
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = meaningStyle.fontSize),
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                )
                translationCredit()?.let {
                    BasicText(it, style = Celestial.type.caption.copy(color = colors.inkMuted))
                }
            }
            Eyebrow(
                stringResource(
                    Res.string.reels_share_reference,
                    text.surah.nameEnglish,
                    passage.surah,
                    passage.ayahRange(),
                ),
            )
            BasicText("Qira'at", style = Celestial.type.label.copy(color = colors.inkFaint))
        }
    }
}

/** [n] in Arabic-Indic digits, as the mushaf numbers its ayahs. */
internal fun arabicDigits(n: Int): String = n.toString().map { '\u0660' + (it - '0') }.joinToString("")

/** How much more room the Arabic gets than the translation when both are long. */
private const val ARABIC_SHARE = 1.6f

/** Past this much Arabic (marks included) the card leaves the translation to the shared text. */
private const val ROOM_FOR_TRANSLATION = 520
private const val ARABIC_LINE_HEIGHT = 1.9f
private const val MEANING_LINE_HEIGHT = 1.4f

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

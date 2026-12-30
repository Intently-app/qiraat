package dev.sadakat.qiraat.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import dev.sadakat.qiraat.R
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.shared.designsystem.CelestialShapes
import java.util.Locale

/** Surah and ayah with play/pause, or an invitation while nothing has been played. */
@Composable
internal fun ContinueContent(state: ContinueState?, look: WidgetLook, onOpen: Action, onPlayPause: Action) {
    val context = LocalContext.current
    WidgetPanel(look, onOpen) {
        if (state == null) {
            Text(context.getString(R.string.widget_continue_empty), style = look.title)
            return@WidgetPanel
        }
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight()) {
                // The label is the first to go where the widget is one row high.
                if (LocalSize.current.height >= Low) {
                    val label = if (state.isPlaying) R.string.widget_continue_playing else R.string.widget_continue_name
                    Text(context.getString(label), style = look.eyebrow, maxLines = 1)
                }
                Text(state.surah, style = look.title, maxLines = 1)
                Text(
                    context.getString(R.string.widget_continue_ayah, "${state.ref.ayah}", "${state.ayahCount}"),
                    style = look.caption,
                    maxLines = 1,
                )
            }
            Spacer(GlanceModifier.width(Space.md))
            PlayPause(state.isPlaying, look, onPlayPause)
        }
    }
}

@Composable
private fun PlayPause(isPlaying: Boolean, look: WidgetLook, onClick: Action) {
    val label = LocalContext.current.getString(if (isPlaying) R.string.widget_pause else R.string.widget_play)
    Box(
        GlanceModifier
            .size(CelestialShapes().touchTarget)
            .background(ImageProvider(R.drawable.widget_disc), colorFilter = ColorFilter.tint(look.accent))
            .clickable(onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            ImageProvider(if (isPlaying) R.drawable.widget_pause else R.drawable.widget_play),
            contentDescription = null,
            modifier = GlanceModifier.size(Space.xl),
            colorFilter = ColorFilter.tint(look.onAccent),
        )
    }
}

/**
 * The day's ayah over its translation. Where both don't fit whole, the Arabic stands alone. The translator is named in
 * the room that is left: neither text gives way to it.
 */
@Composable
internal fun AyahContent(state: AyahState, look: WidgetLook, onOpen: Action) {
    val context = LocalContext.current
    val size = LocalSize.current
    val width = context.px(size.width - PanelPadding * 2)
    val (surah, ayah) = state.ref
    val reference = context.getString(R.string.widget_ayah_reference, state.surah, "$surah", "$ayah")
    val pictures = ArabicPicture(context)
    val room = context.px(size.height - PanelPadding * 2) - pictures.above(reference, width)
    val both = pictures.withTranslation(state.arabic, state.translation, width, room)
    val translator = state.translator?.takeIf { both != null && both.height + pictures.under(it, width) <= room }
    WidgetPanel(look, onOpen) {
        Column(GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(reference, style = look.eyebrow, maxLines = 1)
            Spacer(GlanceModifier.height(Space.sm))
            Image(
                ImageProvider(
                    both?.picture
                        ?: pictures.fitting(state.arabic, width, room)
                        ?: pictures.smallest(state.arabic, width),
                ),
                contentDescription = state.arabic,
                modifier = GlanceModifier.fillMaxWidth(),
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(look.arabic),
            )
            if (both != null) {
                Spacer(GlanceModifier.height(Space.sm))
                Text(
                    state.translation,
                    style = look.body.copy(fontSize = both.translationSize, textAlign = TextAlign.Center),
                )
            }
            if (translator != null) {
                Spacer(GlanceModifier.height(Space.sm))
                Text(translator, style = look.caption, maxLines = 1)
            }
        }
    }
}

/** The share of the Quran's ayahs heard, as a figure, a line and a count. */
@Composable
internal fun ProgressContent(state: ProgressState, look: WidgetLook, onOpen: Action) {
    val context = LocalContext.current
    val percent = (state.coverage * PERCENT).toInt()
    WidgetPanel(look, onOpen) {
        Column(GlanceModifier.fillMaxWidth()) {
            Text(context.getString(R.string.widget_progress_name), style = look.eyebrow, maxLines = 1)
            Text(
                if (percent == 0 && state.ayahsHeard > 0) {
                    context.getString(R.string.widget_progress_little)
                } else {
                    context.getString(R.string.widget_progress_percent, "$percent")
                },
                style = look.figure,
                maxLines = 1,
            )
            Spacer(GlanceModifier.height(Space.sm))
            LinearProgressIndicator(
                progress = state.coverage,
                modifier = GlanceModifier.fillMaxWidth().height(Space.xs),
                color = look.accent,
                backgroundColor = look.track,
            )
            Spacer(GlanceModifier.height(Space.sm))
            Text(
                context.getString(
                    R.string.widget_progress_ayahs,
                    grouped(state.ayahsHeard),
                    grouped(QuranMeta.TOTAL_AYAHS),
                ),
                style = look.caption,
            )
        }
    }
}

internal fun Context.px(dp: Dp): Int = (dp.value * resources.displayMetrics.density).toInt()

private const val PERCENT = 100

/** 6,236: as the English text around it writes it, whatever the phone's language. */
private fun grouped(number: Int): String = String.format(Locale.ENGLISH, "%,d", number)

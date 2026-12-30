package dev.sadakat.qiraat.widget

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.core.view.children
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import kotlinx.coroutines.runBlocking

/** Shows [content] in this home screen as a widget of [size]: Glance's RemoteViews, inflated and laid out. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
internal fun FrameLayout.show(context: Context, size: DpSize, content: @Composable () -> Unit) = runBlocking {
    val width = context.px(size.width)
    val height = context.px(size.height)
    removeAllViews()
    addView(
        GlanceRemoteViews().compose(context, size, content = content).remoteViews.apply(context, this@show),
        FrameLayout.LayoutParams(width, height),
    )
    measure(
        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
    )
    layout(0, 0, width, height)
}

/** This view and all that are in it. */
internal fun View.all(): Sequence<View> =
    sequenceOf(this) + ((this as? ViewGroup)?.children.orEmpty().flatMap { it.all() })

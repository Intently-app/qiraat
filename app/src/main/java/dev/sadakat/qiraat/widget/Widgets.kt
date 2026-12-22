package dev.sadakat.qiraat.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.sadakat.qiraat.MainActivity
import dev.sadakat.qiraat.core.domain.model.ThemeMode
import dev.sadakat.qiraat.shared.app.AppOpening
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** What Glance's classes, which it makes itself, take from the app. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun states(): WidgetStates
    fun playPause(): WidgetPlayPause
}

internal fun Context.widgetEntryPoint(): WidgetEntryPoint =
    EntryPointAccessors.fromApplication(applicationContext, WidgetEntryPoint::class.java)

/**
 * A widget showing [S]. The first state is there before anything is drawn; while Glance keeps the widget
 * composed it then follows the flow by itself.
 */
abstract class StateWidget<S> : GlanceAppWidget() {

    /** The exact size: the ayah's picture is drawn for it. */
    override val sizeMode: SizeMode = SizeMode.Exact

    protected abstract fun state(states: WidgetStates): Flow<S>

    @Composable
    protected abstract fun Content(context: Context, state: S, look: WidgetLook)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val states = context.widgetEntryPoint().states()
        val flow = state(states)
        val first = flow.first()
        val firstTheme: ThemeMode = states.theme.first()
        provideContent {
            val current by flow.collectAsState(first)
            val theme by states.theme.collectAsState(firstTheme)
            Content(context, current, WidgetLook(theme))
        }
    }
}

class ContinueWidget : StateWidget<ContinueState?>() {
    override fun state(states: WidgetStates): Flow<ContinueState?> = states.continueListening

    @Composable
    override fun Content(context: Context, state: ContinueState?, look: WidgetLook) = ContinueContent(
        state,
        look,
        onOpen = actionStartActivity(
            MainActivity.opening(context, if (state == null) AppOpening.Home else AppOpening.Player),
        ),
        onPlayPause = actionRunCallback<PlayPauseAction>(),
    )
}

class AyahWidget : StateWidget<AyahState>() {
    override fun state(states: WidgetStates): Flow<AyahState> = states.ayahOfTheDay

    @Composable
    override fun Content(context: Context, state: AyahState, look: WidgetLook) = AyahContent(
        state,
        look,
        onOpen = actionStartActivity(MainActivity.opening(context, AppOpening.Reader(state.ref.surah, state.ref.ayah))),
    )
}

class ProgressWidget : StateWidget<ProgressState>() {
    override fun state(states: WidgetStates): Flow<ProgressState> = states.progress

    @Composable
    override fun Content(context: Context, state: ProgressState, look: WidgetLook) = ProgressContent(
        state,
        look,
        onOpen = actionStartActivity(MainActivity.opening(context, AppOpening.Progress)),
    )
}

class ContinueWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ContinueWidget()
}

class AyahWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AyahWidget()
}

class ProgressWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ProgressWidget()
}

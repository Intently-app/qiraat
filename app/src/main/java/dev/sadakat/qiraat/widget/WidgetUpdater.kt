package dev.sadakat.qiraat.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Draws the widgets on the home screens anew; an interface for tests. */
interface WidgetRedraw {
    suspend fun continueListening()
    suspend fun ayahOfTheDay()
    suspend fun progress()
}

class GlanceWidgetRedraw @Inject constructor(@param:ApplicationContext private val context: Context) : WidgetRedraw {
    override suspend fun continueListening() = ContinueWidget().updateAll(context)
    override suspend fun ayahOfTheDay() = AyahWidget().updateAll(context)
    override suspend fun progress() = ProgressWidget().updateAll(context)
}

/** Keeps the widgets in step with the app while it runs: with what plays, what was heard, and the theme. */
@OptIn(FlowPreview::class)
@Singleton
class WidgetUpdater @Inject constructor(private val states: WidgetStates, private val redraw: WidgetRedraw) {

    fun start(scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)) {
        scope.follow(states.continueListening, redraw::continueListening)
        scope.follow(states.ayahOfTheDay, redraw::ayahOfTheDay)
        scope.follow(states.progress, redraw::progress)
    }

    private fun <S> CoroutineScope.follow(state: Flow<S>, redraw: suspend () -> Unit) = launch {
        combine(state, states.theme, ::Pair).distinctUntilChanged().debounce(SETTLE_MS).collect { redraw() }
    }

    private companion object {
        /** Loading, then playing, are two changes a moment apart: one drawing shows both. */
        const val SETTLE_MS = 300L
    }
}

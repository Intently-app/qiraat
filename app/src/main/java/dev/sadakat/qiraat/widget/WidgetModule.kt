package dev.sadakat.qiraat.widget

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface WidgetModule {

    @Binds
    fun bindWidgetRedraw(redraw: GlanceWidgetRedraw): WidgetRedraw

    @Binds
    fun bindPlaybackServiceHold(hold: ControllerServiceHold): PlaybackServiceHold
}

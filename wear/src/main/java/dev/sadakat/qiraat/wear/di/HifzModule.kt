package dev.sadakat.qiraat.wear.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.sadakat.qiraat.core.data.link.HifzSync
import dev.sadakat.qiraat.core.domain.hifz.HifzTracker
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.wear.sync.WearableHifzChannel
import kotlinx.coroutines.Dispatchers
import java.time.LocalDate
import javax.inject.Singleton

/** The memorising plan, kept in step with the phone. */
@Module
@InstallIn(SingletonComponent::class)
object HifzModule {

    @Provides
    @Singleton
    fun provideHifzSync(settings: QuranSettings, channel: WearableHifzChannel): HifzSync =
        HifzSync(settings, channel, HifzSync.Side.WATCH)

    @Provides
    fun provideHifzTracker(settings: QuranSettings): HifzTracker =
        HifzTracker(settings, today = { LocalDate.now().toEpochDay() }, background = Dispatchers.Default)
}

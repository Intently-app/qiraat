package dev.sadakat.qiraat.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.sadakat.qiraat.core.data.link.HifzSync
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.watch.WearableHifzChannel
import javax.inject.Singleton

/** The memorising plan, kept in step with the watches. */
@Module
@InstallIn(SingletonComponent::class)
object HifzModule {

    @Provides
    @Singleton
    fun provideHifzSync(settings: QuranSettings, channel: WearableHifzChannel): HifzSync =
        HifzSync(settings, channel, HifzSync.Side.PHONE)
}

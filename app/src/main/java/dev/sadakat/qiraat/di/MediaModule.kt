package dev.sadakat.qiraat.di

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.sadakat.qiraat.core.data.audio.QuranCache
import dev.sadakat.qiraat.core.data.player.ExoQuranPlayer
import dev.sadakat.qiraat.core.data.player.ExoWordAudio
import dev.sadakat.qiraat.core.domain.player.WordAudio
import javax.inject.Singleton

@OptIn(UnstableApi::class)
@Module
@InstallIn(SingletonComponent::class)
object MediaModule {

    /** The app-wide player. Reads downloaded audio from [QuranCache] and streams the rest. */
    @Provides
    @Singleton
    fun provideExoPlayer(@ApplicationContext context: Context, quranCache: QuranCache): ExoPlayer =
        newPlayer(context, quranCache)

    /** Says a tapped word on a player of its own, so the surah's keeps its place. */
    @Provides
    @Singleton
    fun provideWordAudio(@ApplicationContext context: Context, quranCache: QuranCache): WordAudio =
        ExoWordAudio { newPlayer(context, quranCache) }

    private fun newPlayer(context: Context, quranCache: QuranCache): ExoPlayer {
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .setUsage(C.USAGE_MEDIA)
            .build()

        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(context).setDataSourceFactory(quranCache.playbackDataSourceFactory),
            )
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    /** Session over [ExoQuranPlayer.sessionPlayer] so notification next/previous move by ayah. */
    @Provides
    @Singleton
    fun provideMediaSession(@ApplicationContext context: Context, quranPlayer: ExoQuranPlayer): MediaSession =
        MediaSession.Builder(context, quranPlayer.sessionPlayer).build()
}

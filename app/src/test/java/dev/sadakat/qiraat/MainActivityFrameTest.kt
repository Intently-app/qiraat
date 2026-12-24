package dev.sadakat.qiraat

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.os.Looper
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import dagger.hilt.components.SingletonComponent
import dev.sadakat.qiraat.cast.Casting
import dev.sadakat.qiraat.core.data.audio.AssetAudioTimings
import dev.sadakat.qiraat.core.data.audio.MediaSurahDownloads
import dev.sadakat.qiraat.core.data.audio.QuranCache
import dev.sadakat.qiraat.core.data.listening.RoomListeningHistory
import dev.sadakat.qiraat.core.data.player.ExoQuranPlayer
import dev.sadakat.qiraat.core.data.settings.DataStoreQuranSettings
import dev.sadakat.qiraat.core.data.text.AssetQuranText
import dev.sadakat.qiraat.core.data.text.AssetWordMeanings
import dev.sadakat.qiraat.core.domain.model.ReadingPrefs
import dev.sadakat.qiraat.core.domain.model.ThemeMode
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.repository.AudioTimings
import dev.sadakat.qiraat.core.domain.repository.ListeningHistory
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import dev.sadakat.qiraat.core.domain.repository.SavedPassages
import dev.sadakat.qiraat.core.domain.repository.SurahDownloads
import dev.sadakat.qiraat.core.domain.repository.WordMeanings
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.di.QuranModule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Optional
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Singleton

@HiltAndroidTest
@UninstallModules(QuranModule::class)
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class MainActivityFrameTest {

    @get:Rule
    val hilt = HiltAndroidRule(this)

    // Reduce motion stills the Celestial sky's frame clock, which otherwise asks for a frame every
    // frame: Robolectric's paused looper would never get past it to the recompositions this checks.
    private val settings = HeldReadingPrefs(ReadingPrefs(themeMode = ThemeMode.DARK, reduceMotion = true))

    @Test
    fun `the first composed frame keeps the window the settings painted`() {
        // Robolectric's day mode is the light system: onCreate paints the night sky of the saved
        // dark theme, and the first composed frame, before the settings arrive, must not repaint
        // it with the dawn.
        val activity = Robolectric.buildActivity(MainActivity::class.java)
            .create().start().resume().visible().get()

        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(
            ThemeMode.DARK.windowColor(systemNight = false),
            pageColor(activity),
        )

        // Once the settings reach the ViewModel the effect applies them, and later tone changes
        // still repaint: guarding the placeholder frame must not disable the effect.
        settings.release.complete(Unit)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(
            ThemeMode.DARK.windowColor(systemNight = false),
            pageColor(activity),
        )

        runBlocking { settings.updateReadingPrefs { it.copy(themeMode = ThemeMode.LIGHT) } }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(
            ThemeMode.LIGHT.windowColor(systemNight = false),
            pageColor(activity),
        )
    }

    private fun pageColor(activity: MainActivity): Int =
        (shadowOf(activity.window).backgroundDrawable as ColorDrawable).color

    /** Only [QuranSettings] is swapped for [settings]; the rest is [QuranModule], unchanged. */
    @Module
    @InstallIn(SingletonComponent::class)
    inner class StubQuranModule {

        @Provides
        @Singleton
        fun provideQuranSettings(): QuranSettings = settings

        @Provides
        @Singleton
        fun provideQuranCache(@ApplicationContext context: Context): QuranCache = QuranModule.provideQuranCache(context)

        @Provides
        @Singleton
        fun provideSurahDownloads(@ApplicationContext context: Context, quranCache: QuranCache): SurahDownloads =
            QuranModule.provideSurahDownloads(context, quranCache)

        @Provides
        @Singleton
        fun provideAudioTimings(@ApplicationContext context: Context): AudioTimings =
            QuranModule.provideAudioTimings(context)

        @Provides
        @Singleton
        fun provideWordMeanings(@ApplicationContext context: Context): WordMeanings =
            QuranModule.provideWordMeanings(context)

        @Provides
        @Singleton
        fun provideListeningHistory(@ApplicationContext context: Context): ListeningHistory =
            QuranModule.provideListeningHistory(context)

        @Provides
        @Singleton
        fun provideCasting(@ApplicationContext context: Context): Optional<Casting> =
            QuranModule.provideCasting(context)

        @Provides
        @Singleton
        fun provideSavedPassages(@ApplicationContext context: Context): SavedPassages =
            QuranModule.provideSavedPassages(context)

        @Provides
        @Singleton
        @Suppress("LongParameterList") // The player's collaborators, each one injected.
        fun provideExoQuranPlayer(
            @ApplicationContext context: Context,
            exoPlayer: ExoPlayer,
            quranText: QuranText,
            quranSettings: QuranSettings,
            timings: AudioTimings,
            history: ListeningHistory,
        ): ExoQuranPlayer = ExoQuranPlayer(
            context = context,
            exoPlayer = exoPlayer,
            quranText = quranText,
            settings = quranSettings,
            timings = timings,
            history = history,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
        )

        @Provides
        fun provideQuranPlayer(player: ExoQuranPlayer): QuranPlayer = player
    }
}

/**
 * Serves the saved prefs to `onCreate`'s synchronous read, then holds them back from the
 * ViewModel until [release]: the first composed frame runs on the state-in placeholder, exactly
 * as on a cold start before the DataStore emission has arrived.
 */
private class HeldReadingPrefs private constructor(
    private val saved: FakeQuranSettings,
    val release: CompletableDeferred<Unit>,
) : QuranSettings by saved {

    constructor(prefs: ReadingPrefs) : this(FakeQuranSettings(readingPrefs = prefs), CompletableDeferred())

    private val readByOnCreate = AtomicBoolean(false)

    override val readingPrefs: Flow<ReadingPrefs> = flow {
        if (readByOnCreate.compareAndSet(false, true)) {
            emit(saved.readingPrefs.value)
        } else {
            release.await()
            emitAll(saved.readingPrefs)
        }
    }
}

package dev.sadakat.qiraat.core.data.settings

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import dev.sadakat.qiraat.core.domain.model.ReadingPrefs
import dev.sadakat.qiraat.core.domain.player.PlaybackSpeed
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.Executors

class BackgroundDataStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a thread blocked for the settings gets them, though it began reading them while another did`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val main = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        val firstRead = CompletableDeferred<Unit>()
        val settings = DataStoreQuranSettings(
            PreferenceDataStoreFactory.create(migrations = listOf(SlowFirstRead(firstRead)), scope = scope) {
                File(folder.root, "slow.preferences_pb")
            },
        )
        try {
            runBlocking {
                scope.launch { settings.mode.first() }
                firstRead.await()
                val prefs = withContext(main) {
                    scope.launch(main, CoroutineStart.UNDISPATCHED) { settings.onboardingDone.first() }
                    // What the activity does as it's created: the thread does nothing else until this is there.
                    runBlocking { withTimeoutOrNull(5_000) { settings.readingPrefs.first() } }
                }
                assertEquals(ReadingPrefs(), prefs)
            }
        } finally {
            scope.cancel()
            main.close()
        }
    }

    @Test
    fun `of settings saved in the same instant, the last one stays`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val settings = DataStoreQuranSettings(
            PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "order.preferences_pb") },
        )
        try {
            runBlocking {
                repeat(100) { round ->
                    val (older, newer) = PlaybackSpeed.entries.let { it[round % it.size] to it[(round + 1) % it.size] }
                    listOf(older, newer).map { launch { settings.setPlaybackSpeed(it) } }.joinAll()
                    assertEquals(newer, settings.playbackSpeed.first())
                }
            }
        } finally {
            scope.cancel()
        }
    }

    /** Holds the store's first read for a while, and says when it has begun. */
    private class SlowFirstRead(private val begun: CompletableDeferred<Unit>) : DataMigration<Preferences> {
        override suspend fun shouldMigrate(currentData: Preferences): Boolean {
            begun.complete(Unit)
            delay(500)
            return false
        }

        override suspend fun migrate(currentData: Preferences): Preferences = currentData

        override suspend fun cleanUp() = Unit
    }
}

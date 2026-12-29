package dev.sadakat.qiraat

import android.Manifest
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toDrawable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.google.android.play.core.review.ReviewManagerFactory
import dagger.hilt.android.AndroidEntryPoint
import dev.sadakat.qiraat.car.ListeningLibrary
import dev.sadakat.qiraat.core.domain.model.AyahLink
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.ThemeMode
import dev.sadakat.qiraat.shared.app.AppOpening
import dev.sadakat.qiraat.shared.app.QiraatApp
import dev.sadakat.qiraat.shared.app.QiraatPlatform
import dev.sadakat.qiraat.shared.designsystem.CelestialPalette
import dev.sadakat.qiraat.shared.presentation.onboarding.isNight
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import javax.inject.Inject

/**
 * The phone's one activity: it hosts the shared app ([QiraatApp]) and does for it what only
 * Android can (sharing, asking for notifications), and paints the window the sky's colour the
 * settings choose, before the first frame and whenever they change.
 */
@AndroidEntryPoint
class MainActivity :
    ComponentActivity(),
    QiraatPlatform {

    // Notifications show playback controls and download progress; the app works without them.
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    @Inject
    lateinit var graph: AndroidQiraatGraph

    @Inject
    lateinit var library: ListeningLibrary

    /** What a widget or a link asked to open; kept until the app is there to open it. */
    private val openings = Channel<AppOpening>(Channel.CONFLATED)
    private val followedOpenings = openings.receiveAsFlow().onEach { waiting = false }

    /** Whether what [getIntent] asks for hasn't happened yet: on a new install it waits for the welcome. */
    private var waiting = false

    override val versionName: String = BuildConfig.VERSION_NAME

    /** A screen that is night whatever the theme is open. */
    private var barsForNight by mutableStateOf(false)

    override fun keepBarsForNight(on: Boolean) {
        barsForNight = on
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = graph.settings
        val prefs = runBlocking { settings.readingPrefs.first() }
        paintWindow(prefs.themeMode.isNight(isSystemNight()))

        // A new install is asked as it finishes onboarding, once it knows what the app is for.
        if (runBlocking { settings.onboardingDone.first() }) askForNotifications()

        // After the blocking reads above: what this starts reads the settings on this thread too.
        // Made anew (after a rotation, or from the recent apps), it was opened by its intent already.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        val stillWaiting = savedInstanceState?.getBoolean(STATE_WAITING) == true
        if (stillWaiting || (savedInstanceState == null && !fromHistory)) follow(intent)

        setContent {
            val current by settings.readingPrefs.collectAsStateWithLifecycle(null)
            val night = current?.themeMode?.isNight(isSystemInDarkTheme())
            // Until the settings arrive the window keeps what onCreate painted.
            DisposableEffect(night, barsForNight) {
                if (night != null) paintWindow(night || barsForNight)
                onDispose {}
            }
            QiraatApp(
                graph,
                platform = this,
                // Test tags double as resource ids, so the baseline profile's journey can find the screens.
                modifier = Modifier.semantics { testTagsAsResourceId = true },
                openings = followedOpenings,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Come back to by its icon, the app still owes what it was opened for before.
        if (asksForSomething(intent)) setIntent(intent)
        follow(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_WAITING, waiting)
    }

    private fun asksForSomething(intent: Intent): Boolean =
        intent.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH || openingOf(intent) != null

    /** Opens the place [intent] names, or plays what was asked of an assistant. */
    private fun follow(intent: Intent) {
        openingOf(intent)?.let {
            waiting = true
            openings.trySend(it)
        }
        if (intent.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
            waiting = true
            lifecycleScope.launch {
                // On a new install the welcome comes first, and then what was asked for.
                graph.settings.onboardingDone.first { it }
                val start = library.startOfSpoken(intent.getStringExtra(SearchManager.QUERY).orEmpty())
                graph.player.play(start.surah, start.ayah, start.mode)
                openings.trySend(AppOpening.Player)
            }
        }
    }

    override fun shareText(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, null))
    }

    /** The picture goes through a FileProvider from the cache (one file, replaced each time), the text beside it. */
    override fun shareImage(png: ByteArray, text: String) {
        val file = File(File(cacheDir, "shared").apply { mkdirs() }, "passage.png")
        file.writeBytes(png)
        val uri = FileProvider.getUriForFile(this, "$packageName.share", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, text)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(send, null))
    }

    /** Notifications show playback controls and download progress; asked once, from Android 13. */
    override fun askForNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /**
     * Google Play's own dialog over the app. Play decides whether it shows and doesn't say; without Play
     * (a sideloaded app, no Play Store) the request fails and nothing happens.
     */
    override fun askForRating() {
        val reviews = ReviewManagerFactory.create(this)
        reviews.requestReviewFlow().addOnSuccessListener(this) { review ->
            // Play answers over the network: by now the app may be away, or something recited (or loading) again.
            val inFront = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            val silent = graph.player.nowPlaying.value?.let { it.isPlaying || it.isBuffering } != true
            if (inFront && silent) reviews.launchReviewFlow(this, review)
        }
    }

    /** The window shows the sky's top until the first frame, and the bars' icons suit it. */
    private fun paintWindow(night: Boolean) {
        val palette = if (night) CelestialPalette.night else CelestialPalette.dawn
        window.setBackgroundDrawable(palette.sky.top.toArgb().toDrawable())
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { night },
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { night },
        )
    }

    private fun isSystemNight(): Boolean = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES

    companion object {
        private const val STATE_WAITING = "waiting"
        private const val EXTRA_OPEN = "dev.sadakat.qiraat.OPEN"
        private const val OPEN_HOME = "home"
        private const val OPEN_PLAYER = "player"
        private const val OPEN_PROGRESS = "progress"

        /** The intent that opens the app at [opening]. */
        fun opening(context: Context, opening: AppOpening): Intent {
            val place = when (opening) {
                AppOpening.Home -> OPEN_HOME
                AppOpening.Player -> OPEN_PLAYER
                AppOpening.Progress -> OPEN_PROGRESS
                is AppOpening.Reader -> "${opening.surah}:${opening.ayah}"
            }
            return Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN, place)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
        }

        /**
         * The inverse of [opening], or the ayah of a shared link; null for any other intent. The activity is
         * exported: anything may be in it.
         */
        internal fun openingOf(intent: Intent?): AppOpening? = when (val place = intent?.getStringExtra(EXTRA_OPEN)) {
            null -> intent?.dataString?.let(AyahLink::parse)?.let { AppOpening.Reader(it.surah, it.ayah) }

            OPEN_HOME -> AppOpening.Home

            OPEN_PLAYER -> AppOpening.Player

            OPEN_PROGRESS -> AppOpening.Progress

            else -> place.split(':').mapNotNull(String::toIntOrNull).takeIf { it.size == 2 }?.let { (surah, ayah) ->
                val exists = surah in 1..QuranMeta.SURAH_COUNT && ayah in 1..QuranMeta.ayahCount(surah)
                AppOpening.Reader(surah, ayah).takeIf { exists }
            }
        }
    }
}

/** For tests: the theme mode's sky colour at the top, as the window paints it. */
internal fun ThemeMode.windowColor(systemNight: Boolean): Int =
    (if (isNight(systemNight)) CelestialPalette.night else CelestialPalette.dawn).sky.top.toArgb()

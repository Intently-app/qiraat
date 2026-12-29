package dev.sadakat.qiraat.shared.app

import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.sadakat.qiraat.core.domain.player.PlaybackError
import dev.sadakat.qiraat.core.domain.stories.Story
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import dev.sadakat.qiraat.shared.designsystem.kit.Toast
import dev.sadakat.qiraat.shared.presentation.about.AboutScreen
import dev.sadakat.qiraat.shared.presentation.onboarding.OnboardingRoute
import dev.sadakat.qiraat.shared.presentation.onboarding.isNight
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.playback_error_failed
import dev.sadakat.qiraat.shared.resources.playback_error_network
import dev.sadakat.qiraat.shared.resources.playback_retry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.stringResource

/**
 * Qira'at, the same on every platform: onboarding on a new install, then the tabs, the reader,
 * the full player, Progress and About, in the Celestial theme the settings choose. Until the
 * settings are read nothing is drawn, so the first frame already has the right sky. [openings] are the
 * places the platform is asked to open, by a widget for one.
 */
@Composable
fun QiraatApp(
    graph: QiraatGraph,
    platform: QiraatPlatform,
    modifier: Modifier = Modifier,
    openings: Flow<AppOpening> = emptyFlow(),
) {
    val prefs by graph.settings.readingPrefs.collectAsStateWithLifecycle(null)
    val onboarded by graph.settings.onboardingDone.collectAsStateWithLifecycle(null)
    val loadedPrefs = prefs ?: return
    when (onboarded) {
        null -> Unit

        false -> OnboardingRoute(
            viewModel = graph.onboardingViewModel(),
            onDone = {},
            onFinishing = platform::askForNotifications,
            modifier = modifier,
        )

        true -> CelestialTheme(
            night = loadedPrefs.themeMode.isNight(isSystemInDarkTheme()),
            reduceMotion = loadedPrefs.reduceMotion,
            arabicScale = loadedPrefs.arabicTextSize.scale,
        ) {
            AppNavigation(graph, platform, openings, modifier)
        }
    }
}

@Composable
private fun AppNavigation(
    graph: QiraatGraph,
    platform: QiraatPlatform,
    openings: Flow<AppOpening>,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    // One player ViewModel for the whole app: the mini player, the full player and errors share it.
    val playerViewModel = graph.playerViewModel()
    val navigation = Navigation(
        openReader = { surah, ayah -> navController.navigate(ReaderRoute(surah, ayah)) { launchSingleTop = true } },
        turnReaderTo = { surah ->
            // The reader leaving the screen may ask once more.
            if (navController.currentDestination?.hasRoute<ReaderRoute>() == true) {
                navController.navigate(ReaderRoute(surah)) { popUpTo<ReaderRoute> { inclusive = true } }
            }
        },
        openReaderOver = { surah, ayah -> navController.navigate(ReaderRoute(surah, ayah)) },
        openPlayer = { navController.navigate(PlayerRoute) { launchSingleTop = true } },
        openProgress = { navController.navigate(ProgressRoute) { launchSingleTop = true } },
        openAbout = { navController.navigate(AboutRoute) { launchSingleTop = true } },
        openSaved = { navController.navigate(SavedRoute) { launchSingleTop = true } },
        openHifz = { navController.navigate(HifzRoute) { launchSingleTop = true } },
        openStory = { story -> navController.navigate(StoryRoute(story.name)) { launchSingleTop = true } },
        openHadith = { navController.navigate(HadithRoute) { launchSingleTop = true } },
        openHadithTopic = { topic -> navController.navigate(HadithTopicRoute(topic)) },
        openHadithReader = { id -> navController.navigate(HadithReaderRoute(id)) { launchSingleTop = true } },
        back = { navController.popBackStack() },
    )
    Box(modifier.fillMaxSize().testTag("app")) {
        NavHost(navController, startDestination = TabsRoute) {
            composable<TabsRoute> { TabsDestination(graph, platform, playerViewModel, navigation) }
            composable<ReaderRoute> { entry ->
                ReaderDestination(graph, platform, entry.toRoute(), playerViewModel, navigation)
            }
            composable<PlayerRoute>(
                enterTransition = { slideInVertically { it } },
                exitTransition = { slideOutVertically { it } },
                popEnterTransition = { slideInVertically { it } },
                popExitTransition = { slideOutVertically { it } },
            ) { PlayerDestination(playerViewModel, navigation, graph.speakers) }
            composable<ProgressRoute> { ProgressDestination(graph, platform, navigation) }
            composable<AboutRoute> {
                AboutScreen(platform.versionName, onBack = navigation.back, hasWatchApp = platform.hasWatchApp)
            }
            composable<SavedRoute> { SavedDestination(graph, navigation) }
            composable<HifzRoute> { HifzDestination(graph, navigation) }
            hadithDestinations(graph, platform, navigation)
            composable<StoryRoute> { entry ->
                StoryDestination(graph, platform, Story.valueOf(entry.toRoute<StoryRoute>().story), navigation)
            }
        }
        PlaybackErrors(playerViewModel)
    }
    RatingRequests(graph, platform)
    LaunchedEffect(navController, openings) { openings.collect(navController::open) }
}

/** Goes to [opening] from the tabs, whatever was open: back then leads there. */
private fun NavHostController.open(opening: AppOpening) {
    popBackStack<TabsRoute>(inclusive = false)
    when (opening) {
        AppOpening.Home -> Unit
        AppOpening.Player -> navigate(PlayerRoute)
        AppOpening.Progress -> navigate(ProgressRoute)
        is AppOpening.Reader -> navigate(ReaderRoute(opening.surah, opening.ayah))
    }
}

/** Watches for a finished surah while the app is on screen (see [RatingPrompt]). */
@Composable
private fun RatingRequests(graph: QiraatGraph, platform: QiraatPlatform) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(graph, platform, lifecycle) {
        val prompt = RatingPrompt(graph.player, graph.settings, graph::now, platform::askForRating)
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { prompt.watch() }
    }
}

/** A failed recitation, once, with a way to try again. */
@Composable
private fun PlaybackErrors(playerViewModel: dev.sadakat.qiraat.shared.presentation.player.PlayerViewModel) {
    val state by playerViewModel.uiState.collectAsStateWithLifecycle()
    val message = when (state.error) {
        PlaybackError.NETWORK -> stringResource(Res.string.playback_error_network)
        PlaybackError.FAILED -> stringResource(Res.string.playback_error_failed)
        null -> null
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Toast(
            message = message,
            onDismiss = playerViewModel::consumeError,
            action = stringResource(Res.string.playback_retry),
            onAction = playerViewModel::retry,
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(Celestial.spacing.lg),
        )
    }
}

package dev.sadakat.qiraat.shared.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import dev.sadakat.qiraat.core.domain.stories.Story
import dev.sadakat.qiraat.shared.designsystem.NightTheme
import dev.sadakat.qiraat.shared.presentation.stories.StoryActions
import dev.sadakat.qiraat.shared.presentation.stories.StoryScreen

/** The prophets' stories, where they are offered: elsewhere no link leads to them either. */
internal fun NavGraphBuilder.storyDestinations(graph: QiraatGraph, platform: QiraatPlatform, navigation: Navigation) {
    if (!graph.offersStories) return
    composable<StoryRoute> { entry ->
        StoryDestination(graph, platform, Story.valueOf(entry.toRoute<StoryRoute>().story), navigation)
    }
}

/** A prophet's story, over everything, in the night of its pictures. */
@Composable
private fun StoryDestination(graph: QiraatGraph, platform: QiraatPlatform, story: Story, navigation: Navigation) {
    val viewModel = graph.storyViewModel(story)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pointer by viewModel.pointer.collectAsStateWithLifecycle()
    val progress = viewModel.progress.collectAsStateWithLifecycle()
    DisposableEffect(platform) {
        platform.keepBarsForNight(true)
        onDispose { platform.keepBarsForNight(false) }
    }
    NightTheme {
        StoryScreen(
            state = state,
            pointer = pointer,
            progress = { progress.value },
            actions = StoryActions(
                onShown = viewModel::onShown,
                onHidden = viewModel::onHidden,
                onOpenScene = viewModel::openScene,
                onTouchPicture = viewModel::touchPicture,
                onTogglePlay = viewModel::togglePlay,
                onReadInContext = { navigation.openReader(it.surah, it.from) },
                onClose = navigation.back,
            ),
        )
    }
}

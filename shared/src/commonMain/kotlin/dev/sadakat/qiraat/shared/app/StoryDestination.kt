package dev.sadakat.qiraat.shared.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sadakat.qiraat.core.domain.stories.Story
import dev.sadakat.qiraat.shared.designsystem.NightTheme
import dev.sadakat.qiraat.shared.presentation.stories.StoryActions
import dev.sadakat.qiraat.shared.presentation.stories.StoryScreen

/** A prophet's story, over everything, in the night of its pictures. */
@Composable
internal fun StoryDestination(graph: QiraatGraph, platform: QiraatPlatform, story: Story, navigation: Navigation) {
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

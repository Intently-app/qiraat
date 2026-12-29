package dev.sadakat.qiraat.shared.app

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import dev.sadakat.qiraat.shared.presentation.hadith.HadithActions
import dev.sadakat.qiraat.shared.presentation.hadith.HadithReaderScreen
import dev.sadakat.qiraat.shared.presentation.hadith.HadithReaderViewModel
import dev.sadakat.qiraat.shared.presentation.hadith.HadithScreen
import dev.sadakat.qiraat.shared.presentation.hadith.HadithTopicScreen
import dev.sadakat.qiraat.shared.presentation.hadith.HadithTopicViewModel
import dev.sadakat.qiraat.shared.presentation.hadith.HadithViewModel

/** The hadith's screens, where the section is offered. */
internal fun NavGraphBuilder.hadithDestinations(graph: QiraatGraph, platform: QiraatPlatform, navigation: Navigation) {
    val library = graph.hadith ?: return
    val actions = HadithActions(
        onOpenTopic = { navigation.openHadithTopic(it.id) },
        onOpenHadith = navigation.openHadithReader,
        onShare = platform::shareText,
        onBack = navigation.back,
    )
    composable<HadithRoute> {
        val viewModel = viewModel { HadithViewModel(library, graph.settings, graph::today, graph.background) }
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        HadithScreen(state, actions.copy(onQueryChange = viewModel::search, onRetry = viewModel::retry))
    }
    composable<HadithTopicRoute> { entry ->
        val topic = entry.toRoute<HadithTopicRoute>().topic
        val viewModel = viewModel { HadithTopicViewModel(topic, library, graph.settings) }
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        HadithTopicScreen(state, actions.copy(onRetry = viewModel::retry))
    }
    composable<HadithReaderRoute> { entry ->
        val id = entry.toRoute<HadithReaderRoute>().id
        val viewModel = viewModel { HadithReaderViewModel(id, library, graph.settings) }
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        HadithReaderScreen(state, actions.copy(onRetry = viewModel::retry))
    }
}

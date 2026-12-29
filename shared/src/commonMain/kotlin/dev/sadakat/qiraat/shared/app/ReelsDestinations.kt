package dev.sadakat.qiraat.shared.app

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.sadakat.qiraat.core.domain.model.AyahLink
import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import dev.sadakat.qiraat.shared.presentation.reader.ayahShareText
import dev.sadakat.qiraat.shared.presentation.reels.CaptureOffScreen
import dev.sadakat.qiraat.shared.presentation.reels.PassageText
import dev.sadakat.qiraat.shared.presentation.reels.ReelsActions
import dev.sadakat.qiraat.shared.presentation.reels.ReelsScreen
import dev.sadakat.qiraat.shared.presentation.reels.SavedActions
import dev.sadakat.qiraat.shared.presentation.reels.SavedScreen
import dev.sadakat.qiraat.shared.presentation.reels.SavedViewModel
import dev.sadakat.qiraat.shared.presentation.reels.ShareCard
import dev.sadakat.qiraat.shared.presentation.reels.ayahRange
import dev.sadakat.qiraat.shared.presentation.reels.toPng
import dev.sadakat.qiraat.shared.presentation.translation.credit
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.reels_share_reference
import org.jetbrains.compose.resources.stringResource

/** The Reels tab: the feed, bound to its ViewModel; shares a passage as a picture. */
@Composable
internal fun ReelsTab(
    graph: QiraatGraph,
    platform: QiraatPlatform,
    navigation: Navigation,
    onDone: () -> Unit,
    contentPadding: PaddingValues,
) {
    val viewModel = graph.reelsViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pointer by viewModel.pointer.collectAsStateWithLifecycle()
    val progress = viewModel.progress.collectAsStateWithLifecycle()
    var sharing by remember { mutableStateOf<Pair<ReelPassage, PassageText>?>(null) }
    ReelsScreen(
        state = state,
        pointer = pointer,
        progress = { progress.value },
        actions = ReelsActions(
            onShown = viewModel::onShown,
            onHidden = viewModel::onHidden,
            onSettled = viewModel::onSettled,
            onTogglePlay = viewModel::togglePlay,
            onToggleSave = viewModel::toggleSave,
            onToggleLoop = viewModel::toggleLoop,
            onReadInContext = { navigation.openReader(it.surah, it.from) },
            onShare = { passage, text -> sharing = passage to text },
            onListenToSurah = { passage ->
                viewModel.listenToSurah(passage)
                navigation.openPlayer()
            },
            onDone = onDone,
        ),
        contentPadding = contentPadding,
    )
    sharing?.let { (passage, text) ->
        val reference = stringResource(
            Res.string.reels_share_reference,
            text.surah.nameEnglish,
            passage.surah,
            passage.ayahRange(),
        )
        val shareText = ayahShareText(
            arabic = text.ayahs.joinToString(" ") { it.arabic },
            translation = state.translation?.let { track ->
                text.ayahs.mapNotNull { it.translation(track) }.joinToString(" ")
            },
            credit = state.translation?.let(text.ayahs::credit),
            reference = "— $reference\n${AyahLink.of(text.surah, passage.from)}",
        )
        CaptureOffScreen(
            onCapture = { picture ->
                sharing = null
                platform.shareImage(picture.toPng(), shareText)
            },
        ) { ShareCard(passage, text, state.translation) }
    }
}

/** The passages saved from Reels. */
@Composable
internal fun SavedDestination(graph: QiraatGraph, navigation: Navigation) {
    val viewModel = viewModel { SavedViewModel(graph.savedPassages, graph.quranText) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SavedScreen(
        state = state,
        actions = SavedActions(
            onBack = navigation.back,
            onOpen = { navigation.openReader(it.surah, it.from) },
            onRemove = viewModel::remove,
        ),
    )
}

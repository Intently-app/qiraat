package dev.sadakat.qiraat.wear.presentation.revision

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import dev.sadakat.qiraat.core.designsystem.QiraatTheme
import dev.sadakat.qiraat.core.domain.hifz.HifzMark
import dev.sadakat.qiraat.wear.R
import dev.sadakat.qiraat.wear.presentation.ScreenHeader
import dev.sadakat.qiraat.wear.presentation.ScreenMessage
import dev.sadakat.qiraat.wear.presentation.theme.lowMarksRoom

@Composable
fun RevisionRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: RevisionViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    RevisionScreen(
        uiState = uiState,
        onShow = viewModel::show,
        onPlayPause = viewModel::playPause,
        onMark = viewModel::mark,
        onDone = onDone,
        modifier = modifier,
    )
}

/**
 * One ayah at a time: what it follows on from, to recite it from memory; then its words, to check and mark.
 * The edge button is always the way on.
 */
@Composable
fun RevisionScreen(
    uiState: RevisionUiState,
    onShow: () -> Unit,
    onPlayPause: () -> Unit,
    onMark: (HifzMark) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    firstItem: Int = 0,
) {
    val ayah = uiState.ayah
    // Each step opens at its top.
    key(uiState.number, uiState.shown) {
        val listState = rememberTransformingLazyColumnState(initialAnchorItemIndex = firstItem)
        ScreenScaffold(
            scrollState = listState,
            modifier = modifier,
            edgeButton = {
                when {
                    ayah == null -> Unit
                    uiState.shown -> Onward(R.string.revise_solid, { onMark(HifzMark.SOLID) }, listState)
                    else -> Onward(R.string.revise_show, onShow, listState)
                }
            },
        ) { contentPadding ->
            if (ayah == null) {
                if (uiState.loaded) {
                    Done(
                        uiState.newWaiting,
                        onDone,
                    )
                } else {
                    ScreenMessage(stringResource(R.string.loading))
                }
                return@ScreenScaffold
            }
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "title") {
                    ScreenHeader(stringResource(R.string.revise_title, ayah.ref.surah, ayah.ref.ayah))
                }
                item(key = "surah") { Words(ayah.surahName) }
                item(key = "step") {
                    Words(stringResource(R.string.revise_step, uiState.number, uiState.count), quiet = true)
                }
                if (uiState.shown) {
                    item(key = "arabic") {
                        Arabic(ayah.arabic, Modifier.padding(bottom = lowMarksRoom(QiraatTheme.arabic.watchBody)))
                    }
                    item(key = "play") {
                        Row(
                            stringResource(if (uiState.isPlaying) R.string.revise_pause else R.string.revise_play),
                            if (uiState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            onPlayPause,
                        )
                    }
                    item(key = "shaky") {
                        Row(stringResource(R.string.revise_shaky), Icons.Filled.Replay, { onMark(HifzMark.SHAKY) })
                    }
                } else {
                    item(key = "after") {
                        val cue = if (ayah.before == null) R.string.revise_from_start else R.string.revise_after
                        Words(stringResource(cue), quiet = true)
                    }
                    if (ayah.before != null) {
                        item(key = "before") { Arabic(ayah.before, color = QiraatTheme.colors.translationText) }
                    }
                }
            }
        }
    }
}

/** In the middle, where a round display is widest. */
@Composable
private fun Done(newWaiting: Boolean, onDone: () -> Unit) = Column(
    modifier = Modifier.fillMaxSize().padding(horizontal = QiraatTheme.spacing.lg),
    verticalArrangement = Arrangement.spacedBy(QiraatTheme.spacing.sm, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Words(stringResource(if (newWaiting) R.string.revise_done_new else R.string.revise_done))
    Button(onClick = onDone) { Text(stringResource(R.string.revise_done_action)) }
}

@Composable
private fun Onward(label: Int, onClick: () -> Unit, listState: TransformingLazyColumnState) {
    EdgeButton(
        onClick = onClick,
        // Chain crown input through the button into the list.
        modifier = Modifier.scrollable(
            listState,
            orientation = Orientation.Vertical,
            reverseDirection = true,
            overscrollEffect = rememberOverscrollEffect(),
        ),
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Words(text: String, quiet: Boolean = false) = Text(
    text = text,
    style = with(MaterialTheme.typography) { if (quiet) bodySmall else titleSmall },
    color = with(MaterialTheme.colorScheme) { if (quiet) onSurfaceVariant else onSurface },
    textAlign = TextAlign.Center,
    modifier = Modifier.fillMaxWidth().padding(horizontal = QiraatTheme.spacing.md),
)

/** Inset from the round edge, where its first lines would otherwise clip. */
@Composable
private fun Arabic(text: String, modifier: Modifier = Modifier, color: Color = QiraatTheme.colors.arabicText) = Text(
    text = text,
    style = QiraatTheme.arabic.watchBody,
    color = color,
    textAlign = TextAlign.Center,
    modifier = modifier.fillMaxWidth().padding(horizontal = QiraatTheme.spacing.xl),
)

@Composable
private fun TransformingLazyColumnItemScope.Row(label: String, icon: ImageVector, onClick: () -> Unit) {
    val transformationSpec = rememberTransformationSpec()
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier
            .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding)
            .fillMaxWidth()
            .transformedHeight(this, transformationSpec),
        transformation = SurfaceTransformation(transformationSpec),
        icon = { Icon(icon, contentDescription = null) },
    ) {
        Text(label)
    }
}

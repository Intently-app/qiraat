package dev.sadakat.qiraat.shared.presentation.reels

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialIcons
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.kit.GlyphButton
import dev.sadakat.qiraat.shared.presentation.components.ScreenHeader
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.progress_back
import dev.sadakat.qiraat.shared.resources.reels_reference
import dev.sadakat.qiraat.shared.resources.saved_empty
import dev.sadakat.qiraat.shared.resources.saved_open
import dev.sadakat.qiraat.shared.resources.saved_remove
import dev.sadakat.qiraat.shared.resources.saved_title
import org.jetbrains.compose.resources.stringResource

/** The passages saved from Reels, the most recent first; each opens in the reader. */
@Composable
fun SavedScreen(state: SavedUiState, actions: SavedActions, modifier: Modifier = Modifier) {
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    Box(modifier.fillMaxSize().testTag("saved")) {
        CelestialSky(Modifier.fillMaxSize(), glowCenter = Offset(0.85f, 0.05f))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = safe.calculateTopPadding() + Celestial.spacing.md,
                bottom = safe.calculateBottomPadding() + Celestial.spacing.xl,
                start = Celestial.spacing.gutter,
                end = Celestial.spacing.gutter,
            ),
            verticalArrangement = Arrangement.spacedBy(Celestial.spacing.md),
        ) {
            item(key = "header") {
                Column {
                    GlyphButton(
                        CelestialIcons.Back,
                        label = stringResource(Res.string.progress_back),
                        onClick = actions.onBack,
                    )
                    ScreenHeader(stringResource(Res.string.saved_title))
                }
            }
            val rows = state.rows
            if (rows != null && rows.isEmpty()) {
                item(key = "empty") {
                    BasicText(
                        stringResource(Res.string.saved_empty),
                        style = Celestial.type.body.copy(color = Celestial.colors.inkMuted),
                        modifier = Modifier.padding(top = Celestial.spacing.xl),
                    )
                }
            }
            items(rows.orEmpty(), key = { it.passage.id }) { row -> SavedRow(row, actions) }
        }
    }
}

@Composable
private fun SavedRow(row: SavedRowUi, actions: SavedActions) {
    val colors = Celestial.colors
    val openLabel = stringResource(Res.string.saved_open)
    GlassSurface(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = openLabel) { actions.onOpen(row.passage) }
            .testTag("saved_${row.passage.id}"),
    ) {
        Row(
            Modifier.padding(
                start = Celestial.spacing.gutter,
                top = Celestial.spacing.md,
                bottom = Celestial.spacing.md,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Eyebrow(
                    stringResource(
                        Res.string.reels_reference,
                        row.surahName,
                        row.passage.surah,
                        row.passage.ayahRange(),
                    ),
                )
                Spacer(Modifier.height(Celestial.spacing.sm))
                BasicText(
                    row.opening,
                    style = Celestial.quran.label.copy(color = colors.arabic, textAlign = TextAlign.Right),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            GlyphButton(
                CelestialIcons.BookmarkFilled,
                label = stringResource(Res.string.saved_remove),
                onClick = { actions.onRemove(row.passage) },
                tint = colors.accent,
            )
        }
    }
}

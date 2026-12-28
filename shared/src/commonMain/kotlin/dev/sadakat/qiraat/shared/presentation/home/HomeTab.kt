package dev.sadakat.qiraat.shared.presentation.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sadakat.qiraat.core.domain.stories.Story
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.arches.ArchesMotion
import dev.sadakat.qiraat.shared.designsystem.arches.VoiceArches
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.kit.OctagramBadge
import dev.sadakat.qiraat.shared.designsystem.kit.PlayButton
import dev.sadakat.qiraat.shared.designsystem.kit.ProgressLine
import dev.sadakat.qiraat.shared.presentation.components.countedText
import dev.sadakat.qiraat.shared.presentation.components.listenTime
import dev.sadakat.qiraat.shared.presentation.hadith.HadithCard
import dev.sadakat.qiraat.shared.presentation.hifz.HifzActions
import dev.sadakat.qiraat.shared.presentation.hifz.HifzCard
import dev.sadakat.qiraat.shared.presentation.hifz.HifzUiState
import dev.sadakat.qiraat.shared.presentation.khatm.KhatmActions
import dev.sadakat.qiraat.shared.presentation.khatm.KhatmCard
import dev.sadakat.qiraat.shared.presentation.khatm.KhatmUiState
import dev.sadakat.qiraat.shared.presentation.progress.ProgressRowUi
import dev.sadakat.qiraat.shared.presentation.progress.ProgressUiState
import dev.sadakat.qiraat.shared.presentation.stories.StoryCard
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.home_begin_text
import dev.sadakat.qiraat.shared.resources.home_begin_title
import dev.sadakat.qiraat.shared.resources.home_card_progress
import dev.sadakat.qiraat.shared.resources.home_continue_listening
import dev.sadakat.qiraat.shared.resources.home_now_playing
import dev.sadakat.qiraat.shared.resources.home_progress_heard
import dev.sadakat.qiraat.shared.resources.home_progress_line
import dev.sadakat.qiraat.shared.resources.home_progress_line_one
import dev.sadakat.qiraat.shared.resources.home_recently_heard
import dev.sadakat.qiraat.shared.resources.home_wordmark
import dev.sadakat.qiraat.shared.resources.home_wordmark_arabic
import dev.sadakat.qiraat.shared.resources.player_pause
import dev.sadakat.qiraat.shared.resources.player_play
import dev.sadakat.qiraat.shared.resources.progress_full_rounds
import dev.sadakat.qiraat.shared.resources.progress_full_rounds_one
import dev.sadakat.qiraat.shared.resources.progress_into_round
import dev.sadakat.qiraat.shared.resources.surah_fallback_name
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * Home: the voice arches glowing in the sky over the wordmark; then the one thing most often wanted,
 * to continue listening; today's share of a Khatm plan and today's ayahs to memorise, if there are such
 * plans; a prophet's story and the hadith, where they are offered; then the surahs heard lately, and a glance at
 * the whole Quran's progress.
 * As the page scrolls the arches drift up slower than the page and settle back, and the stars
 * move apart: the depth is in the motion.
 */
@Composable
fun HomeTab(
    home: HomeUiState,
    progress: ProgressUiState,
    playing: Boolean,
    actions: HomeTabActions,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    khatm: KhatmUiState = KhatmUiState(),
    hifz: HifzUiState = HifzUiState(),
    story: Story? = null,
    offersHadith: Boolean = false,
    listState: LazyListState = rememberLazyListState(),
) {
    val clock = Celestial.clock
    val scroll = { listState.scrollPixels() }
    Box(modifier.fillMaxSize()) {
        CelestialSky(Modifier.fillMaxSize(), scroll = scroll, glowCenter = Offset(0.5f, 0.2f))
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_list"),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding(),
            ),
        ) {
            item(key = "hero") {
                Box(Modifier.fillMaxWidth().height(HERO_HEIGHT.dp)) {
                    VoiceArches(
                        motion = {
                            ArchesMotion(
                                time = clock.seconds(),
                                energy = if (playing) PLAYING_ENERGY else IDLE_ENERGY,
                                tilt = (scroll() / TILT_DISTANCE_PX).coerceIn(0f, 1f),
                            )
                        },
                        colors = Celestial.colors.arches,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 28.dp)
                            // Parallax: the arches rise at half the page's pace.
                            .graphicsLayer { translationY = scroll().coerceAtMost(HERO_HEIGHT * density) * 0.5f },
                    )
                    Wordmark(Modifier.padding(horizontal = Celestial.spacing.gutter, vertical = Celestial.spacing.md))
                }
            }
            item(key = "continue") {
                val card = home.continueListening
                Box(Modifier.padding(horizontal = Celestial.spacing.gutter)) {
                    if (card != null) {
                        ContinueCard(card, actions)
                    } else {
                        BeginCard(onOpen = { actions.onOpenReader(1, 0) })
                    }
                }
            }
            if (khatm.hasPlan) khatm(khatm, actions.khatm)
            if (hifz.hasPlan) hifz(hifz, actions.hifz)
            if (story != null) {
                item(key = "story") {
                    StoryCard(
                        story,
                        onOpen = { actions.learn.onOpenStory(story) },
                        Modifier.padding(horizontal = Celestial.spacing.gutter).padding(top = Celestial.spacing.md),
                    )
                }
            }
            if (offersHadith) {
                item(key = "hadith") {
                    HadithCard(
                        actions.learn.onOpenHadith,
                        Modifier.padding(horizontal = Celestial.spacing.gutter).padding(top = Celestial.spacing.md),
                    )
                }
            }
            if (progress.rows.isNotEmpty()) {
                item(key = "recent_title") {
                    Eyebrow(
                        stringResource(Res.string.home_recently_heard),
                        Modifier.padding(
                            start = Celestial.spacing.gutter,
                            top = Celestial.spacing.xl,
                            bottom = Celestial.spacing.md,
                        ),
                    )
                }
                item(key = "recent") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = Celestial.spacing.gutter),
                        horizontalArrangement = Arrangement.spacedBy(Celestial.spacing.md),
                    ) {
                        items(progress.rows.take(RECENT_COUNT), key = { it.surah }) { row ->
                            RecentTile(row, onClick = { actions.onOpenReader(row.surah, 0) })
                        }
                    }
                }
                item(key = "glance") {
                    ProgressGlance(
                        progress,
                        onClick = actions.onOpenProgress,
                        modifier = Modifier.padding(
                            horizontal = Celestial.spacing.gutter,
                            vertical = Celestial.spacing.lg,
                        ),
                    )
                }
            }
            // Without a plan the offer to make one waits at the end, out of the way.
            if (!khatm.hasPlan) khatm(khatm, actions.khatm)
            if (!hifz.hasPlan) hifz(hifz, actions.hifz)
        }
    }
}

private fun LazyListScope.khatm(state: KhatmUiState, actions: KhatmActions) {
    if (state.isLoading) return
    item(key = "khatm") {
        KhatmCard(
            state,
            actions,
            Modifier.padding(horizontal = Celestial.spacing.gutter).padding(top = Celestial.spacing.md),
        )
    }
}

private fun LazyListScope.hifz(state: HifzUiState, actions: HifzActions) {
    if (state.isLoading) return
    item(key = "hifz") {
        HifzCard(
            state,
            actions,
            Modifier.padding(horizontal = Celestial.spacing.gutter).padding(top = Celestial.spacing.md),
        )
    }
}

private const val HERO_HEIGHT = 300
private const val TILT_DISTANCE_PX = 900f
private const val RECENT_COUNT = 8

/** Past the hero, items are counted as this tall: only the depth effects read it. */
private const val ITEM_ESTIMATE_PX = 1_000
private const val IDLE_ENERGY = 0.2f
private const val PLAYING_ENERGY = 0.55f

/** How far the list has scrolled, in pixels: exact within the first item, estimated after it. */
private fun LazyListState.scrollPixels(): Float = if (firstVisibleItemIndex ==
    0
) {
    firstVisibleItemScrollOffset.toFloat()
} else {
    (firstVisibleItemIndex * ITEM_ESTIMATE_PX + firstVisibleItemScrollOffset).toFloat()
}

@Composable
private fun Wordmark(modifier: Modifier = Modifier) {
    val colors = Celestial.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BasicText(
            stringResource(Res.string.home_wordmark),
            style = Celestial.type.headline.copy(color = colors.ink, fontSize = 24.sp),
        )
        Spacer(Modifier.weight(1f))
        BasicText(
            stringResource(Res.string.home_wordmark_arabic),
            style = Celestial.quran.label.copy(color = colors.accent),
        )
    }
}

@Composable
private fun ContinueCard(card: ContinueListeningUi, actions: HomeTabActions) {
    val colors = Celestial.colors
    GlassSurface(
        Modifier
            .fillMaxWidth()
            .clickable { actions.onOpenReader(card.surah, card.ayah) }
            .testTag("continue_card"),
    ) {
        Column(Modifier.padding(Celestial.spacing.gutter)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(
                    stringResource(
                        if (card.isCurrent) Res.string.home_now_playing else Res.string.home_continue_listening,
                    ),
                )
                Spacer(Modifier.weight(1f))
                BasicText(
                    stringResource(Res.string.home_card_progress, card.ayah, card.ayahCount),
                    style = Celestial.type.caption.copy(color = colors.inkMuted),
                )
            }
            Spacer(Modifier.height(Celestial.spacing.md))
            Row(verticalAlignment = Alignment.Bottom) {
                BasicText(
                    card.surahName,
                    style = Celestial.type.display.copy(color = colors.ink),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                BasicText(card.surahNameArabic, style = Celestial.quran.title.copy(color = colors.arabic))
            }
            Spacer(Modifier.height(Celestial.spacing.lg))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProgressLine(card.progress, Modifier.weight(1f).height(4.dp))
                Spacer(Modifier.width(Celestial.spacing.lg))
                PlayButton(
                    playing = card.isPlaying,
                    label = stringResource(if (card.isPlaying) Res.string.player_pause else Res.string.player_play),
                    onClick = actions.onContinuePlayPause,
                )
            }
        }
    }
}

/** Before anything has played: where to begin. */
@Composable
private fun BeginCard(onOpen: () -> Unit) {
    val colors = Celestial.colors
    GlassSurface(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.padding(Celestial.spacing.gutter), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                BasicText(
                    stringResource(Res.string.home_begin_title),
                    style = Celestial.type.headline.copy(color = colors.ink),
                )
                BasicText(
                    stringResource(Res.string.home_begin_text),
                    style = Celestial.type.body.copy(color = colors.inkMuted),
                )
            }
            Spacer(Modifier.width(Celestial.spacing.md))
            PlayButton(playing = false, label = stringResource(Res.string.home_begin_title), onClick = onOpen)
        }
    }
}

@Composable
private fun RecentTile(row: ProgressRowUi, onClick: () -> Unit) {
    val colors = Celestial.colors
    GlassSurface(Modifier.width(148.dp).clickable(onClick = onClick), radius = Celestial.shapes.tile) {
        Column(Modifier.padding(Celestial.spacing.lg)) {
            OctagramBadge(row.surah, size = 40.dp, progress = row.nextRoundProgress.takeIf { row.rounds == 0 })
            Spacer(Modifier.height(Celestial.spacing.md))
            BasicText(
                row.nameEnglish ?: stringResource(Res.string.surah_fallback_name, row.surah),
                style = Celestial.type.title.copy(color = colors.ink),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                if (row.rounds > 0) {
                    countedText(
                        row.rounds,
                        Res.string.progress_full_rounds_one,
                        Res.string.progress_full_rounds,
                        row.rounds,
                    )
                } else {
                    stringResource(Res.string.progress_into_round, (row.nextRoundProgress * 100).roundToInt(), 1)
                },
                style = Celestial.type.caption.copy(color = colors.inkMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProgressGlance(progress: ProgressUiState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = Celestial.colors
    GlassSurface(modifier.fillMaxWidth().clickable(onClick = onClick), radius = Celestial.shapes.tile) {
        Row(Modifier.padding(Celestial.spacing.lg), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(52.dp)
                    .drawBehind {
                        val stroke = 4.dp.toPx()
                        val arc = Size(size.width - stroke, size.height - stroke)
                        val topLeft = Offset(stroke / 2, stroke / 2)
                        drawArc(
                            colors.track,
                            0f,
                            360f,
                            false,
                            topLeft,
                            arc,
                            style = Stroke(stroke),
                        )
                        drawArc(
                            colors.accent,
                            -90f,
                            360f * progress.coverage,
                            false,
                            topLeft,
                            arc,
                            style = Stroke(stroke, cap = StrokeCap.Round),
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    "${(progress.coverage * 100).roundToInt()}%",
                    style = Celestial.type.label.copy(color = colors.ink, textAlign = TextAlign.Center),
                )
            }
            Spacer(Modifier.width(Celestial.spacing.lg))
            Column(Modifier.weight(1f)) {
                BasicText(
                    stringResource(Res.string.home_progress_heard),
                    style = Celestial.type.title.copy(color = colors.ink),
                )
                BasicText(
                    countedText(
                        progress.rows.size,
                        Res.string.home_progress_line_one,
                        Res.string.home_progress_line,
                        listenTime(progress.listenedMs),
                        progress.rows.size,
                    ),
                    style = Celestial.type.caption.copy(color = colors.inkMuted),
                )
            }
        }
    }
}

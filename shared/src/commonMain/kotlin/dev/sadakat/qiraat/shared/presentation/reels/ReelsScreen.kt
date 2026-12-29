package dev.sadakat.qiraat.shared.presentation.reels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import dev.sadakat.qiraat.core.domain.model.Ayah
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.arches.ArchesMotion
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialIcons
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.kit.Glyph
import dev.sadakat.qiraat.shared.designsystem.kit.GlyphButton
import dev.sadakat.qiraat.shared.designsystem.kit.PrimaryButton
import dev.sadakat.qiraat.shared.designsystem.kit.ProgressLine
import dev.sadakat.qiraat.shared.designsystem.kit.QuietButton
import dev.sadakat.qiraat.shared.presentation.components.ArchesBehindText
import dev.sadakat.qiraat.shared.presentation.components.ArchesStrength
import dev.sadakat.qiraat.shared.presentation.components.InViewWhile
import dev.sadakat.qiraat.shared.presentation.components.RecitedArabicText
import dev.sadakat.qiraat.shared.presentation.components.WordByWordText
import dev.sadakat.qiraat.shared.presentation.components.keepsInViewItself
import dev.sadakat.qiraat.shared.presentation.components.lowMarksRoom
import dev.sadakat.qiraat.shared.presentation.components.rememberClearOf
import dev.sadakat.qiraat.shared.presentation.components.rememberFollowedText
import dev.sadakat.qiraat.shared.presentation.components.rememberWordPulse
import dev.sadakat.qiraat.shared.presentation.translation.TranslationCredit
import dev.sadakat.qiraat.shared.presentation.translation.forTranslation
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.reels_context
import dev.sadakat.qiraat.shared.resources.reels_context_description
import dev.sadakat.qiraat.shared.resources.reels_hint
import dev.sadakat.qiraat.shared.resources.reels_juz
import dev.sadakat.qiraat.shared.resources.reels_loading
import dev.sadakat.qiraat.shared.resources.reels_loop_off
import dev.sadakat.qiraat.shared.resources.reels_loop_on
import dev.sadakat.qiraat.shared.resources.reels_next
import dev.sadakat.qiraat.shared.resources.reels_pause
import dev.sadakat.qiraat.shared.resources.reels_pause_body
import dev.sadakat.qiraat.shared.resources.reels_pause_continue
import dev.sadakat.qiraat.shared.resources.reels_pause_done
import dev.sadakat.qiraat.shared.resources.reels_pause_title
import dev.sadakat.qiraat.shared.resources.reels_play
import dev.sadakat.qiraat.shared.resources.reels_previous
import dev.sadakat.qiraat.shared.resources.reels_reference
import dev.sadakat.qiraat.shared.resources.reels_save
import dev.sadakat.qiraat.shared.resources.reels_saved
import dev.sadakat.qiraat.shared.resources.reels_share
import dev.sadakat.qiraat.shared.resources.reels_surah
import dev.sadakat.qiraat.shared.resources.reels_surah_description
import dev.sadakat.qiraat.shared.resources.reels_up_next
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** How long the feed rests after a passage ends before it moves on. */
internal const val REST_BEFORE_NEXT_MS = 1_500

/**
 * Reels: one complete passage per screen, swiped vertically, each recited as it comes to rest with
 * the word pointer on its Arabic. Calm on purpose: no counts, no music, the text never moves for
 * show, and every passage says where it is in the Quran and offers to read it in context.
 *
 * The feed starts playing only when a page has settled (never mid-swipe), moves on by itself a
 * moment after a passage ends (unless Loop is on), and offers a pause every ten passages.
 */
@Composable
fun ReelsScreen(
    state: ReelsUiState,
    pointer: WordPointer,
    progress: () -> Float,
    actions: ReelsActions,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    LifecycleStartEffect(Unit) {
        actions.onShown()
        onStopOrDispose { actions.onHidden() }
    }
    Box(modifier.fillMaxSize().testTag("reels")) {
        CelestialSky(Modifier.fillMaxSize(), glowCenter = Offset(0.5f, 0.55f))
        if (state.pages.isEmpty()) return@Box
        val pager = rememberPagerState(initialPage = state.current) { state.pages.size }
        val haptics = LocalHapticFeedback.current
        LaunchedEffect(pager) {
            snapshotFlow { pager.settledPage }.distinctUntilChanged().collect { page ->
                if (page != state.current) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                actions.onSettled(page)
            }
        }
        AdvanceWhenEnded(state, pager)
        VerticalPager(
            state = pager,
            beyondViewportPageCount = 1,
            key = { it },
            modifier = Modifier.fillMaxSize(),
        ) { index ->
            when (val page = state.pages[index]) {
                is ReelPage.Passage -> PassagePage(
                    page = page,
                    state = state,
                    isCurrent = index == state.current,
                    pointer = if (index == state.current) pointer else WordPointer.Off,
                    progress = progress,
                    actions = actions,
                    pager = pager,
                    contentPadding = contentPadding,
                )

                is ReelPage.Pause -> PausePage(page, pager, actions, contentPadding)
            }
        }
        AnimatedVisibility(
            visible = state.showHint && state.current == 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = contentPadding.calculateBottomPadding() + Celestial.spacing.xl),
        ) {
            GlassSurface(radius = Celestial.shapes.control) {
                BasicText(
                    stringResource(Res.string.reels_hint),
                    style = Celestial.type.label.copy(color = Celestial.colors.ink),
                    modifier = Modifier.padding(horizontal = Celestial.spacing.lg, vertical = Celestial.spacing.sm),
                )
            }
        }
    }
}

/** A moment after the current passage ends, glide to the next page (unless Loop is on). */
@Composable
private fun AdvanceWhenEnded(state: ReelsUiState, pager: PagerState) {
    val ended = state.playback?.ended == true
    LaunchedEffect(ended, state.current, state.loop) {
        if (ended && !state.loop && state.current + 1 < pager.pageCount) {
            delay(REST_BEFORE_NEXT_MS.toLong())
            pager.animateScrollToPage(state.current + 1)
        }
    }
}

@Composable
@Suppress("LongParameterList") // A page of the feed: its passage, the feed's state and the pager.
private fun PassagePage(
    page: ReelPage.Passage,
    state: ReelsUiState,
    isCurrent: Boolean,
    pointer: WordPointer,
    progress: () -> Float,
    actions: ReelsActions,
    pager: PagerState,
    contentPadding: PaddingValues,
) {
    val passage = page.passage
    val text = page.text
    val playback = state.playback.takeIf { isCurrent }
    val scope = rememberCoroutineScope()
    val clock = Celestial.clock
    val pulse = rememberWordPulse(pointer)
    val saved = state.isSaved(passage)
    val playLabel = stringResource(if (playback?.isPlaying == true) Res.string.reels_pause else Res.string.reels_play)
    val nextLabel = stringResource(Res.string.reels_next)
    val previousLabel = stringResource(Res.string.reels_previous)
    val saveLabel = stringResource(if (saved) Res.string.reels_saved else Res.string.reels_save)
    Box(
        Modifier
            .fillMaxSize()
            .testTag("reel_${passage.id}")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = playLabel,
                onClick = actions.onTogglePlay,
            )
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(nextLabel) {
                        scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                        true
                    },
                    CustomAccessibilityAction(previousLabel) {
                        scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) }
                        true
                    },
                    CustomAccessibilityAction(saveLabel) {
                        actions.onToggleSave(passage)
                        true
                    },
                )
            },
    ) {
        ArchesBehindText(
            motion = {
                ArchesMotion(
                    time = clock.seconds(),
                    energy = if (playback?.isPlaying ==
                        true
                    ) {
                        pulse.value
                    } else {
                        0f
                    },
                )
            },
            strength = if (state.wordByWord) ArchesStrength.BEHIND_MEANINGS else ArchesStrength.BEHIND_INK,
            modifier = Modifier.align(Alignment.Center).size(420.dp),
        )
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = contentPadding.calculateTopPadding() + Celestial.spacing.lg)
                .padding(bottom = contentPadding.calculateBottomPadding() + Celestial.spacing.md),
        ) {
            Header(passage, text, state.loop, actions.onToggleLoop)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (text == null) {
                    BasicText(
                        stringResource(Res.string.reels_loading),
                        style = Celestial.type.body.copy(color = Celestial.colors.ink),
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    Lyrics(text, state, playback?.ayah, pointer, Modifier.padding(end = RAIL_WIDTH))
                }
                ActionRail(
                    passage = passage,
                    text = text,
                    saved = saved,
                    actions = actions,
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
            }
            Footer(passage, playback, progress, state.loop)
        }
        PlayState(playback, Modifier.align(Alignment.Center))
    }
}

/** Where the passage is: the surah and ayahs, its Arabic name and juz; Loop on the right. */
@Composable
private fun Header(passage: ReelPassage, text: PassageText?, loop: Boolean, onToggleLoop: () -> Unit) {
    val colors = Celestial.colors
    Row(
        Modifier.fillMaxWidth().padding(start = Celestial.spacing.gutter, end = Celestial.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Eyebrow(
                stringResource(
                    Res.string.reels_reference,
                    text?.surah?.nameEnglish ?: passage.surah.toString(),
                    passage.surah,
                    passage.ayahRange(),
                ),
            )
            Spacer(Modifier.height(Celestial.spacing.xs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                text?.surah?.let {
                    BasicText(it.nameArabic, style = Celestial.quran.label.copy(color = colors.ink))
                    Spacer(Modifier.width(Celestial.spacing.sm))
                }
                BasicText(
                    stringResource(Res.string.reels_juz, QuranMeta.juzOf(passage.surah, passage.from)),
                    style = Celestial.type.caption.copy(color = colors.inkMuted),
                )
            }
        }
        GlyphButton(
            icon = CelestialIcons.Loop,
            label = stringResource(if (loop) Res.string.reels_loop_on else Res.string.reels_loop_off),
            onClick = onToggleLoop,
            tint = if (loop) colors.accent else colors.inkMuted,
            modifier = Modifier.testTag("reels_loop"),
        )
    }
}

/**
 * The passage's ayahs, lyrics-style: the one being recited in full voice with the word pointer and
 * its translation, the others quieter. Before playback starts every ayah reads at full voice.
 *
 * The column scrolls itself to where the reciting ayah begins, and on within a tall one, so that the line being
 * recited and then its meaning stay in sight. What asks for that is heard in here only: the pager would push the feed
 * off its page. It takes no drags: every vertical swipe moves the feed.
 */
@Composable
private fun Lyrics(
    text: PassageText,
    state: ReelsUiState,
    recitingAyah: Int?,
    pointer: WordPointer,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val long = text.ayahs.sumOf { it.arabic.length } > LONG_PASSAGE_CHARS
    val style = if (long) Celestial.quran.title else Celestial.quran.display
    val tops = remember(text) { mutableStateMapOf<Int, Int>() }
    // What is recited or read aloud of the reciting ayah.
    var voiced by remember(text, recitingAyah) { mutableStateOf<Rect?>(null) }
    val clear = rememberClearOf(style, linesAhead = 1)
    val reduceMotion = Celestial.reduceMotion
    val lead = with(LocalDensity.current) { Celestial.spacing.xl.roundToPx() }
    LaunchedEffect(recitingAyah, tops[recitingAyah], voiced, scroll.viewportSize, scroll.maxValue) {
        val top = recitingAyah?.let { tops[it] } ?: return@LaunchedEffect
        val target = clear.scrollFor((top - lead).coerceAtLeast(0), voiced, scroll.viewportSize)
            .coerceAtMost(scroll.maxValue)
        if (reduceMotion) scroll.scrollTo(target) else scroll.animateScrollTo(target)
    }
    // Follows the recitation by itself; a swipe always belongs to the feed, never to the text.
    val followed = rememberFollowedText(scroll, byHand = false)
    Column(
        modifier
            .fillMaxSize()
            .then(followed.scrolling)
            .keepsInViewItself { voiced = it }
            .padding(horizontal = Celestial.spacing.gutter, vertical = Celestial.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Celestial.spacing.xl, Alignment.CenterVertically),
    ) {
        text.ayahs.forEach { ayah ->
            AyahLines(
                ayah = ayah,
                meanings = text.meanings[ayah.number].orEmpty().takeIf { state.wordByWord },
                translation = state.translation?.let(ayah::translation),
                pointer = if (recitingAyah == ayah.number) pointer else WordPointer.Off,
                lit = recitingAyah == null || recitingAyah == ayah.number,
                style = style,
                topEdge = followed.topEdge,
                modifier = Modifier.onPlaced { tops[ayah.number] = it.positionInParent().y.toInt() },
            )
        }
    }
}

@Composable
@Suppress("LongParameterList") // One ayah's lines, how lit they are, its style, and where they leave.
private fun AyahLines(
    ayah: Ayah,
    meanings: List<String>?,
    translation: String?,
    pointer: WordPointer,
    lit: Boolean,
    style: TextStyle,
    topEdge: () -> Float,
    modifier: Modifier = Modifier,
) {
    val colors = Celestial.colors
    Column(
        modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (lit) 1f else colors.arabicUpcoming.alpha }
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (meanings != null && meanings.isNotEmpty()) {
            WordByWordText(
                text = ayah.arabic,
                meanings = meanings,
                pointer = pointer,
                style = Celestial.quran.title,
                modifier = Modifier.fillMaxWidth(),
                centred = true,
                keepCurrentLineInView = true,
                topEdge = topEdge,
            )
        } else {
            RecitedArabicText(
                text = ayah.arabic,
                pointer = pointer,
                style = style,
                textAlign = TextAlign.Center,
                keepCurrentLineInView = true,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = ayah.arabic },
                topEdge = topEdge,
            )
            val given = if (translation == null) Celestial.spacing.xl else 0.dp
            Spacer(Modifier.height(lowMarksRoom(style, given)))
        }
        if (translation != null) {
            if (!meanings.isNullOrEmpty()) Spacer(Modifier.height(Celestial.spacing.sm))
            InViewWhile(read = pointer == WordPointer.Translating) { inView ->
                BasicText(
                    translation,
                    style = Celestial.type.body.forTranslation(ayah.chosen?.source)
                        .copy(color = colors.ink, textAlign = TextAlign.Center),
                    modifier = inView,
                )
            }
            TranslationCredit(ayah.chosen?.source, textAlign = TextAlign.Center)
        }
    }
}

/** Save, read in context, share, and listen to the surah: one column in the thumb's reach. */
@Composable
private fun ActionRail(
    passage: ReelPassage,
    text: PassageText?,
    saved: Boolean,
    actions: ReelsActions,
    modifier: Modifier = Modifier,
) {
    val colors = Celestial.colors
    Column(
        modifier.width(RAIL_WIDTH).padding(bottom = Celestial.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Celestial.spacing.sm),
    ) {
        RailButton(
            icon = if (saved) CelestialIcons.BookmarkFilled else CelestialIcons.Bookmark,
            label = stringResource(if (saved) Res.string.reels_saved else Res.string.reels_save),
            description = stringResource(if (saved) Res.string.reels_saved else Res.string.reels_save),
            tint = if (saved) colors.accent else colors.ink,
            tag = "reels_save",
        ) { actions.onToggleSave(passage) }
        RailButton(
            icon = CelestialIcons.Quran,
            label = stringResource(Res.string.reels_context),
            description = stringResource(Res.string.reels_context_description),
            tag = "reels_context",
        ) { actions.onReadInContext(passage) }
        if (text != null) {
            RailButton(
                icon = CelestialIcons.Share,
                label = stringResource(Res.string.reels_share),
                description = stringResource(Res.string.reels_share),
                tag = "reels_share",
            ) { actions.onShare(passage, text) }
        }
        RailButton(
            icon = CelestialIcons.Listen,
            label = stringResource(Res.string.reels_surah),
            description = stringResource(Res.string.reels_surah_description),
            tag = "reels_surah",
        ) { actions.onListenToSurah(passage) }
    }
}

@Composable
@Suppress("LongParameterList") // A labelled icon button: icon, label, what it says aloud, tint, tag, action.
private fun RailButton(
    icon: ImageVector,
    label: String,
    description: String,
    tag: String,
    tint: Color = Celestial.colors.ink,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        GlassSurface(Modifier.clip(CircleShape), radius = Celestial.shapes.touchTarget / 2) {
            GlyphButton(icon, description, onClick, tint = tint, modifier = Modifier.testTag(tag))
        }
        BasicText(label, style = Celestial.type.caption.copy(color = Celestial.colors.inkMuted))
    }
}

/** How far through the passage, the ayah dots, and, once it ends, the rest before the next. */
@Composable
private fun Footer(passage: ReelPassage, playback: ReelPlayback?, progress: () -> Float, loop: Boolean) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Celestial.spacing.gutter)) {
        if (playback?.ended == true && !loop) {
            UpNext()
        } else {
            ProgressLine(
                fraction = if (playback == null) 0f else progress(),
                modifier = Modifier.fillMaxWidth().height(3.dp),
            )
        }
        Spacer(Modifier.height(Celestial.spacing.sm))
        AyahDots(passage, playback?.ayah)
    }
}

/** "Next passage", with a line filling over the rest before the feed moves on. */
@Composable
private fun UpNext() {
    val fill = remember { Animatable(0f) }
    val reduceMotion = Celestial.reduceMotion
    LaunchedEffect(Unit) {
        if (reduceMotion) fill.snapTo(1f) else fill.animateTo(1f, tween(REST_BEFORE_NEXT_MS, easing = LinearEasing))
    }
    Column {
        ProgressLine(fraction = fill.value, modifier = Modifier.fillMaxWidth().height(3.dp))
        Spacer(Modifier.height(Celestial.spacing.xs))
        Eyebrow(stringResource(Res.string.reels_up_next))
    }
}

/** One dot per ayah of the passage, the reciting one longer and gold. */
@Composable
private fun AyahDots(passage: ReelPassage, reciting: Int?) {
    if (passage.ayahCount < 2) return
    val colors = Celestial.colors
    Row(horizontalArrangement = Arrangement.spacedBy(Celestial.spacing.xs)) {
        for (ayah in passage.from..passage.to) {
            val current = ayah == reciting
            Box(
                Modifier
                    .size(width = if (current) 14.dp else 6.dp, height = 6.dp)
                    .background(if (current) colors.accent else colors.mark, CircleShape),
            )
        }
    }
}

/** A paused passage shows a quiet play glyph in the middle, so a tap's effect is plain. */
@Composable
private fun PlayState(playback: ReelPlayback?, modifier: Modifier = Modifier) {
    val paused = playback != null && !playback.isPlaying && !playback.isBuffering && !playback.ended
    AnimatedVisibility(paused, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        GlassSurface(Modifier.clip(CircleShape), radius = PLAY_STATE_SIZE / 2) {
            Box(Modifier.size(PLAY_STATE_SIZE), contentAlignment = Alignment.Center) {
                Glyph(CelestialIcons.Play, tint = Celestial.colors.ink, size = 32.dp)
            }
        }
    }
}

/** Every ten passages: a pause, with the choice to stop or carry on. */
@Composable
private fun PausePage(page: ReelPage.Pause, pager: PagerState, actions: ReelsActions, contentPadding: PaddingValues) {
    val scope = rememberCoroutineScope()
    val colors = Celestial.colors
    Box(
        Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(Celestial.spacing.gutter)
            .testTag("reels_pause"),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(Modifier.fillMaxWidth(), radius = Celestial.shapes.card) {
            Column(
                Modifier.padding(Celestial.spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Celestial.spacing.md),
            ) {
                BasicText(
                    stringResource(Res.string.reels_pause_title, page.reflected),
                    style = Celestial.type.headline.copy(color = colors.ink, textAlign = TextAlign.Center),
                )
                BasicText(
                    stringResource(Res.string.reels_pause_body),
                    style = Celestial.type.body.copy(color = colors.inkMuted, textAlign = TextAlign.Center),
                )
                Spacer(Modifier.height(Celestial.spacing.sm))
                PrimaryButton(
                    stringResource(Res.string.reels_pause_continue),
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                    modifier = Modifier.fillMaxWidth().testTag("reels_continue"),
                )
                QuietButton(
                    stringResource(Res.string.reels_pause_done),
                    onClick = actions.onDone,
                    modifier = Modifier.testTag("reels_done"),
                )
            }
        }
    }
}

/** "255" or "255–257". */
internal fun ReelPassage.ayahRange(): String = if (from == to) "$from" else "$from–$to"

private val RAIL_WIDTH = 72.dp
private val PLAY_STATE_SIZE = 72.dp

/** Past this much Arabic a passage reads in the smaller Quran style, so an ayah fits a small phone. */
private const val LONG_PASSAGE_CHARS = 220

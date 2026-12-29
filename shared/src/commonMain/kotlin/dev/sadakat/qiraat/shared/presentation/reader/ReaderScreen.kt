package dev.sadakat.qiraat.shared.presentation.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.model.Ayah
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Revelation
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.repository.SurahDownloadState
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialIcons
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.kit.Glyph
import dev.sadakat.qiraat.shared.designsystem.kit.GlyphButton
import dev.sadakat.qiraat.shared.designsystem.kit.OctagramBadge
import dev.sadakat.qiraat.shared.designsystem.kit.PillTabs
import dev.sadakat.qiraat.shared.designsystem.kit.PlayButton
import dev.sadakat.qiraat.shared.designsystem.motionSpec
import dev.sadakat.qiraat.shared.presentation.components.CenteredMessage
import dev.sadakat.qiraat.shared.presentation.components.ClearOf
import dev.sadakat.qiraat.shared.presentation.components.InViewWhile
import dev.sadakat.qiraat.shared.presentation.components.RecitedArabicText
import dev.sadakat.qiraat.shared.presentation.components.WordByWordText
import dev.sadakat.qiraat.shared.presentation.components.WordTaps
import dev.sadakat.qiraat.shared.presentation.components.keepsInViewItself
import dev.sadakat.qiraat.shared.presentation.components.lowMarksRoom
import dev.sadakat.qiraat.shared.presentation.components.lowNameRoom
import dev.sadakat.qiraat.shared.presentation.components.rememberClearOf
import dev.sadakat.qiraat.shared.presentation.translation.TranslationCredit
import dev.sadakat.qiraat.shared.presentation.translation.credit
import dev.sadakat.qiraat.shared.presentation.translation.forTranslation
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.ayah_cd_number
import dev.sadakat.qiraat.shared.resources.ayah_heard_short
import dev.sadakat.qiraat.shared.resources.cd_more_options
import dev.sadakat.qiraat.shared.resources.downloading_percent
import dev.sadakat.qiraat.shared.resources.jump_to_reciting_ayah
import dev.sadakat.qiraat.shared.resources.load_error
import dev.sadakat.qiraat.shared.resources.load_retry
import dev.sadakat.qiraat.shared.resources.mode_arabic
import dev.sadakat.qiraat.shared.resources.mode_bangla
import dev.sadakat.qiraat.shared.resources.mode_english
import dev.sadakat.qiraat.shared.resources.play_surah
import dev.sadakat.qiraat.shared.resources.quran_meccan
import dev.sadakat.qiraat.shared.resources.quran_medinan
import dev.sadakat.qiraat.shared.resources.quran_surah_subtitle
import dev.sadakat.qiraat.shared.resources.reader_back
import dev.sadakat.qiraat.shared.resources.reader_basmala
import dev.sadakat.qiraat.shared.resources.reader_heard_ayahs
import dev.sadakat.qiraat.shared.resources.reader_heard_rounds_next
import dev.sadakat.qiraat.shared.resources.reader_offline_download
import dev.sadakat.qiraat.shared.resources.reader_offline_downloaded
import dev.sadakat.qiraat.shared.resources.reader_offline_failed
import dev.sadakat.qiraat.shared.resources.reader_offline_progress
import dev.sadakat.qiraat.shared.resources.reader_quick_settings
import dev.sadakat.qiraat.shared.resources.reciting_ayah_state
import dev.sadakat.qiraat.shared.resources.reciting_next_surah
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** The header is the list's first item; ayah N is item N. */
private const val HEADER_COUNT = 1

/**
 * A surah to read and listen to. Reading, it is a calm column of ayahs on the sky, each with its
 * meaning; tap one to play from it, press and hold for its actions. While the surah plays it turns
 * to lyrics: the reciting ayah glides onto a line in the upper third, lit, with the gold word
 * pointer, and the ayahs around it fade back. Scrolling away pauses that, and a chip brings it back.
 *
 * [bottomPadding] keeps the last ayah clear of what floats at the bottom (the mini player).
 */
@Composable
fun ReaderScreen(
    state: SurahReaderUiState,
    pointer: WordPointer,
    actions: ReaderActions,
    modifier: Modifier = Modifier,
    bottomPadding: androidx.compose.ui.unit.Dp = 0.dp,
    listState: LazyListState = rememberLazyListState(),
    /** Whether the page may turn by itself now; not under an open sheet. */
    mayTurn: Boolean = true,
) {
    val playing = state.playingAyah
    val clear = rememberClearOf(Celestial.quran.body, linesAhead = 1, edge = TOP_BAR_FADE)
    val follow = rememberFollowAlongState(
        listState,
        HEADER_COUNT,
        playing,
        enabled = state.followAlong,
        clear = clear,
        held = state.openedAyah != null,
    )
    val safe = WindowInsets.safeDrawing.asPaddingValues()

    // Open at the ayah asked for.
    LaunchedEffect(state.ayahs.isNotEmpty()) {
        if (state.ayahs.isNotEmpty() && state.initialAyah > 0) {
            listState.scrollToItem(recitingAyahIndex(HEADER_COUNT, state.initialAyah))
        }
    }

    Box(modifier.fillMaxSize().testTag("reader")) {
        CelestialSky(
            Modifier.fillMaxSize(),
            scroll = { (listState.firstVisibleItemIndex * 600 + listState.firstVisibleItemScrollOffset).toFloat() },
            glowCenter = Offset(0.5f, 0.05f),
        )
        when {
            state.loadFailed -> CenteredMessage(
                title = stringResource(Res.string.load_error),
                text = "",
                action = stringResource(Res.string.load_retry),
                onAction = actions.onRetry,
                modifier = Modifier.align(Alignment.Center),
            )

            else -> LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(follow.userDragObserver)
                    .testTag("ayah_list"),
                contentPadding = PaddingValues(
                    top = safe.calculateTopPadding() + TOP_BAR_HEIGHT,
                    bottom = safe.calculateBottomPadding() + bottomPadding + Celestial.spacing.xxl,
                ),
            ) {
                item(key = "header") { ReaderHeader(state, actions) }
                itemsIndexed(state.ayahs, key = { _, ayah -> ayah.number }) { index, ayah ->
                    AyahItem(
                        ayah = ayah,
                        state = state,
                        pointer = when (ayah.number) {
                            state.saying?.ayah -> WordPointer.Saying(state.saying.word)
                            playing -> pointer
                            else -> WordPointer.Off
                        },
                        heard = state.heard.getOrNull(index) ?: 0,
                        actions = actions,
                        onPlay = {
                            follow.resumeFrom(ayah.number, playing)
                            actions.onPlayAyah(ayah.number)
                        },
                        onVoice = { follow.voiced = Voiced(ayah.number, it) },
                    )
                }
            }
        }
        TopBar(state, listState, actions)
        val chip = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = safe.calculateBottomPadding() + bottomPadding + Celestial.spacing.md)
        TurnWithRecitation(state, follow, mayTurn, actions.onTurnTo, chip)
        JumpToReciting(
            follow = follow,
            listState = listState,
            playingAyah = playing,
            enabled = state.followAlong && state.openedAyah == null,
            clear = clear,
            onJump = actions.onFollowRecitation,
            modifier = chip,
        )
    }
}

private val TOP_BAR_HEIGHT = 56.dp
private val TOP_BAR_FADE = 24.dp
private const val TOP_BAR_SOLID = 0.6f

@Composable
private fun TopBar(state: SurahReaderUiState, listState: LazyListState, actions: ReaderActions) {
    val colors = Celestial.colors
    val scrolled by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    val titleAlpha by animateFloatAsState(if (scrolled) 1f else 0f, motionSpec())
    Box(
        Modifier
            .fillMaxWidth()
            // Solid behind the bar, then a fade below it, so the ayahs dissolve as they scroll under.
            .background(
                Brush.verticalGradient(
                    0f to colors.sky.top,
                    TOP_BAR_SOLID to colors.sky.top,
                    1f to colors.sky.top.copy(alpha = 0f),
                ),
            )
            .padding(WindowInsets.safeDrawing.asPaddingValues().let { PaddingValues(top = it.calculateTopPadding()) })
            .height(TOP_BAR_HEIGHT + TOP_BAR_FADE),
    ) {
        Row(
            Modifier.fillMaxWidth().height(TOP_BAR_HEIGHT).padding(horizontal = Celestial.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphButton(CelestialIcons.Back, stringResource(Res.string.reader_back), actions.onBack)
            BasicText(
                state.surah?.nameEnglish.orEmpty(),
                style = Celestial.type.title.copy(color = colors.ink),
                modifier = Modifier.weight(1f).graphicsLayer { alpha = titleAlpha },
            )
            GlyphButton(
                CelestialIcons.TextSize,
                stringResource(Res.string.reader_quick_settings),
                actions.onOpenQuickSettings,
            )
            actions.onOpenMore?.let { GlyphButton(CelestialIcons.More, stringResource(Res.string.cd_more_options), it) }
        }
    }
}

@Composable
private fun ReaderHeader(state: SurahReaderUiState, actions: ReaderActions) {
    val colors = Celestial.colors
    val surah = state.surah ?: return
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Celestial.spacing.gutter)
            .padding(top = Celestial.spacing.lg, bottom = Celestial.spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            surah.nameArabicShort,
            style = Celestial.quran.display.copy(color = colors.arabic, textAlign = TextAlign.Center),
        )
        Spacer(Modifier.height(lowNameRoom(Celestial.quran.display, given = OVER_THE_NAME)))
        BasicText(
            surah.nameEnglish,
            style = Celestial.type.display.copy(color = colors.ink, textAlign = TextAlign.Center),
        )
        val revelation = stringResource(
            if (surah.revelation ==
                Revelation.MECCAN
            ) {
                Res.string.quran_meccan
            } else {
                Res.string.quran_medinan
            },
        )
        BasicText(
            stringResource(Res.string.quran_surah_subtitle, surah.meaningEnglish, revelation, surah.ayahCount),
            style = Celestial.type.caption.copy(color = colors.inkMuted, textAlign = TextAlign.Center),
        )
        state.listening?.let { listening ->
            Spacer(Modifier.height(Celestial.spacing.xs))
            BasicText(
                if (listening.rounds > 0) {
                    stringResource(
                        Res.string.reader_heard_rounds_next,
                        listening.rounds,
                        (listening.nextRoundProgress * 100).roundToInt(),
                    )
                } else {
                    stringResource(Res.string.reader_heard_ayahs, listening.ayahsHeard, listening.ayahCount)
                },
                style = Celestial.type.caption.copy(color = colors.accent, textAlign = TextAlign.Center),
            )
        }
        Spacer(Modifier.height(Celestial.spacing.lg))
        // The play button stays centred under the title; the offline button takes the space to its left.
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Celestial.spacing.md),
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                OfflineButton(state.downloadState, actions)
            }
            PlayButton(
                playing = state.playingAyah != null,
                label = stringResource(Res.string.play_surah),
                onClick = actions.onPlaySurah,
                size = 60.dp,
            )
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(Celestial.spacing.lg))
        val modes = mapOf(
            RecitationMode.ARABIC_ONLY to Res.string.mode_arabic,
            RecitationMode.ARABIC_ENGLISH to Res.string.mode_english,
            RecitationMode.ARABIC_BANGLA to Res.string.mode_bangla,
        )
        PillTabs(
            options = RecitationMode.entries,
            selected = state.mode,
            onSelect = actions.onModeChange,
            label = { stringResource(modes.getValue(it)) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.showTranslation) {
            state.ayahs.credit(state.mode.translation ?: Track.ENGLISH)?.let {
                Spacer(Modifier.height(Celestial.spacing.md))
                TranslationCredit(it, textAlign = TextAlign.Center)
            }
        }
        if (QuranMeta.hasBasmalaPrefix(surah.number)) {
            Spacer(Modifier.height(Celestial.spacing.xl))
            BasicText(
                stringResource(Res.string.reader_basmala),
                style = Celestial.quran.title.copy(color = colors.arabic, textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** The space the surah's English name has over its letters. */
internal val OVER_THE_NAME = 6.dp

/** Whether the surah is on the phone, as a small glass button that downloads, retries or removes it. */
@Composable
private fun OfflineButton(state: SurahDownloadState, actions: ReaderActions) {
    val colors = Celestial.colors
    val (label, onClick) = when (state) {
        SurahDownloadState.NotDownloaded -> stringResource(Res.string.reader_offline_download) to actions.onDownload

        is SurahDownloadState.Downloading ->
            stringResource(Res.string.reader_offline_progress, (state.progress * 100).roundToInt()) to {}

        SurahDownloadState.Downloaded -> stringResource(Res.string.reader_offline_downloaded) to
            actions.onRemoveDownload

        is SurahDownloadState.Failed -> stringResource(Res.string.reader_offline_failed) to actions.onDownload
    }
    // The label is short to fit beside the play button; while downloading, it is read out in full.
    val spoken = (state as? SurahDownloadState.Downloading)?.let {
        stringResource(Res.string.downloading_percent, (it.progress * 100).roundToInt())
    }
    GlassSurface(
        Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { if (spoken != null) contentDescription = spoken }
            .testTag("reader_offline"),
        radius = 22.dp,
    ) {
        Row(
            Modifier.padding(horizontal = Celestial.spacing.md, vertical = Celestial.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Glyph(
                if (state == SurahDownloadState.Downloaded) CelestialIcons.Check else CelestialIcons.Download,
                tint = if (state == SurahDownloadState.Downloaded) colors.accent else colors.ink,
                size = 18.dp,
            )
            Spacer(Modifier.width(Celestial.spacing.xs))
            BasicText(label, style = Celestial.type.caption.copy(color = colors.ink), maxLines = 1)
        }
    }
}

/**
 * One ayah. While its surah plays, the reciting ayah is lit and pointed and the others step back
 * (faded, a little smaller), which is what makes the list read as lyrics.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AyahItem(
    ayah: Ayah,
    state: SurahReaderUiState,
    pointer: WordPointer,
    heard: Int,
    actions: ReaderActions,
    onPlay: () -> Unit,
    onVoice: (Rect) -> Unit,
) {
    val colors = Celestial.colors
    val above = with(LocalDensity.current) { Celestial.spacing.xs.toPx() }
    // Opened at an ayah (from a link, say), the reader is for reading, whatever the player holds.
    val surahPlaying = state.playingAyah != null && state.openedAyah == null
    val reciting = ayah.number == state.playingAyah
    val glowing = ayah.number == (state.openedAyah ?: state.playingAyah)
    val lit = !surahPlaying || reciting || ayah.number == state.saying?.ayah
    val alpha by animateFloatAsState(if (lit) 1f else colors.fadedAlpha, motionSpec())
    val scale by animateFloatAsState(if (surahPlaying && !reciting) FADED_SCALE else 1f, motionSpec())
    val glow by animateFloatAsState(if (glowing) 1f else 0f, motionSpec())
    val number = stringResource(Res.string.ayah_cd_number, ayah.number)
    val recitingState = stringResource(Res.string.reciting_ayah_state)
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
            }
            .padding(horizontal = Celestial.spacing.md, vertical = Celestial.spacing.xs)
            .clip(RoundedCornerShape(Celestial.shapes.card))
            .background(colors.focus.copy(alpha = colors.focus.alpha * glow))
            .combinedClickable(onClick = onPlay, onLongClick = { actions.onShowAyahActions(ayah.number) })
            .semantics {
                contentDescription = number
                if (reciting) stateDescription = recitingState
            }
            .keepsInViewItself { onVoice(it.translate(0f, above)) }
            .padding(horizontal = Celestial.spacing.md, vertical = Celestial.spacing.lg)
            .testTag("ayah_${ayah.number}"),
    ) {
        // Under the sky's glow, brightest on the lit ayah: fainter ink can't be read there.
        val quiet = if (glowing) colors.ink else colors.inkMuted
        AyahHeading(ayah.number, heard, quiet)
        Spacer(Modifier.height(Celestial.spacing.sm))
        AyahArabic(ayah, state, pointer, reciting, actions, onPlay)
        val translation = ayahTranslation(ayah, state)
        Spacer(Modifier.height(roomUnderArabic(!state.wordMeanings[ayah.number].isNullOrEmpty(), translation != null)))
        if (translation != null) {
            val style = Celestial.type.body.forTranslation(ayah.chosen?.source)
            Meaning(translation, style, quiet, pointer)
        }
    }
}

/** The ayah's number, and how often it was [heard]. */
@Composable
private fun AyahHeading(number: Int, heard: Int, ink: Color) = Row(verticalAlignment = Alignment.CenterVertically) {
    OctagramBadge(number, size = 34.dp)
    if (heard > 0) {
        Spacer(Modifier.width(Celestial.spacing.sm))
        BasicText(
            stringResource(Res.string.ayah_heard_short, heard),
            style = Celestial.type.caption.copy(color = ink),
        )
    }
}

@Composable
private fun Meaning(text: String, style: TextStyle, ink: Color, pointer: WordPointer) =
    InViewWhile(read = pointer == WordPointer.Translating) { inView ->
        // As wide as the Arabic, so a language read from the right begins there.
        BasicText(text, inView.fillMaxWidth(), style = style.copy(color = ink))
    }

/**
 * The ayah's Arabic: word by word under its meanings when they are on, a tapped word opening its root and
 * form; else the recited text, a tapped word being said where its time is known, or the tap the ayah's own.
 */
@Composable
private fun AyahArabic(
    ayah: Ayah,
    state: SurahReaderUiState,
    pointer: WordPointer,
    reciting: Boolean,
    actions: ReaderActions,
    onPlay: () -> Unit,
) {
    fun taps(onWord: (ayah: Int, word: Int) -> Unit) = WordTaps(
        onWord = { word -> onWord(ayah.number, word) },
        onBeside = onPlay,
        onLongPress = { actions.onShowAyahActions(ayah.number) },
    )
    val meanings = state.wordMeanings[ayah.number]
    val tajweed = state.tajweed[ayah.number].orEmpty()
    if (!meanings.isNullOrEmpty()) {
        WordByWordText(
            text = ayah.arabic,
            meanings = meanings,
            pointer = pointer,
            style = Celestial.quran.label,
            modifier = Modifier.fillMaxWidth(),
            taps = taps(actions.onStudyWord),
            tajweed = tajweed,
            keepCurrentLineInView = true,
        )
    } else {
        val style = if (reciting) {
            Celestial.quran.title.copy(
                fontSize = Celestial.quran.body.fontSize,
            )
        } else {
            Celestial.quran.body
        }
        RecitedArabicText(
            ayah.arabic,
            pointer,
            style,
            Modifier.fillMaxWidth(),
            keepCurrentLineInView = true,
            taps = if (ayah.number in state.sayableAyahs) taps(actions.onSayWord) else null,
            tajweed = tajweed,
        )
    }
}

/** Between an ayah's Arabic and its translation, or the ayah's own edge, which has room enough at most sizes. */
@Composable
private fun roomUnderArabic(wordByWord: Boolean, hasTranslation: Boolean): Dp = when {
    !wordByWord -> lowMarksRoom(Celestial.quran.body, given = if (hasTranslation) 0.dp else Celestial.spacing.lg)

    // The marks hang over the words' own meanings there.
    hasTranslation -> Celestial.spacing.sm

    else -> 0.dp
}

/** The translation the reader shows under an ayah, if any: the chosen one, else the mode's, or English. */
private fun ayahTranslation(ayah: Ayah, state: SurahReaderUiState): String? =
    ayah.meaning(state.mode).takeIf { state.showTranslation }

private const val FADED_SCALE = 0.97f

/** Reading along, the page turns to the surah the recitation has gone on to; scrolled away, a chip offers it. */
@Composable
private fun TurnWithRecitation(
    state: SurahReaderUiState,
    follow: FollowAlongState,
    mayTurn: Boolean,
    onTurnTo: (surah: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val next = state.recitingOn
    val along = state.followAlong && follow.following && state.openedAyah == null
    val turns = along && mayTurn && state.ayahActions == null
    val turnTo by rememberUpdatedState(onTurnTo)
    LaunchedEffect(next, turns) {
        if (next != null && turns) turnTo(next.number)
    }
    RecitingChip(
        visible = next != null && !along,
        text = stringResource(Res.string.reciting_next_surah, next?.nameEnglish.orEmpty()),
        onClick = { next?.let { onTurnTo(it.number) } },
        modifier = modifier.testTag("turn_to_reciting"),
    )
}

/** The way back to the recitation, shown while its ayah or line is off screen and the list isn't following it. */
@Composable
private fun JumpToReciting(
    follow: FollowAlongState,
    listState: LazyListState,
    playingAyah: Int?,
    enabled: Boolean,
    clear: ClearOf,
    onJump: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val glide = !Celestial.reduceMotion
    val offScreen by remember(playingAyah, enabled) {
        derivedStateOf {
            val ayah = playingAyah ?: return@derivedStateOf false
            if (enabled && follow.following) return@derivedStateOf false
            val index = recitingAyahIndex(HEADER_COUNT, ayah)
            val visible = listState.layoutInfo.visibleItemsInfo.map { it.index }
            // Nothing is laid out yet when the page opens: no reason to flash the chip.
            if (visible.isEmpty()) return@derivedStateOf false
            index !in visible || follow.voiced?.let { listState.isOutOfSight(it, HEADER_COUNT) } == true
        }
    }
    RecitingChip(
        visible = offScreen,
        text = stringResource(Res.string.jump_to_reciting_ayah),
        onClick = {
            val ayah = playingAyah ?: return@RecitingChip
            scope.launch {
                follow.resume()
                onJump()
                follow.whileMoving {
                    val voiced = follow.voiced
                    if (voiced == null || listState.placeOf(voiced, HEADER_COUNT) == null) {
                        listState.scrollToReciting(HEADER_COUNT, ayah, animate = glide)
                    }
                    follow.voiced?.let { listState.scrollToVoiced(it, HEADER_COUNT, clear, animate = glide) }
                }
            }
        },
        modifier = modifier.testTag("jump_to_reciting"),
    )
}

/** A pill floating over the ayahs that leads to where the recitation is. */
@Composable
private fun RecitingChip(visible: Boolean, text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it },
        exit = fadeOut() + slideOutVertically { it },
        modifier = modifier,
    ) {
        GlassSurface(
            Modifier.clip(CircleShape).clickable(onClick = onClick),
            radius = 22.dp,
            strong = true,
        ) {
            BasicText(
                text,
                style = Celestial.type.label.copy(color = Celestial.colors.accent),
                modifier = Modifier.padding(horizontal = Celestial.spacing.lg, vertical = Celestial.spacing.md),
            )
        }
    }
}

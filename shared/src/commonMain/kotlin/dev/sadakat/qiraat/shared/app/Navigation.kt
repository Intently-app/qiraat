package dev.sadakat.qiraat.shared.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sadakat.qiraat.core.domain.player.QuranWord
import dev.sadakat.qiraat.core.domain.player.Speakers
import dev.sadakat.qiraat.core.domain.stories.Story
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.kit.Toast
import dev.sadakat.qiraat.shared.presentation.components.countedText
import dev.sadakat.qiraat.shared.presentation.hifz.HifzActions
import dev.sadakat.qiraat.shared.presentation.hifz.HifzPlanSheet
import dev.sadakat.qiraat.shared.presentation.hifz.HifzSessionActions
import dev.sadakat.qiraat.shared.presentation.hifz.HifzSessionScreen
import dev.sadakat.qiraat.shared.presentation.home.HomeTab
import dev.sadakat.qiraat.shared.presentation.home.HomeTabActions
import dev.sadakat.qiraat.shared.presentation.home.LearnActions
import dev.sadakat.qiraat.shared.presentation.home.QuranTab
import dev.sadakat.qiraat.shared.presentation.home.QuranTabActions
import dev.sadakat.qiraat.shared.presentation.khatm.KhatmActions
import dev.sadakat.qiraat.shared.presentation.khatm.KhatmPlanSheet
import dev.sadakat.qiraat.shared.presentation.khatm.KhatmUiState
import dev.sadakat.qiraat.shared.presentation.khatm.KhatmViewModel
import dev.sadakat.qiraat.shared.presentation.main.MainTab
import dev.sadakat.qiraat.shared.presentation.main.MainTabs
import dev.sadakat.qiraat.shared.presentation.main.MiniPlayerActions
import dev.sadakat.qiraat.shared.presentation.main.MiniPlayerBar
import dev.sadakat.qiraat.shared.presentation.player.PlayerActions
import dev.sadakat.qiraat.shared.presentation.player.PlayerScreen
import dev.sadakat.qiraat.shared.presentation.player.PlayerViewModel
import dev.sadakat.qiraat.shared.presentation.progress.ProgressActions
import dev.sadakat.qiraat.shared.presentation.progress.ProgressScreen
import dev.sadakat.qiraat.shared.presentation.reader.AyahActionsSheet
import dev.sadakat.qiraat.shared.presentation.reader.ReaderActions
import dev.sadakat.qiraat.shared.presentation.reader.ReaderMessage
import dev.sadakat.qiraat.shared.presentation.reader.ReaderMoreSheet
import dev.sadakat.qiraat.shared.presentation.reader.ReaderQuickSettingsSheet
import dev.sadakat.qiraat.shared.presentation.reader.ReaderScreen
import dev.sadakat.qiraat.shared.presentation.reader.RemoveDownloadSheet
import dev.sadakat.qiraat.shared.presentation.reader.SurahReaderUiState
import dev.sadakat.qiraat.shared.presentation.roots.WordSheet
import dev.sadakat.qiraat.shared.presentation.roots.WordSheetActions
import dev.sadakat.qiraat.shared.presentation.roots.WordSheetViewModel
import dev.sadakat.qiraat.shared.presentation.tafsir.TafsirSheet
import dev.sadakat.qiraat.shared.presentation.translation.TranslationActions
import dev.sadakat.qiraat.shared.presentation.translation.TranslationSheet
import dev.sadakat.qiraat.shared.presentation.you.SettingsViewModel
import dev.sadakat.qiraat.shared.presentation.you.YouTab
import dev.sadakat.qiraat.shared.presentation.you.YouTabActions
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.ayah_copied
import dev.sadakat.qiraat.shared.resources.no_watch_found
import dev.sadakat.qiraat.shared.resources.sent_to_watch
import dev.sadakat.qiraat.shared.resources.sent_to_watch_one
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Where the screens lead; [AppNavigation] binds it to the nav controller. */
@Suppress("LongParameterList") // One per place to go.
internal class Navigation(
    val openReader: (surah: Int, ayah: Int) -> Unit,
    /** The reader on another surah, in place of the one on screen: back leads where that one's did. */
    val turnReaderTo: (surah: Int) -> Unit,
    /** Another reader over the one on screen: back leads to that one. */
    val openReaderOver: (surah: Int, ayah: Int) -> Unit,
    val openPlayer: () -> Unit,
    val openProgress: () -> Unit,
    val openAbout: () -> Unit,
    val openSaved: () -> Unit,
    val openHifz: () -> Unit,
    val openStory: (Story) -> Unit,
    val openHadith: () -> Unit,
    val openHadithTopic: (topic: Int) -> Unit,
    val openHadithReader: (id: Int) -> Unit,
    val back: () -> Unit,
)

internal fun PlayerViewModel.miniPlayerActions(onExpand: () -> Unit) =
    MiniPlayerActions(onTogglePlay = ::togglePlayPause, onNext = ::nextAyah, onExpand = onExpand)

internal fun SettingsViewModel.youActions(
    onOpenProgress: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenSaved: () -> Unit = {},
    onOpenTranslations: () -> Unit = {},
) = YouTabActions(
    onModeChange = ::setMode,
    onVoiceChange = ::setBanglaVoice,
    onReciterChange = ::setArabicReciter,
    onPlayOnChange = ::setPlayOn,
    onArabicTextSizeChange = ::setArabicTextSize,
    onShowTranslationChange = ::setShowTranslation,
    onFollowAlongChange = ::setFollowAlong,
    onTajweedChange = ::setTajweed,
    onWordByWordChange = ::setWordByWord,
    onThemeModeChange = ::setThemeMode,
    onReduceMotionChange = ::setReduceMotion,
    onOpenProgress = onOpenProgress,
    onOpenAbout = onOpenAbout,
    onOpenSaved = onOpenSaved,
    onOpenTranslations = onOpenTranslations,
)

/** The four tabs, with the mini player floating over them (except over Reels, which is its own player). */
@Composable
internal fun TabsDestination(
    graph: QiraatGraph,
    platform: QiraatPlatform,
    playerViewModel: PlayerViewModel,
    navigation: Navigation,
) {
    val homeViewModel = graph.homeViewModel()
    val progressViewModel = graph.progressViewModel()
    val settingsViewModel = graph.settingsViewModel()
    val khatmViewModel = graph.khatmViewModel()
    val khatm by khatmViewModel.uiState.collectAsStateWithLifecycle()
    val home by homeViewModel.uiState.collectAsStateWithLifecycle()
    val progress by progressViewModel.uiState.collectAsStateWithLifecycle()
    val settings by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val player by playerViewModel.uiState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    val hifzViewModel = graph.hifzViewModel()
    val hifz by hifzViewModel.uiState.collectAsStateWithLifecycle()
    var planning by rememberSaveable { mutableStateOf(false) }
    var memorising by rememberSaveable { mutableStateOf(false) }
    var translating by rememberSaveable { mutableStateOf(false) }
    MainTabs(
        selected = tab,
        onSelect = { tab = it },
        player = player.miniPlayer().takeIf { tab != MainTab.REELS },
        playerActions = playerViewModel.miniPlayerActions(navigation.openPlayer),
    ) { selected, padding ->
        when (selected) {
            MainTab.HOME -> HomeTab(
                home = home,
                progress = progress,
                khatm = khatm,
                hifz = hifz,
                story = Story.YUNUS.takeIf { graph.offersStories },
                offersHadith = graph.hadith != null,
                playing = player.nowPlaying?.isPlaying == true,
                actions = HomeTabActions(
                    navigation.openReader,
                    homeViewModel::onContinuePlayPause,
                    navigation.openProgress,
                    KhatmActions(onOpenPlan = { planning = true }, onPlayPause = khatmViewModel::playPause),
                    HifzActions(onOpenPlan = { memorising = true }, onOpenSession = navigation.openHifz),
                    learn = LearnActions(navigation.openStory, navigation.openHadith),
                ),
                contentPadding = padding,
            )

            MainTab.QURAN -> QuranTab(
                state = home,
                actions = QuranTabActions(
                    onQueryChange = homeViewModel::onQueryChange,
                    onBrowseChange = homeViewModel::onBrowseChange,
                    onOpenReader = navigation.openReader,
                    onRetry = homeViewModel::retry,
                ),
                contentPadding = padding,
            )

            MainTab.REELS -> ReelsTab(
                graph = graph,
                platform = platform,
                navigation = navigation,
                onDone = { tab = MainTab.HOME },
                contentPadding = padding,
            )

            MainTab.YOU -> YouTab(
                settings = settings,
                progress = progress,
                actions = settingsViewModel.youActions(
                    navigation.openProgress,
                    navigation.openAbout,
                    navigation.openSaved,
                    onOpenTranslations = { translating = true },
                ),
                contentPadding = padding,
            )
        }
    }
    if (translating) ChooseTranslation(graph, onDismiss = { translating = false })
    if (planning) PlanKhatm(khatmViewModel, khatm, onDismiss = { planning = false })
    if (memorising) {
        HifzPlanSheet(
            state = hifz,
            onSave = { hifzViewModel.save(it.goal, it.newPerDay, it.repeats, it.lastSurahFirst) },
            onEnd = hifzViewModel::end,
            onDismiss = { memorising = false },
        )
    }
}

@Composable
private fun ChooseTranslation(graph: QiraatGraph, onDismiss: () -> Unit) {
    val viewModel = graph.translationsViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.checkForUpdates() }
    TranslationSheet(
        state = state,
        actions = TranslationActions(
            onChoose = viewModel::choose,
            onUpdate = viewModel::update,
            onRemove = viewModel::remove,
        ),
        onDismiss = onDismiss,
    )
}

@Composable
private fun PlanKhatm(viewModel: KhatmViewModel, state: KhatmUiState, onDismiss: () -> Unit) {
    KhatmPlanSheet(
        state = state,
        dailyMs = { goal, days ->
            remember(goal, days) { viewModel.dailyMs(goal, days) }.collectAsStateWithLifecycle(null).value
        },
        onSave = viewModel::save,
        onEnd = viewModel::end,
        onDismiss = onDismiss,
    )
}

@Composable
private fun ReaderMessage.text(): String = when (this) {
    is ReaderMessage.SentToWatch -> countedText(
        watches,
        Res.string.sent_to_watch_one,
        Res.string.sent_to_watch,
        watches,
    )

    ReaderMessage.NoWatch -> stringResource(Res.string.no_watch_found)
}

/** The open word's sheet, if any; another place of its root opens over this reader. */
@Composable
private fun ReaderWordSheet(
    words: WordSheetViewModel,
    reader: SurahReaderUiState,
    onSayWord: (ayah: Int, word: Int) -> Unit,
    onOpenPlace: (surah: Int, ayah: Int) -> Unit,
) {
    val open = words.sheet.collectAsStateWithLifecycle().value ?: return
    val at = open.word
    WordSheet(
        open,
        WordSheetActions(
            onDismiss = words::dismiss,
            onHear = { onSayWord(at.ayah, at.word) }.takeIf { at.ayah in reader.sayableAyahs },
            onStep = { by -> if (words.step(by)) onSayWord(at.ayah, at.word + by) },
            onShowMore = words::showMore,
            onOpenPlace = {
                words.dismiss()
                onOpenPlace(it.surah, it.ayah)
            },
        ),
    )
}

/** A surah to read, with its sheets, its messages and the mini player. */
@Composable
internal fun ReaderDestination(
    graph: QiraatGraph,
    platform: QiraatPlatform,
    route: ReaderRoute,
    playerViewModel: PlayerViewModel,
    navigation: Navigation,
) {
    val viewModel = graph.readerViewModel(route.surah, route.ayah)
    val settingsViewModel = graph.settingsViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pointer by viewModel.pointer.collectAsStateWithLifecycle()
    val settings by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val player by playerViewModel.uiState.collectAsStateWithLifecycle()
    var quickSettings by rememberSaveable { mutableStateOf(false) }
    var more by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    val copied = stringResource(Res.string.ayah_copied)
    val message = state.message?.text()
    LaunchedEffect(message) {
        if (message != null) {
            toast = message
            viewModel.consumeMessage()
        }
    }
    val mini = player.miniPlayer()
    val words = graph.wordSheetViewModel()
    val word by words.sheet.collectAsStateWithLifecycle()
    val tafsir = graph.tafsirViewModel(route.surah)
    val explained by tafsir.sheet.collectAsStateWithLifecycle()
    // The word is said as it opens.
    val studyWord = { ayah: Int, index: Int ->
        words.open(QuranWord(route.surah, ayah, index))
        viewModel.sayWord(ayah, index)
    }
    Box(Modifier.fillMaxSize()) {
        ReaderScreen(
            state = state,
            pointer = pointer,
            actions = ReaderActions(
                onBack = navigation.back,
                onPlaySurah = viewModel::playSurah,
                onPlayAyah = viewModel::playAyah,
                onFollowRecitation = viewModel::followRecitation,
                onTurnTo = navigation.turnReaderTo,
                onSayWord = viewModel::sayWord,
                onStudyWord = studyWord,
                onShowAyahActions = viewModel::showAyahActions,
                onDismissAyahActions = viewModel::dismissAyahActions,
                onRepeatAyah = viewModel::repeatAyah,
                onShareAyah = platform::shareText,
                onModeChange = viewModel::setMode,
                onDownload = viewModel::download,
                onRemoveDownload = { removing = true },
                onOpenMore = if (platform.hasWatchApp) ({ more = true }) else null,
                onOpenQuickSettings = { quickSettings = true },
                onRetry = viewModel::retry,
            ),
            bottomPadding = if (mini !=
                null
            ) {
                Celestial.shapes.barHeight + Celestial.spacing.md
            } else {
                Celestial.spacing.md
            },
            mayTurn = listOf(quickSettings, more, removing, word != null, explained != null).none { it },
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = Celestial.spacing.lg)
                .padding(bottom = Celestial.spacing.md),
        ) {
            AnimatedVisibility(
                mini != null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                if (mini != null) MiniPlayerBar(mini, playerViewModel.miniPlayerActions(navigation.openPlayer))
            }
            Toast(toast, onDismiss = { toast = null }, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
    val surah = state.surah
    state.ayahActions?.let { ayah ->
        if (surah != null) {
            AyahActionsSheet(
                surah,
                ayah,
                ReaderActions(
                    onDismissAyahActions = viewModel::dismissAyahActions,
                    onPlayAyah = viewModel::playAyah,
                    onRepeatAyah = viewModel::repeatAyah,
                    onShareAyah = platform::shareText,
                    onStudyWord = studyWord,
                    onExplain = tafsir::open,
                ),
                onCopy = { toast = copied },
            )
        }
    }
    ReaderWordSheet(words, state, viewModel::sayWord, navigation.openReaderOver)
    explained?.let { TafsirSheet(it, tafsir::setLanguage, tafsir::previous, tafsir::next, tafsir::dismiss) }
    if (quickSettings) {
        ReaderQuickSettingsSheet(
            settings = settings,
            actions = settingsViewModel.youActions(),
            onDismiss = { quickSettings = false },
        )
    }
    if (more) ReaderMoreSheet(onSendToWatch = viewModel::sendToWatch, onDismiss = { more = false })
    if (removing && surah != null) {
        RemoveDownloadSheet(
            surahName = surah.nameEnglish,
            onRemove = viewModel::remove,
            onDismiss = { removing = false },
        )
    }
}

/** The full player. */
@Composable
internal fun PlayerDestination(playerViewModel: PlayerViewModel, navigation: Navigation, speakers: Speakers?) {
    val state by playerViewModel.uiState.collectAsStateWithLifecycle()
    val pointer by playerViewModel.pointer.collectAsStateWithLifecycle()
    val progress = playerViewModel.progress.collectAsStateWithLifecycle()
    // Nothing queued (stopped from here, or from the notification): nothing to show. Opened just as
    // something is queued (Reels' "Surah"), the queue may land a moment later: wait for it first.
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(state.nowPlaying == null) {
        if (state.nowPlaying != null) {
            seen = true
        } else {
            if (!seen) delay(QUEUE_GRACE_MS)
            navigation.back()
        }
    }
    PlayerScreen(
        state = state,
        pointer = pointer,
        progress = { progress.value },
        actions = PlayerActions(
            onClose = navigation.back,
            onTogglePlayPause = playerViewModel::togglePlayPause,
            onPrevious = playerViewModel::previousAyah,
            onNext = playerViewModel::nextAyah,
            onSeek = playerViewModel::seekTo,
            onModeChange = playerViewModel::setMode,
            onVoiceChange = playerViewModel::setVoice,
            onReciterChange = playerViewModel::setReciter,
            onRepeatChange = playerViewModel::setRepeat,
            onSpeedChange = playerViewModel::setSpeed,
            onSleepTimerChange = playerViewModel::setSleepTimer,
            onOpenReader = { surah, ayah ->
                navigation.back()
                navigation.openReader(surah, ayah)
            },
            onStop = playerViewModel::stop,
        ),
        speakers = speakers,
    )
}

/** Today's ayahs to memorise. */
@Composable
internal fun HifzDestination(graph: QiraatGraph, navigation: Navigation) {
    val viewModel = graph.hifzSessionViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pointer by viewModel.pointer.collectAsStateWithLifecycle()
    HifzSessionScreen(
        state,
        pointer,
        HifzSessionActions(
            onClose = navigation.back,
            onPlayPause = viewModel::playPause,
            onHide = viewModel::hide,
            onHint = viewModel::hint,
            onListenAgain = viewModel::listenAgain,
            onShow = viewModel::show,
            onMark = viewModel::mark,
        ),
    )
}

@Composable
internal fun ProgressDestination(graph: QiraatGraph, platform: QiraatPlatform, navigation: Navigation) {
    val viewModel = graph.progressViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ProgressScreen(
        state,
        ProgressActions(navigation.back, viewModel::setOrder, viewModel::reset, navigation.openReader),
        hasWatchApp = platform.hasWatchApp,
    )
}

/** How long the full player waits for a queue it was opened for before it closes. */
private const val QUEUE_GRACE_MS = 2_000L

package dev.sadakat.qiraat.shared.presentation.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.PlaybackProgress
import dev.sadakat.qiraat.core.domain.player.PlaybackSpeed
import dev.sadakat.qiraat.core.domain.player.RepeatSetting
import dev.sadakat.qiraat.core.domain.player.SleepTimerStatus
import dev.sadakat.qiraat.core.domain.player.SpeakerInUse
import dev.sadakat.qiraat.core.domain.player.Speakers
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.arches.ArchesMotion
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialIcons
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.kit.GlyphButton
import dev.sadakat.qiraat.shared.designsystem.kit.PlayButton
import dev.sadakat.qiraat.shared.presentation.components.ArchesBehindText
import dev.sadakat.qiraat.shared.presentation.components.ArchesStrength
import dev.sadakat.qiraat.shared.presentation.components.FollowRecitation
import dev.sadakat.qiraat.shared.presentation.components.InViewWhile
import dev.sadakat.qiraat.shared.presentation.components.RecitedArabicText
import dev.sadakat.qiraat.shared.presentation.components.lowMarksRoom
import dev.sadakat.qiraat.shared.presentation.components.rememberWordPulse
import dev.sadakat.qiraat.shared.presentation.speakers.SpeakerLine
import dev.sadakat.qiraat.shared.presentation.speakers.SpeakersSheet
import dev.sadakat.qiraat.shared.presentation.translation.TranslationCredit
import dev.sadakat.qiraat.shared.presentation.translation.forTranslation
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.player_ayah_of
import dev.sadakat.qiraat.shared.resources.player_basmala
import dev.sadakat.qiraat.shared.resources.player_cd_close
import dev.sadakat.qiraat.shared.resources.player_cd_more
import dev.sadakat.qiraat.shared.resources.player_cd_previous
import dev.sadakat.qiraat.shared.resources.player_next_ayah
import dev.sadakat.qiraat.shared.resources.player_pause
import dev.sadakat.qiraat.shared.resources.player_play
import dev.sadakat.qiraat.shared.resources.player_sleep
import dev.sadakat.qiraat.shared.resources.player_speed
import dev.sadakat.qiraat.shared.resources.reader_basmala
import dev.sadakat.qiraat.shared.resources.speakers_title
import dev.sadakat.qiraat.shared.resources.surah_fallback_name
import kotlinx.coroutines.flow.MutableStateFlow
import org.jetbrains.compose.resources.stringResource

/**
 * The full player, centred on the ayah: its Arabic large with the gold word pointer, the meaning
 * of the word being recited, and its translation; behind it the voice arches, faint, rippling a little
 * with every recited word. Below: the whole surah as one bar, the transport, and the recitation,
 * repeat, speed and sleep, each a tap away.
 */
@Composable
fun PlayerScreen(
    state: PlayerUiState,
    pointer: WordPointer,
    progress: () -> PlaybackProgress,
    actions: PlayerActions,
    modifier: Modifier = Modifier,
    speakers: Speakers? = null,
) {
    val nowPlaying = state.nowPlaying ?: return
    var sheet by rememberSaveable { mutableStateOf<PlayerSheet?>(null) }
    val clock = Celestial.clock
    val pulse = rememberWordPulse(pointer)
    val colors = Celestial.colors

    Box(modifier.fillMaxSize().testTag("player")) {
        CelestialSky(Modifier.fillMaxSize(), glowCenter = Offset(0.5f, 0.4f))
        ArchesBehindText(
            motion = { ArchesMotion(time = clock.seconds(), energy = pulse.value) },
            strength = ArchesStrength.BEHIND_INK,
            modifier = Modifier.align(Alignment.Center).padding(bottom = 160.dp).size(420.dp),
        )
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            TopBar(state, nowPlaying, speakers, actions.onClose, onOpen = { sheet = it })
            Ayah(state, pointer, Modifier.weight(1f))
            Column(Modifier.padding(horizontal = Celestial.spacing.gutter)) {
                TimeBar(progress, fallback = nowPlaying.progress, ayahAt = state::ayahAt, onSeek = actions.onSeek)
                Spacer(Modifier.height(Celestial.spacing.sm))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlyphButton(
                        CelestialIcons.Previous,
                        stringResource(Res.string.player_cd_previous),
                        actions.onPrevious,
                    )
                    PlayButton(
                        playing = nowPlaying.isActive,
                        label = stringResource(
                            if (nowPlaying.isActive) Res.string.player_pause else Res.string.player_play,
                        ),
                        onClick = actions.onTogglePlayPause,
                        size = 76.dp,
                    )
                    GlyphButton(CelestialIcons.Next, stringResource(Res.string.player_next_ayah), actions.onNext)
                }
                Spacer(Modifier.height(Celestial.spacing.md))
                Options(state, onOpen = { sheet = it })
                Spacer(Modifier.height(Celestial.spacing.lg))
            }
        }
    }

    when (sheet) {
        PlayerSheet.RECITATION -> RecitationSheet(
            nowPlaying.mode,
            state.voices,
            actions.onModeChange,
            actions.onReciterChange,
            actions.onVoiceChange,
            onDismiss = { sheet = null },
        )

        PlayerSheet.REPEAT -> RepeatSheet(
            current = nowPlaying.repeat,
            ayah = nowPlaying.ayah,
            ayahCount = QuranMeta.ayahCount(nowPlaying.surah),
            onConfirm = actions.onRepeatChange,
            onDismiss = { sheet = null },
        )

        PlayerSheet.SPEED -> SpeedSheet(nowPlaying.speed, actions.onSpeedChange, onDismiss = { sheet = null })

        PlayerSheet.SLEEP -> SleepSheet(state.sleepTimer, actions.onSleepTimerChange, onDismiss = { sheet = null })

        PlayerSheet.SPEAKERS -> speakers?.let { SpeakersSheet(it, onDismiss = { sheet = null }) }

        PlayerSheet.MORE -> PlayerMoreSheet(
            onOpenReader = { actions.onOpenReader(nowPlaying.surah, nowPlaying.ayah) },
            onStop = actions.onStop,
            onDismiss = { sheet = null },
        )

        null -> Unit
    }
}

/** The ayah, centred: Arabic with the pointer, the recited word's meaning, the translation. */
@Composable
private fun Ayah(state: PlayerUiState, pointer: WordPointer, modifier: Modifier = Modifier) {
    val colors = Celestial.colors
    // Its own for each ayah: every one starts at the top.
    val scroll = key(state.nowPlaying?.surah, state.nowPlaying?.ayah) { rememberScrollState() }
    FollowRecitation(Celestial.quran.display, scroll = scroll) { followed ->
        Column(
            modifier
                .fillMaxWidth()
                .then(followed.scrolling)
                .padding(horizontal = Celestial.spacing.gutter, vertical = Celestial.spacing.xl),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val arabic = state.ayahArabic ?: stringResource(Res.string.reader_basmala)
            RecitedArabicText(
                text = arabic,
                pointer = pointer,
                style = Celestial.quran.display,
                textAlign = TextAlign.Center,
                keepCurrentLineInView = true,
                modifier = Modifier.fillMaxWidth().testTag("player_ayah"),
                topEdge = followed.topEdge,
            )
            val word = (pointer as? WordPointer.Reciting)?.word
            val meaning = word?.let { state.ayahMeanings.getOrNull(it) }
            val isLast = meaning == null && state.ayahTranslation == null
            Spacer(
                Modifier.height(
                    lowMarksRoom(Celestial.quran.display, given = if (isLast) Celestial.spacing.xl else 0.dp),
                ),
            )
            if (meaning != null) {
                // Dense glass: the arches shine through a thin pane.
                GlassSurface(radius = Celestial.shapes.control, strong = true) {
                    BasicText(
                        meaning,
                        style = Celestial.type.title.copy(color = colors.wordMeaning),
                        modifier = Modifier.padding(horizontal = Celestial.spacing.lg, vertical = Celestial.spacing.sm),
                    )
                }
            }
            state.ayahTranslation?.let {
                if (meaning != null) Spacer(Modifier.height(Celestial.spacing.lg))
                InViewWhile(read = pointer == WordPointer.Translating) { inView ->
                    BasicText(
                        it,
                        style = Celestial.type.body.forTranslation(state.translationSource)
                            .copy(color = colors.ink, textAlign = TextAlign.Center),
                        modifier = inView,
                    )
                }
                TranslationCredit(state.translationSource?.credit, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Close, the surah and where in it, the speakers where there are any, and more. */
@Composable
private fun TopBar(
    state: PlayerUiState,
    nowPlaying: NowPlaying,
    speakers: Speakers?,
    onClose: () -> Unit,
    onOpen: (PlayerSheet) -> Unit,
) {
    val colors = Celestial.colors
    val inUse by (speakers?.inUse ?: NO_SPEAKER).collectAsState()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Celestial.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphButton(CelestialIcons.Down, stringResource(Res.string.player_cd_close), onClose)
        // Keeps the title in the middle.
        if (speakers != null) Spacer(Modifier.width(Celestial.shapes.touchTarget))
        Column(
            Modifier.weight(1f).padding(top = if (inUse == null) 0.dp else Celestial.spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Eyebrow(state.surahName ?: stringResource(Res.string.surah_fallback_name, nowPlaying.surah))
            BasicText(
                if (nowPlaying.ayah == 0) {
                    stringResource(Res.string.player_basmala)
                } else {
                    stringResource(
                        Res.string.player_ayah_of,
                        nowPlaying.ayah,
                        QuranMeta.ayahCount(nowPlaying.surah),
                    )
                },
                style = Celestial.type.caption.copy(color = colors.inkMuted),
            )
            inUse?.let { SpeakerLine(it) }
        }
        if (speakers != null) {
            GlyphButton(
                CelestialIcons.Speakers,
                stringResource(Res.string.speakers_title),
                { onOpen(PlayerSheet.SPEAKERS) },
                tint = if (inUse == null) colors.ink else colors.accent,
            )
        }
        GlyphButton(CelestialIcons.More, stringResource(Res.string.player_cd_more), { onOpen(PlayerSheet.MORE) })
    }
}

/** The recitation, repeat, speed and sleep, as small glass pills that open their sheets. */
@Composable
private fun Options(state: PlayerUiState, onOpen: (PlayerSheet) -> Unit) {
    val nowPlaying = state.nowPlaying ?: return
    val recitation = when (nowPlaying.mode) {
        RecitationMode.ARABIC_ONLY -> reciterName(state.voices.arabic)
        RecitationMode.ARABIC_ENGLISH -> modeName(nowPlaying.mode)
        RecitationMode.ARABIC_BANGLA -> banglaVoiceName(state.voices.bangla)
    }
    // On a narrow screen, or with large text, they go on in a second line rather than be cut.
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Celestial.spacing.sm, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(Celestial.spacing.sm),
    ) {
        OptionPill(recitation, active = false, tag = "player_mode") { onOpen(PlayerSheet.RECITATION) }
        OptionPill(
            repeatLabel(nowPlaying.repeat),
            active = nowPlaying.repeat != RepeatSetting.Off,
            tag = "player_repeat",
        ) {
            onOpen(PlayerSheet.REPEAT)
        }
        OptionPill(
            stringResource(Res.string.player_speed, speedFactor(nowPlaying.speed)),
            active = nowPlaying.speed != PlaybackSpeed.X1,
            tag = "player_speed",
        ) { onOpen(PlayerSheet.SPEED) }
        OptionPill(
            sleepLabel(state.sleepTimer) ?: stringResource(Res.string.player_sleep),
            active = state.sleepTimer != SleepTimerStatus.Off,
            tag = "player_sleep",
        ) { onOpen(PlayerSheet.SLEEP) }
    }
}

@Composable
private fun OptionPill(label: String, active: Boolean, tag: String, onClick: () -> Unit) {
    val colors = Celestial.colors
    GlassSurface(Modifier.clip(CircleShape).clickable(onClick = onClick).testTag(tag), radius = 20.dp) {
        BasicText(
            label,
            style = Celestial.type.label.copy(color = if (active) colors.accent else colors.ink),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = Celestial.spacing.md, vertical = Celestial.spacing.sm),
        )
    }
}

/** Which of the player's option sheets is open. */
internal enum class PlayerSheet { RECITATION, REPEAT, SPEED, SLEEP, SPEAKERS, MORE }

private val NO_SPEAKER = MutableStateFlow<SpeakerInUse?>(null)

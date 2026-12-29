package dev.sadakat.qiraat.shared.presentation.hifz

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.hifz.HifzMark
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialIcons
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.kit.GlyphButton
import dev.sadakat.qiraat.shared.designsystem.kit.PlayButton
import dev.sadakat.qiraat.shared.designsystem.kit.PrimaryButton
import dev.sadakat.qiraat.shared.designsystem.kit.ProgressLine
import dev.sadakat.qiraat.shared.designsystem.kit.QuietButton
import dev.sadakat.qiraat.shared.presentation.components.CenteredMessage
import dev.sadakat.qiraat.shared.presentation.components.FollowRecitation
import dev.sadakat.qiraat.shared.presentation.components.RecitedArabicText
import dev.sadakat.qiraat.shared.presentation.components.lowMarksRoom
import dev.sadakat.qiraat.shared.presentation.translation.TranslationCredit
import dev.sadakat.qiraat.shared.presentation.translation.forTranslation
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.hifz_after
import dev.sadakat.qiraat.shared.resources.hifz_check_prompt
import dev.sadakat.qiraat.shared.resources.hifz_close
import dev.sadakat.qiraat.shared.resources.hifz_done_action
import dev.sadakat.qiraat.shared.resources.hifz_done_text
import dev.sadakat.qiraat.shared.resources.hifz_done_title
import dev.sadakat.qiraat.shared.resources.hifz_hint
import dev.sadakat.qiraat.shared.resources.hifz_kind_again
import dev.sadakat.qiraat.shared.resources.hifz_kind_new
import dev.sadakat.qiraat.shared.resources.hifz_kind_review
import dev.sadakat.qiraat.shared.resources.hifz_listen_again
import dev.sadakat.qiraat.shared.resources.hifz_listen_prompt
import dev.sadakat.qiraat.shared.resources.hifz_pause
import dev.sadakat.qiraat.shared.resources.hifz_play
import dev.sadakat.qiraat.shared.resources.hifz_recite_prompt
import dev.sadakat.qiraat.shared.resources.hifz_repeats_option
import dev.sadakat.qiraat.shared.resources.hifz_shaky
import dev.sadakat.qiraat.shared.resources.hifz_show
import dev.sadakat.qiraat.shared.resources.hifz_solid
import dev.sadakat.qiraat.shared.resources.hifz_step
import dev.sadakat.qiraat.shared.resources.hifz_try
import org.jetbrains.compose.resources.stringResource

/**
 * A day's memorising, one ayah on the screen at a time: listen with the words lit, hide them and recite,
 * then look and say how it went. One gold button always leads on.
 */
@Composable
fun HifzSessionScreen(
    state: HifzSessionUiState,
    pointer: WordPointer,
    actions: HifzSessionActions,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().testTag("hifz_session")) {
        CelestialSky(Modifier.fillMaxSize(), glowCenter = Offset(0.5f, 0.35f))
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Header(state, actions.onClose)
            val ayah = state.ayah
            when {
                state.isDone -> Done(state, actions.onClose)

                ayah != null -> {
                    Ayah(ayah, state, pointer, Modifier.weight(1f))
                    Controls(state, actions)
                }
            }
        }
    }
}

@Composable
private fun Header(state: HifzSessionUiState, onClose: () -> Unit) {
    val colors = Celestial.colors
    Column {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Celestial.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphButton(CelestialIcons.Down, stringResource(Res.string.hifz_close), onClose)
            if (state.ayah != null) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    val kind = when (state.ayah.kind) {
                        HifzKind.NEW -> Res.string.hifz_kind_new
                        HifzKind.REVIEW -> Res.string.hifz_kind_review
                        HifzKind.AGAIN -> Res.string.hifz_kind_again
                    }
                    Eyebrow(stringResource(kind))
                    BasicText(
                        "${state.ayah.surahName} ${state.ayah.ref.surah}:${state.ayah.ref.ayah}",
                        style = Celestial.type.title.copy(color = colors.ink, textAlign = TextAlign.Center),
                        modifier = Modifier.semantics { heading() },
                    )
                }
                BasicText(
                    stringResource(Res.string.hifz_step, state.number, state.count),
                    style = Celestial.type.caption.copy(color = colors.inkMuted),
                    modifier = Modifier.padding(end = Celestial.spacing.md),
                )
            }
        }
        if (state.ayah != null) {
            ProgressLine(
                (state.number - 1f) / state.count,
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Celestial.spacing.gutter, vertical = Celestial.spacing.sm)
                    .height(Celestial.spacing.xs),
            )
        }
    }
}

/** The ayah, or, while it is recited, only what it follows on from. */
@Composable
private fun Ayah(ayah: HifzAyahUi, state: HifzSessionUiState, pointer: WordPointer, modifier: Modifier = Modifier) {
    val colors = Celestial.colors
    // Its own for each ayah and each time it is heard: every one starts at the top.
    val scroll = key(ayah, state.phase) { rememberScrollState() }
    FollowRecitation(Celestial.quran.title, scroll = scroll) { followed ->
        Column(
            modifier
                .fillMaxWidth()
                .then(followed.scrolling)
                .padding(horizontal = Celestial.spacing.gutter, vertical = Celestial.spacing.lg),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(
                stringResource(
                    when (state.phase) {
                        HifzPhase.LISTEN -> Res.string.hifz_listen_prompt
                        HifzPhase.RECITE -> Res.string.hifz_recite_prompt
                        HifzPhase.CHECK -> Res.string.hifz_check_prompt
                    },
                ),
                style = Celestial.type.headline.copy(color = colors.ink, textAlign = TextAlign.Center),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Spacer(Modifier.height(Celestial.spacing.xl))
            if (state.phase == HifzPhase.RECITE) {
                Cue(ayah, state.hinted)
            } else {
                RecitedArabicText(
                    ayah.arabic,
                    pointer,
                    Celestial.quran.title,
                    Modifier.fillMaxWidth().testTag("hifz_ayah"),
                    textAlign = TextAlign.Center,
                    keepCurrentLineInView = true,
                    topEdge = followed.topEdge,
                )
                val given = if (ayah.translation == null) Celestial.spacing.lg else 0.dp
                Spacer(Modifier.height(lowMarksRoom(Celestial.quran.title, given)))
                if (ayah.translation != null) {
                    BasicText(
                        ayah.translation,
                        style = Celestial.type.body.forTranslation(ayah.source).copy(
                            color = colors.inkMuted,
                            textAlign = TextAlign.Center,
                        ),
                    )
                    TranslationCredit(ayah.source?.credit, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** What to begin from: the ayah before, and the first word once asked for. */
@Composable
private fun Cue(ayah: HifzAyahUi, hinted: Boolean) {
    val colors = Celestial.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (ayah.before != null) {
            Eyebrow(stringResource(Res.string.hifz_after))
            Spacer(Modifier.height(Celestial.spacing.sm))
            BasicText(
                ayah.before,
                style = Celestial.quran.body.copy(color = colors.arabicUpcoming, textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Celestial.spacing.lg))
        }
        // Its line is there from the start, so nothing jumps when the word comes.
        BasicText(
            if (hinted) "${ayah.firstWord} …" else "…",
            style = Celestial.quran.title.copy(color = colors.arabic, textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(lowMarksRoom(Celestial.quran.title, given = Celestial.spacing.lg)))
    }
}

@Composable
private fun Controls(state: HifzSessionUiState, actions: HifzSessionActions) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Celestial.spacing.gutter, vertical = Celestial.spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Celestial.spacing.md),
    ) {
        when (state.phase) {
            HifzPhase.LISTEN -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Play(state, actions.onPlayPause)
                    Spacer(Modifier.width(Celestial.spacing.md))
                    BasicText(
                        stringResource(Res.string.hifz_repeats_option, state.repeats),
                        style = Celestial.type.title.copy(color = Celestial.colors.inkMuted),
                    )
                }
                PrimaryButton(
                    stringResource(Res.string.hifz_try),
                    actions.onHide,
                    Modifier.fillMaxWidth().testTag("hifz_hide"),
                )
            }

            HifzPhase.RECITE -> {
                Row {
                    if (!state.hinted) QuietButton(stringResource(Res.string.hifz_hint), actions.onHint)
                    QuietButton(stringResource(Res.string.hifz_listen_again), actions.onListenAgain)
                }
                PrimaryButton(
                    stringResource(Res.string.hifz_show),
                    actions.onShow,
                    Modifier.fillMaxWidth().testTag("hifz_show"),
                )
            }

            HifzPhase.CHECK -> {
                Play(state, actions.onPlayPause)
                Row(horizontalArrangement = Arrangement.spacedBy(Celestial.spacing.md)) {
                    GlassSurface(
                        Modifier
                            .weight(1f)
                            .clickable { actions.onMark(HifzMark.SHAKY) }
                            .testTag("hifz_shaky"),
                        radius = MARK_HEIGHT / 2,
                    ) {
                        Box(Modifier.fillMaxWidth().heightIn(min = MARK_HEIGHT), contentAlignment = Alignment.Center) {
                            BasicText(
                                stringResource(Res.string.hifz_shaky),
                                style = Celestial.type.title.copy(color = Celestial.colors.ink),
                            )
                        }
                    }
                    PrimaryButton(
                        stringResource(Res.string.hifz_solid),
                        { actions.onMark(HifzMark.SOLID) },
                        Modifier.weight(1f).testTag("hifz_solid"),
                    )
                }
            }
        }
    }
}

/** As tall as the gold button beside it. */
private val MARK_HEIGHT = 52.dp

@Composable
private fun Play(state: HifzSessionUiState, onClick: () -> Unit) = PlayButton(
    playing = state.isPlaying,
    label = stringResource(if (state.isPlaying) Res.string.hifz_pause else Res.string.hifz_play),
    onClick = onClick,
)

@Composable
private fun ColumnScope.Done(state: HifzSessionUiState, onClose: () -> Unit) {
    Spacer(Modifier.weight(1f))
    CenteredMessage(
        title = stringResource(Res.string.hifz_done_title),
        text = stringResource(Res.string.hifz_done_text, state.learned, state.reviewed),
        action = stringResource(Res.string.hifz_done_action),
        onAction = onClose,
        modifier = Modifier.testTag("hifz_done"),
    )
    Spacer(Modifier.weight(1f))
}

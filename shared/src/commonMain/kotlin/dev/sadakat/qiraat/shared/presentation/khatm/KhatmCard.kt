package dev.sadakat.qiraat.shared.presentation.khatm

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.khatm.KhatmStatus
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialIcons
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.kit.Glyph
import dev.sadakat.qiraat.shared.designsystem.kit.PlayButton
import dev.sadakat.qiraat.shared.designsystem.kit.ProgressLine
import dev.sadakat.qiraat.shared.presentation.components.countedText
import dev.sadakat.qiraat.shared.presentation.components.listenTime
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.khatm_day
import dev.sadakat.qiraat.shared.resources.khatm_day_late
import dev.sadakat.qiraat.shared.resources.khatm_done_text
import dev.sadakat.qiraat.shared.resources.khatm_done_title
import dev.sadakat.qiraat.shared.resources.khatm_goal_heard
import dev.sadakat.qiraat.shared.resources.khatm_left
import dev.sadakat.qiraat.shared.resources.khatm_name
import dev.sadakat.qiraat.shared.resources.khatm_offer_text
import dev.sadakat.qiraat.shared.resources.khatm_offer_title
import dev.sadakat.qiraat.shared.resources.khatm_pause
import dev.sadakat.qiraat.shared.resources.khatm_play
import dev.sadakat.qiraat.shared.resources.khatm_portion_apart
import dev.sadakat.qiraat.shared.resources.khatm_portion_apart_one
import dev.sadakat.qiraat.shared.resources.khatm_portion_done
import dev.sadakat.qiraat.shared.resources.khatm_portion_one_surah
import dev.sadakat.qiraat.shared.resources.khatm_portion_surahs
import dev.sadakat.qiraat.shared.resources.khatm_tomorrow
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** Home's Khatm: today's share of the plan, or, without a plan, the offer to make one. */
@Composable
fun KhatmCard(state: KhatmUiState, actions: KhatmActions, modifier: Modifier = Modifier) {
    val status = state.status
    when {
        state.isLoading -> Unit
        status == null -> Offer(actions.onOpenPlan, modifier)
        else -> Plan(state, status, actions, modifier)
    }
}

@Composable
private fun Offer(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    GlassSurface(
        modifier.fillMaxWidth().clickable(onClick = onOpen).testTag("khatm_offer"),
        radius = Celestial.shapes.tile,
    ) {
        Row(Modifier.padding(Celestial.spacing.lg), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                BasicText(
                    stringResource(Res.string.khatm_offer_title),
                    style = Celestial.type.title.copy(color = Celestial.colors.ink),
                )
                BasicText(
                    stringResource(Res.string.khatm_offer_text),
                    style = Celestial.type.caption.copy(color = Celestial.colors.inkMuted),
                )
            }
            Glyph(CelestialIcons.Chevron, tint = Celestial.colors.inkMuted, size = 20.dp)
        }
    }
}

@Composable
private fun Plan(state: KhatmUiState, status: KhatmStatus, actions: KhatmActions, modifier: Modifier = Modifier) {
    val colors = Celestial.colors
    GlassSurface(modifier.fillMaxWidth().clickable(onClick = actions.onOpenPlan).testTag("khatm_card")) {
        Column(Modifier.padding(Celestial.spacing.gutter)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(eyebrow(status))
                Spacer(Modifier.weight(1f))
                if (!status.isPortionHeard) {
                    BasicText(
                        stringResource(Res.string.khatm_left, listenTime(status.portionLeftMs)),
                        style = Celestial.type.caption.copy(color = colors.inkMuted),
                    )
                }
            }
            Spacer(Modifier.height(Celestial.spacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    BasicText(
                        title(state, status),
                        style = Celestial.type.title.copy(color = colors.ink),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    BasicText(
                        when {
                            status.isGoalHeard -> stringResource(Res.string.khatm_done_text)
                            status.isPortionHeard -> stringResource(Res.string.khatm_tomorrow)
                            else -> stringResource(Res.string.khatm_goal_heard, percent(status.goalHeard))
                        },
                        style = Celestial.type.caption.copy(color = colors.inkMuted),
                    )
                }
                if (!status.isPortionHeard) {
                    Spacer(Modifier.width(Celestial.spacing.lg))
                    PlayButton(
                        playing = state.isPlaying,
                        label = stringResource(if (state.isPlaying) Res.string.khatm_pause else Res.string.khatm_play),
                        onClick = actions.onPlayPause,
                    )
                }
            }
            Spacer(Modifier.height(Celestial.spacing.md))
            // The day's share while there is some left, then the whole goal.
            ProgressLine(
                if (status.isPortionHeard) status.goalHeard else status.portionHeard,
                Modifier.fillMaxWidth().height(Celestial.spacing.xs),
            )
        }
    }
}

@Composable
private fun eyebrow(status: KhatmStatus): String = when {
    status.isGoalHeard -> stringResource(Res.string.khatm_name)
    status.isOverdue -> stringResource(Res.string.khatm_day_late, status.day)
    else -> stringResource(Res.string.khatm_day, status.day, status.days)
}

/** What today's share is: "Al-Baqara 1–141", "Al-Baqara 253 – Aal-i-Imraan 92", or "Yaseen 1–83 and 2 more surahs". */
@Composable
private fun title(state: KhatmUiState, status: KhatmStatus): String {
    val first = status.first
    val last = status.last
    return when {
        first == null || last == null -> stringResource(Res.string.khatm_done_title)

        status.isPortionHeard -> stringResource(Res.string.khatm_portion_done)

        first.surah == last.surah -> stringResource(
            Res.string.khatm_portion_one_surah,
            state.surahName(first.surah),
            first.ayah,
            last.ayah,
        )

        !status.isUnbroken -> {
            val more = status.portion.size - 1
            countedText(
                more,
                Res.string.khatm_portion_apart_one,
                Res.string.khatm_portion_apart,
                state.surahName(first.surah),
                first.ayah,
                status.portion.first().to,
                more,
            )
        }

        else -> stringResource(
            Res.string.khatm_portion_surahs,
            state.surahName(first.surah),
            first.ayah,
            state.surahName(last.surah),
            last.ayah,
        )
    }
}

/** Never 100 before everything has been heard. */
private fun percent(heard: Float): Int =
    if (heard >= 1f) PERCENT else (heard * PERCENT).roundToInt().coerceAtMost(PERCENT - 1)

private const val PERCENT = 100

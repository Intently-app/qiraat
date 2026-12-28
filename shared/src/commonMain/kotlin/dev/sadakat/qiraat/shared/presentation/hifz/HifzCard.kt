package dev.sadakat.qiraat.shared.presentation.hifz

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.hifz.HifzDay
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialIcons
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.kit.Glyph
import dev.sadakat.qiraat.shared.designsystem.kit.GlyphButton
import dev.sadakat.qiraat.shared.designsystem.kit.PlayButton
import dev.sadakat.qiraat.shared.designsystem.kit.ProgressLine
import dev.sadakat.qiraat.shared.presentation.components.countedText
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.hifz_change_plan
import dev.sadakat.qiraat.shared.resources.hifz_day_done
import dev.sadakat.qiraat.shared.resources.hifz_goal_learned
import dev.sadakat.qiraat.shared.resources.hifz_new
import dev.sadakat.qiraat.shared.resources.hifz_new_and_revise
import dev.sadakat.qiraat.shared.resources.hifz_new_one
import dev.sadakat.qiraat.shared.resources.hifz_offer_text
import dev.sadakat.qiraat.shared.resources.hifz_offer_title
import dev.sadakat.qiraat.shared.resources.hifz_progress
import dev.sadakat.qiraat.shared.resources.hifz_start_day
import dev.sadakat.qiraat.shared.resources.hifz_to_revise
import dev.sadakat.qiraat.shared.resources.hifz_tomorrow
import org.jetbrains.compose.resources.stringResource

/** Home's memorising: what today asks for, or, without a plan, the offer to make one. */
@Composable
fun HifzCard(state: HifzUiState, actions: HifzActions, modifier: Modifier = Modifier) {
    val day = state.day
    when {
        state.isLoading -> Unit
        day == null -> Offer(actions.onOpenPlan, modifier)
        else -> Today(day, state.tomorrow, actions, modifier)
    }
}

@Composable
private fun Offer(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    GlassSurface(
        modifier.fillMaxWidth().clickable(onClick = onOpen).testTag("hifz_offer"),
        radius = Celestial.shapes.tile,
    ) {
        Row(Modifier.padding(Celestial.spacing.lg), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                BasicText(
                    stringResource(Res.string.hifz_offer_title),
                    style = Celestial.type.title.copy(color = Celestial.colors.ink),
                )
                BasicText(
                    stringResource(Res.string.hifz_offer_text),
                    style = Celestial.type.caption.copy(color = Celestial.colors.inkMuted),
                )
            }
            Glyph(CelestialIcons.Chevron, tint = Celestial.colors.inkMuted, size = 20.dp)
        }
    }
}

@Composable
private fun Today(day: HifzDay, tomorrow: HifzDay?, actions: HifzActions, modifier: Modifier = Modifier) {
    val colors = Celestial.colors
    val open = if (day.isDone) actions.onOpenPlan else actions.onOpenSession
    GlassSurface(modifier.fillMaxWidth().clickable(onClick = open).testTag("hifz_card")) {
        Column(Modifier.padding(Celestial.spacing.gutter)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(stringResource(Res.string.hifz_progress, day.begun, day.goal), Modifier.weight(1f))
                GlyphButton(
                    CelestialIcons.More,
                    stringResource(Res.string.hifz_change_plan),
                    actions.onOpenPlan,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    BasicText(
                        if (day.isDone) stringResource(Res.string.hifz_day_done) else asked(day),
                        style = Celestial.type.title.copy(color = colors.ink),
                    )
                    val below = when {
                        day.isGoalLearned -> stringResource(Res.string.hifz_goal_learned)

                        day.isDone && tomorrow?.isDone == false -> stringResource(
                            Res.string.hifz_tomorrow,
                            asked(tomorrow),
                        )

                        else -> null
                    }
                    if (below != null) {
                        BasicText(below, style = Celestial.type.caption.copy(color = colors.inkMuted))
                    }
                }
                if (!day.isDone) {
                    Spacer(Modifier.width(Celestial.spacing.lg))
                    PlayButton(
                        playing = false,
                        label = stringResource(Res.string.hifz_start_day),
                        onClick = actions.onOpenSession,
                    )
                }
            }
            Spacer(Modifier.height(Celestial.spacing.md))
            // The day's ayahs while there are some left, then the whole goal.
            ProgressLine(
                if (day.isDone) share(day.begun, day.goal) else share(day.done, day.done + day.left),
                Modifier.fillMaxWidth().height(Celestial.spacing.xs),
            )
        }
    }
}

private fun share(part: Int, all: Int): Float = if (all == 0) 1f else part.toFloat() / all

/** "3 new ayahs, 5 to revise", or only the one there is. */
@Composable
private fun asked(day: HifzDay): String {
    val new = countedText(day.new.size, Res.string.hifz_new_one, Res.string.hifz_new, day.new.size)
    val review = stringResource(Res.string.hifz_to_revise, day.review.size)
    return when {
        day.review.isEmpty() -> new
        day.new.isEmpty() -> review
        else -> stringResource(Res.string.hifz_new_and_revise, new, review)
    }
}

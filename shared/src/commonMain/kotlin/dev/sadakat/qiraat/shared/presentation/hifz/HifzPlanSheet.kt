package dev.sadakat.qiraat.shared.presentation.hifz

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.sadakat.qiraat.core.domain.hifz.HifzPlan
import dev.sadakat.qiraat.core.domain.hifz.HifzSchedule
import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialSheet
import dev.sadakat.qiraat.shared.designsystem.kit.PillTabs
import dev.sadakat.qiraat.shared.designsystem.kit.PrimaryButton
import dev.sadakat.qiraat.shared.designsystem.kit.QuietButton
import dev.sadakat.qiraat.shared.designsystem.kit.Stepper
import dev.sadakat.qiraat.shared.designsystem.kit.ToggleRow
import dev.sadakat.qiraat.shared.presentation.components.countedText
import dev.sadakat.qiraat.shared.presentation.khatm.GoalChoice
import dev.sadakat.qiraat.shared.presentation.khatm.GoalKind
import dev.sadakat.qiraat.shared.presentation.khatm.KhatmDraft
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.hifz_choose_surahs
import dev.sadakat.qiraat.shared.resources.hifz_days_to_learn
import dev.sadakat.qiraat.shared.resources.hifz_days_to_learn_one
import dev.sadakat.qiraat.shared.resources.hifz_days_to_learn_one_day
import dev.sadakat.qiraat.shared.resources.hifz_edit_title
import dev.sadakat.qiraat.shared.resources.hifz_end
import dev.sadakat.qiraat.shared.resources.hifz_end_confirm
import dev.sadakat.qiraat.shared.resources.hifz_end_text
import dev.sadakat.qiraat.shared.resources.hifz_keep
import dev.sadakat.qiraat.shared.resources.hifz_last_first
import dev.sadakat.qiraat.shared.resources.hifz_last_first_detail
import dev.sadakat.qiraat.shared.resources.hifz_new_per_day
import dev.sadakat.qiraat.shared.resources.hifz_new_title
import dev.sadakat.qiraat.shared.resources.hifz_repeats
import dev.sadakat.qiraat.shared.resources.hifz_repeats_option
import dev.sadakat.qiraat.shared.resources.hifz_revision_a_day
import dev.sadakat.qiraat.shared.resources.hifz_save
import dev.sadakat.qiraat.shared.resources.hifz_start
import org.jetbrains.compose.resources.stringResource

/** Making a memorising plan, or changing the one there is. */
@Composable
fun HifzPlanSheet(
    state: HifzUiState,
    onSave: (HifzChoice) -> Unit,
    onEnd: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CelestialSheet(onDismiss, modifier.testTag("hifz_sheet")) {
        HifzPlanSheetContent(state, onSave, onEnd, onDone = onDismiss)
    }
}

/** What [HifzPlanSheet] holds. */
@Composable
internal fun ColumnScope.HifzPlanSheetContent(
    state: HifzUiState,
    onSave: (HifzChoice) -> Unit,
    onEnd: () -> Unit,
    onDone: () -> Unit,
) {
    val plan = state.plan
    // Most begin with the last juz.
    var draft by remember { mutableStateOf(plan?.let { KhatmDraft.of(it.goal) } ?: KhatmDraft(GoalKind.JUZ)) }
    var newPerDay by remember { mutableIntStateOf(plan?.newPerDay ?: DEFAULT_NEW) }
    var repeats by remember { mutableIntStateOf(plan?.repeats ?: DEFAULT_REPEATS) }
    var lastFirst by remember { mutableStateOf(plan?.lastSurahFirst ?: true) }
    var ending by remember { mutableStateOf(false) }
    if (ending) {
        EndPlan(
            onEnd = {
                onEnd()
                onDone()
            },
            onKeep = { ending = false },
        )
        return
    }
    Heading(stringResource(if (state.hasPlan) Res.string.hifz_edit_title else Res.string.hifz_new_title))
    Spacer(Modifier.height(Celestial.spacing.lg))
    GoalChoice(draft, state.surahs, onChange = { draft = it })
    Spacer(Modifier.height(Celestial.spacing.md))
    Stepper(stringResource(Res.string.hifz_new_per_day), newPerDay, HifzPlan.NEW_PER_DAY, onChange = { newPerDay = it })
    BasicText(
        stringResource(Res.string.hifz_repeats),
        style = Celestial.type.title.copy(color = Celestial.colors.ink),
        modifier = Modifier.padding(vertical = Celestial.spacing.sm),
    )
    PillTabs(
        options = REPEATS,
        selected = repeats,
        onSelect = { repeats = it },
        label = { stringResource(Res.string.hifz_repeats_option, it) },
        modifier = Modifier.fillMaxWidth(),
    )
    ToggleRow(
        stringResource(Res.string.hifz_last_first),
        checked = lastFirst,
        onCheckedChange = { lastFirst = it },
        detail = stringResource(Res.string.hifz_last_first_detail),
    )
    val goal = draft.goal
    BasicText(
        if (goal == null) stringResource(Res.string.hifz_choose_surahs) else daysToLearn(goal, newPerDay),
        style = Celestial.type.body.copy(color = Celestial.colors.inkMuted),
    )
    Spacer(Modifier.height(Celestial.spacing.lg))
    if (goal != null) {
        PrimaryButton(
            stringResource(if (state.hasPlan) Res.string.hifz_save else Res.string.hifz_start),
            onClick = {
                onSave(HifzChoice(goal, newPerDay, repeats, lastFirst))
                onDone()
            },
            modifier = Modifier.fillMaxWidth().testTag("hifz_save"),
        )
    }
    if (state.hasPlan) {
        QuietButton(stringResource(Res.string.hifz_end), onClick = {
            ending = true
        }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
internal fun daysToLearn(goal: KhatmGoal, newPerDay: Int): String {
    val ayahs = remember(goal) { goal.ayahs.size }
    val days = HifzSchedule.daysToLearn(ayahs, newPerDay)
    val learnt = countedText(
        ayahs,
        Res.string.hifz_days_to_learn_one,
        if (days == 1) Res.string.hifz_days_to_learn_one_day else Res.string.hifz_days_to_learn,
        ayahs,
        days,
    )
    val revision = HifzSchedule.mostToRevise(ayahs, newPerDay)
    return if (revision == 0) learnt else "$learnt " + stringResource(Res.string.hifz_revision_a_day, revision)
}

@Composable
private fun Heading(text: String) {
    BasicText(
        text,
        style = Celestial.type.headline.copy(color = Celestial.colors.ink),
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun ColumnScope.EndPlan(onEnd: () -> Unit, onKeep: () -> Unit) {
    Heading(stringResource(Res.string.hifz_end))
    Spacer(Modifier.height(Celestial.spacing.sm))
    BasicText(
        stringResource(Res.string.hifz_end_text),
        style = Celestial.type.body.copy(color = Celestial.colors.inkMuted),
    )
    Spacer(Modifier.height(Celestial.spacing.lg))
    Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
        QuietButton(stringResource(Res.string.hifz_keep), onClick = onKeep)
        PrimaryButton(stringResource(Res.string.hifz_end_confirm), onClick = onEnd)
    }
}

private const val DEFAULT_NEW = 3
private const val DEFAULT_REPEATS = 5
private val REPEATS = listOf(3, 5, 10, 20)

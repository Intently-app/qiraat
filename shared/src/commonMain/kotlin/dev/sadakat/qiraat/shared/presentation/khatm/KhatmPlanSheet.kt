package dev.sadakat.qiraat.shared.presentation.khatm

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.domain.khatm.KhatmPlan
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialSheet
import dev.sadakat.qiraat.shared.designsystem.kit.PillTabs
import dev.sadakat.qiraat.shared.designsystem.kit.PrimaryButton
import dev.sadakat.qiraat.shared.designsystem.kit.QuietButton
import dev.sadakat.qiraat.shared.designsystem.kit.SheetAction
import dev.sadakat.qiraat.shared.designsystem.kit.Stepper
import dev.sadakat.qiraat.shared.presentation.components.listenTime
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.khatm_choose_surahs
import dev.sadakat.qiraat.shared.resources.khatm_daily
import dev.sadakat.qiraat.shared.resources.khatm_days
import dev.sadakat.qiraat.shared.resources.khatm_days_from_today
import dev.sadakat.qiraat.shared.resources.khatm_edit_title
import dev.sadakat.qiraat.shared.resources.khatm_end
import dev.sadakat.qiraat.shared.resources.khatm_end_confirm
import dev.sadakat.qiraat.shared.resources.khatm_end_text
import dev.sadakat.qiraat.shared.resources.khatm_goal_juz
import dev.sadakat.qiraat.shared.resources.khatm_goal_quran
import dev.sadakat.qiraat.shared.resources.khatm_goal_surahs
import dev.sadakat.qiraat.shared.resources.khatm_juz_from
import dev.sadakat.qiraat.shared.resources.khatm_juz_to
import dev.sadakat.qiraat.shared.resources.khatm_keep
import dev.sadakat.qiraat.shared.resources.khatm_new_title
import dev.sadakat.qiraat.shared.resources.khatm_save
import dev.sadakat.qiraat.shared.resources.khatm_start
import org.jetbrains.compose.resources.stringResource

internal enum class GoalKind { QURAN, JUZ, SURAHS }

/** What the sheet's choices come to; the goal is null while no surah is chosen. */
internal data class KhatmDraft(
    val kind: GoalKind = GoalKind.QURAN,
    val juz: IntRange = QuranMeta.JUZ_COUNT..QuranMeta.JUZ_COUNT,
    val surahs: Set<Int> = emptySet(),
) {
    val goal: KhatmGoal?
        get() = when (kind) {
            GoalKind.QURAN -> KhatmGoal.WholeQuran
            GoalKind.JUZ -> KhatmGoal.JuzRange(juz.first, juz.last)
            GoalKind.SURAHS -> surahs.takeIf { it.isNotEmpty() }?.let(KhatmGoal::Surahs)
        }

    /** The juz range always runs forward: moving one end past the other takes it along. */
    fun juzFrom(from: Int) = copy(juz = from..maxOf(from, juz.last))

    fun juzTo(to: Int) = copy(juz = minOf(to, juz.first)..to)

    fun toggled(surah: Int) = copy(surahs = if (surah in surahs) surahs - surah else surahs + surah)

    companion object {
        fun of(goal: KhatmGoal?): KhatmDraft = when (goal) {
            null, KhatmGoal.WholeQuran -> KhatmDraft()
            is KhatmGoal.JuzRange -> KhatmDraft(GoalKind.JUZ, juz = goal.from..goal.to)
            is KhatmGoal.Surahs -> KhatmDraft(GoalKind.SURAHS, surahs = goal.numbers)
        }
    }
}

/**
 * Making a plan, or changing the one there is: what to hear, in how many days, and what that asks of a
 * day. [dailyMs] is how long a day of a goal takes, null until it is known.
 */
@Composable
fun KhatmPlanSheet(
    state: KhatmUiState,
    dailyMs: @Composable (goal: KhatmGoal, days: Int) -> Long?,
    onSave: (goal: KhatmGoal, days: Int) -> Unit,
    onEnd: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CelestialSheet(onDismiss, modifier.testTag("khatm_sheet")) {
        KhatmPlanSheetContent(state, dailyMs, onSave, onEnd, onDone = onDismiss)
    }
}

/** What [KhatmPlanSheet] holds. */
@Composable
internal fun ColumnScope.KhatmPlanSheetContent(
    state: KhatmUiState,
    dailyMs: @Composable (goal: KhatmGoal, days: Int) -> Long?,
    onSave: (goal: KhatmGoal, days: Int) -> Unit,
    onEnd: () -> Unit,
    onDone: () -> Unit,
) {
    var draft by remember { mutableStateOf(KhatmDraft.of(state.goal)) }
    var days by remember { mutableIntStateOf(state.daysToOffer()) }
    var ending by remember { mutableStateOf(false) }
    val goal = draft.goal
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
    Heading(stringResource(if (state.hasPlan) Res.string.khatm_edit_title else Res.string.khatm_new_title))
    Spacer(Modifier.height(Celestial.spacing.lg))
    GoalChoice(draft, state.surahs, onChange = { draft = it })
    Spacer(Modifier.height(Celestial.spacing.lg))
    Stepper(
        label = stringResource(if (state.hasPlan) Res.string.khatm_days_from_today else Res.string.khatm_days),
        value = days,
        range = 1..KhatmPlan.MAX_DAYS,
        onChange = { days = it },
    )
    PillTabs(
        options = USUAL_DAYS,
        selected = days,
        onSelect = { days = it },
        label = { it.toString() },
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(Celestial.spacing.sm))
    val daily = goal?.let { dailyMs(it, days) }
    BasicText(
        when {
            goal == null -> stringResource(Res.string.khatm_choose_surahs)

            // Its line stays, so nothing jumps as it arrives.
            daily == null -> " "

            else -> stringResource(Res.string.khatm_daily, listenTime(daily))
        },
        style = Celestial.type.body.copy(color = Celestial.colors.inkMuted),
    )
    Spacer(Modifier.height(Celestial.spacing.lg))
    if (goal != null) {
        PrimaryButton(
            stringResource(if (state.hasPlan) Res.string.khatm_save else Res.string.khatm_start),
            onClick = {
                onSave(goal, days)
                onDone()
            },
            modifier = Modifier.fillMaxWidth().testTag("khatm_save"),
        )
    }
    if (state.hasPlan) {
        QuietButton(
            stringResource(Res.string.khatm_end),
            onClick = { ending = true },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A new plan is offered as a month; a plan is changed from the days it has left. */
private fun KhatmUiState.daysToOffer(): Int =
    status?.let { (it.days - it.day + 1).coerceAtLeast(1) }?.takeIf { status.first != null } ?: DEFAULT_DAYS

@Composable
private fun Heading(text: String) {
    BasicText(text, style = Celestial.type.headline.copy(color = Celestial.colors.ink))
}

@Composable
private fun ColumnScope.EndPlan(onEnd: () -> Unit, onKeep: () -> Unit) {
    Heading(stringResource(Res.string.khatm_end))
    Spacer(Modifier.height(Celestial.spacing.sm))
    BasicText(
        stringResource(Res.string.khatm_end_text),
        style = Celestial.type.body.copy(color = Celestial.colors.inkMuted),
    )
    Spacer(Modifier.height(Celestial.spacing.lg))
    Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
        QuietButton(stringResource(Res.string.khatm_keep), onClick = onKeep)
        PrimaryButton(stringResource(Res.string.khatm_end_confirm), onClick = onEnd)
    }
}

/** What a plan is about: the whole Quran, some juz, or chosen surahs. */
@Composable
internal fun GoalChoice(draft: KhatmDraft, surahs: List<Surah>, onChange: (KhatmDraft) -> Unit) {
    val labels = mapOf(
        GoalKind.QURAN to Res.string.khatm_goal_quran,
        GoalKind.JUZ to Res.string.khatm_goal_juz,
        GoalKind.SURAHS to Res.string.khatm_goal_surahs,
    )
    Column {
        PillTabs(
            options = GoalKind.entries,
            selected = draft.kind,
            onSelect = { onChange(draft.copy(kind = it)) },
            label = { stringResource(labels.getValue(it)) },
            modifier = Modifier.fillMaxWidth(),
        )
        when (draft.kind) {
            GoalKind.QURAN -> Unit

            GoalKind.JUZ -> {
                Spacer(Modifier.height(Celestial.spacing.md))
                val all = 1..QuranMeta.JUZ_COUNT
                Stepper(stringResource(Res.string.khatm_juz_from), draft.juz.first, all, {
                    onChange(draft.juzFrom(it))
                })
                Stepper(stringResource(Res.string.khatm_juz_to), draft.juz.last, all, { onChange(draft.juzTo(it)) })
            }

            GoalKind.SURAHS -> LazyColumn(
                state = rememberLazyListState((draft.surahs.minOrNull() ?: 1) - 1),
                modifier = Modifier.heightIn(max = SURAH_LIST_HEIGHT).padding(top = Celestial.spacing.sm),
            ) {
                items(surahs, key = { it.number }) { surah ->
                    SheetAction(
                        "${surah.number}. ${surah.nameEnglish}",
                        onClick = { onChange(draft.toggled(surah.number)) },
                        selected = surah.number in draft.surahs,
                        modifier = Modifier
                            .testTag("khatm_surah_${surah.number}")
                            .semantics { selected = surah.number in draft.surahs },
                    )
                }
            }
        }
    }
}

private const val DEFAULT_DAYS = 30
private val USUAL_DAYS = listOf(7, 15, 30, 60, 90)
private val SURAH_LIST_HEIGHT = 260.dp

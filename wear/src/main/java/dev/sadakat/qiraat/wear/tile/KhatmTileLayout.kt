package dev.sadakat.qiraat.wear.tile

import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.ModifiersBuilders.Clickable
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.material3.textDataCard
import androidx.wear.protolayout.material3.textEdgeButton
import androidx.wear.protolayout.modifiers.LayoutModifier
import androidx.wear.protolayout.modifiers.contentDescription
import androidx.wear.protolayout.types.layoutString
import dev.sadakat.qiraat.core.domain.khatm.KhatmStatus

/** The Khatm tile's words, resolved from resources by the service. */
class KhatmTileLabels(
    val name: String,
    val noPlan: String,
    val outOfTouch: String,
    val portionHeard: String,
    val goalHeard: String,
    val open: String,
    val play: String,
    /** "Day 3 of 30". */
    val day: (KhatmStatus) -> String,
    /** "Al-Baqara 142–202". */
    val portion: (KhatmStatus) -> String,
    /** "1 h 14 min left". */
    val left: (KhatmStatus) -> String,
    /** "8% of your Khatm heard". */
    val heard: (KhatmStatus) -> String,
)

/** Today's portion and one tap to play it; without one, a sentence that says why. */
fun MaterialScope.khatmTileLayout(
    state: KhatmTileState,
    labels: KhatmTileLabels,
    open: Clickable,
    play: Clickable,
): LayoutElement = when (state) {
    KhatmTileState.NoPlan -> sentence(labels, labels.noPlan, open)

    KhatmTileState.OutOfTouch -> sentence(labels, labels.outOfTouch, open)

    KhatmTileState.PortionHeard -> sentence(labels, labels.portionHeard, open)

    KhatmTileState.GoalHeard -> sentence(labels, labels.goalHeard, open)

    is KhatmTileState.Portion -> primaryLayout(
        titleSlot = { text(labels.day(state.status).layoutString) },
        mainSlot = {
            val portion = labels.portion(state.status)
            val left = labels.left(state.status)
            textDataCard(
                onClick = play,
                title = { text(portion.layoutString, typography = Typography.TITLE_MEDIUM, maxLines = 2) },
                content = { text(left.layoutString) },
                secondaryText = { text(labels.heard(state.status).layoutString) },
                width = expand(),
                height = expand(),
                modifier = LayoutModifier.contentDescription("$portion, $left"),
            )
        },
        bottomSlot = { textEdgeButton(onClick = play) { text(labels.play.layoutString) } },
    )
}

private fun MaterialScope.sentence(labels: KhatmTileLabels, sentence: String, open: Clickable) = primaryLayout(
    titleSlot = { text(labels.name.layoutString) },
    mainSlot = { text(sentence.layoutString, typography = Typography.BODY_MEDIUM, maxLines = 4) },
    bottomSlot = { textEdgeButton(onClick = open) { text(labels.open.layoutString) } },
)

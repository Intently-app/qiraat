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
import androidx.wear.protolayout.modifiers.padding
import androidx.wear.protolayout.types.layoutString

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
            val heard = labels.heard(state.status)
            textDataCard(
                onClick = play,
                title = { text(portion.layoutString, typography = Typography.TITLE_MEDIUM, maxLines = 2) },
                content = { text(left.layoutString, typography = Typography.BODY_SMALL) },
                // A small watch has room for the portion and the time only; the title says how far the plan is.
                secondaryText = if (deviceConfiguration.screenHeightDp < ROOMY_DP) {
                    null
                } else {
                    { text(heard.layoutString) }
                },
                width = expand(),
                height = expand(),
                modifier = LayoutModifier.contentDescription("$portion, $left, $heard"),
                contentPadding = padding(horizontal = CARD_PADDING_DP, vertical = CARD_PADDING_DP),
            )
        },
        bottomSlot = { textEdgeButton(onClick = play) { text(labels.play.layoutString) } },
    )
}

private fun MaterialScope.sentence(labels: KhatmTileLabels, sentence: String, open: Clickable) = primaryLayout(
    titleSlot = { text(labels.name.layoutString) },
    mainSlot = {
        text(sentence.layoutString, typography = Typography.BODY_MEDIUM, color = colorScheme.onSurface, maxLines = 4)
    },
    bottomSlot = { textEdgeButton(onClick = open) { text(labels.open.layoutString) } },
)

private const val ROOMY_DP = 210
private const val CARD_PADDING_DP = 10f

package dev.sadakat.qiraat.shared.presentation.speakers

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import dev.sadakat.qiraat.core.domain.player.Speaker
import dev.sadakat.qiraat.core.domain.player.SpeakerInUse
import dev.sadakat.qiraat.core.domain.player.Speakers
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialSheet
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.SheetAction
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.speakers_connecting
import dev.sadakat.qiraat.shared.resources.speakers_hint
import dev.sadakat.qiraat.shared.resources.speakers_looking
import dev.sadakat.qiraat.shared.resources.speakers_playing_on
import dev.sadakat.qiraat.shared.resources.speakers_this_phone
import dev.sadakat.qiraat.shared.resources.speakers_title
import org.jetbrains.compose.resources.stringResource

/** Where the recitation plays: this phone, or one of the [speakers], looked for while the sheet is open. */
@Composable
fun SpeakersSheet(speakers: Speakers, onDismiss: () -> Unit) {
    val found by speakers.found.collectAsState()
    val inUse by speakers.inUse.collectAsState()
    LaunchedEffect(speakers) { speakers.look() }
    CelestialSheet(onDismiss = onDismiss) {
        SpeakersSheetContent(
            found,
            inUse,
            onUse = {
                speakers.use(it)
                onDismiss()
            },
            onLeave = {
                speakers.leave()
                onDismiss()
            },
        )
    }
}

@Composable
internal fun SpeakersSheetContent(
    found: List<Speaker>,
    inUse: SpeakerInUse?,
    onUse: (Speaker) -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.testTag("speakers")) {
        Eyebrow(stringResource(Res.string.speakers_title))
        Spacer(Modifier.height(Celestial.spacing.sm))
        SheetAction(stringResource(Res.string.speakers_this_phone), onClick = onLeave, selected = inUse == null)
        // One in use stays listed even when it isn't found just now.
        (listOfNotNull(inUse?.speaker) + found).distinctBy { it.id }.sortedBy { it.name }.forEach { speaker ->
            SheetAction(speaker.name, onClick = { onUse(speaker) }, selected = speaker.id == inUse?.speaker?.id)
        }
        if (found.isEmpty()) {
            val padding = Modifier.padding(horizontal = Celestial.spacing.md)
            Spacer(Modifier.height(Celestial.spacing.sm))
            BasicText(
                stringResource(Res.string.speakers_looking),
                padding,
                style = Celestial.type.body.copy(color = Celestial.colors.ink),
            )
            Spacer(Modifier.height(Celestial.spacing.xs))
            BasicText(
                stringResource(Res.string.speakers_hint),
                padding,
                style = Celestial.type.caption.copy(color = Celestial.colors.inkMuted),
            )
        }
    }
}

/** "On Kitchen", or that it is being connected to; read out when it changes. */
@Composable
internal fun SpeakerLine(inUse: SpeakerInUse, modifier: Modifier = Modifier) {
    BasicText(
        stringResource(
            if (inUse.ready) Res.string.speakers_playing_on else Res.string.speakers_connecting,
            inUse.speaker.name,
        ),
        modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = Celestial.type.caption.copy(color = Celestial.colors.accent),
    )
}

package dev.sadakat.qiraat.shared.presentation.stories

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.stories.ScenePicture
import dev.sadakat.qiraat.core.domain.stories.Story
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialIcons
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.kit.Glyph
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.stories_offer
import dev.sadakat.qiraat.shared.resources.stories_title
import dev.sadakat.qiraat.shared.resources.stories_unreviewed
import org.jetbrains.compose.resources.stringResource

/** The way into [story] from Home: its ship, its name, and that it is told by the ayahs. */
@Composable
internal fun StoryCard(story: Story, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = Celestial.colors
    GlassSurface(modifier.fillMaxWidth().clickable(onClick = onOpen).testTag("story_card")) {
        Row(Modifier.padding(Celestial.spacing.lg), verticalAlignment = Alignment.CenterVertically) {
            SceneDrawing(
                ScenePicture.SHIP,
                touched = 0,
                modifier = Modifier.size(88.dp).clip(RoundedCornerShape(Celestial.shapes.tile)),
            )
            Spacer(Modifier.width(Celestial.spacing.lg))
            Column(Modifier.weight(1f)) {
                Eyebrow(stringResource(Res.string.stories_title))
                BasicText(stringResource(story.title), style = Celestial.type.title.copy(color = colors.ink))
                BasicText(
                    stringResource(Res.string.stories_offer, story.scenes.size),
                    style = Celestial.type.caption.copy(color = colors.inkMuted),
                )
                BasicText(
                    stringResource(Res.string.stories_unreviewed),
                    style = Celestial.type.caption.copy(color = colors.accent),
                )
            }
            Glyph(CelestialIcons.Chevron, tint = colors.inkMuted, size = 20.dp)
        }
    }
}

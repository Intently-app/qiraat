package dev.sadakat.qiraat.shared.presentation.hadith

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.hadith.HadithLanguage
import dev.sadakat.qiraat.core.domain.hadith.HadithTitle
import dev.sadakat.qiraat.core.domain.hadith.HadithTopic
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialIcons
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.kit.Glyph
import dev.sadakat.qiraat.shared.designsystem.kit.GlyphButton
import dev.sadakat.qiraat.shared.designsystem.kit.KeyboardAwayOnDrag
import dev.sadakat.qiraat.shared.presentation.components.CenteredMessage
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.hadith_back
import dev.sadakat.qiraat.shared.resources.hadith_count
import dev.sadakat.qiraat.shared.resources.hadith_failed_text
import dev.sadakat.qiraat.shared.resources.hadith_failed_title
import dev.sadakat.qiraat.shared.resources.hadith_loading
import dev.sadakat.qiraat.shared.resources.hadith_offer
import dev.sadakat.qiraat.shared.resources.hadith_title
import dev.sadakat.qiraat.shared.resources.hadith_try_again
import dev.sadakat.qiraat.shared.resources.hadith_unreviewed
import org.jetbrains.compose.resources.stringResource

/** The frame of the hadith's screens: the sky, a way back, and [content] scrolling under it. */
@Composable
internal fun HadithFrame(
    tag: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val list = rememberLazyListState()
    KeyboardAwayOnDrag(list)
    Box(modifier.fillMaxSize().testTag(tag)) {
        CelestialSky(Modifier.fillMaxSize(), glowCenter = Offset(0.15f, 0.05f))
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("${tag}_list"),
            state = list,
            contentPadding = PaddingValues(
                top = safe.calculateTopPadding() + Celestial.spacing.md,
                bottom = safe.calculateBottomPadding() + Celestial.spacing.xl,
                start = Celestial.spacing.gutter,
                end = Celestial.spacing.gutter,
            ),
            verticalArrangement = Arrangement.spacedBy(Celestial.spacing.md),
        ) {
            item(key = "back") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    GlyphButton(CelestialIcons.Back, stringResource(Res.string.hadith_back), onBack)
                    Row { actions() }
                }
            }
            content()
        }
    }
}

/** In place of what isn't here: that it is coming, or that it couldn't be had and may be tried again. */
internal fun LazyListScope.fetching(fetch: Fetch, onRetry: () -> Unit) {
    if (fetch == Fetch.HERE) return
    item(key = "fetching") {
        if (fetch == Fetch.LOADING) {
            BasicText(
                stringResource(Res.string.hadith_loading),
                style = Celestial.type.body.copy(color = Celestial.colors.inkMuted, textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth().padding(vertical = Celestial.spacing.xxl),
            )
        } else {
            CenteredMessage(
                title = stringResource(Res.string.hadith_failed_title),
                text = stringResource(Res.string.hadith_failed_text),
                action = stringResource(Res.string.hadith_try_again),
                onAction = onRetry,
                modifier = Modifier.testTag("hadith_failed"),
            )
        }
    }
}

internal fun LazyListScope.topicRows(topics: List<HadithTopic>, onOpen: (HadithTopic) -> Unit) =
    items(topics, key = { "topic_${it.id}" }) { topic ->
        LinkRow(onClick = { onOpen(topic) }, Modifier.testTag("hadith_topic_${topic.id}")) {
            BasicText(topic.name, style = Celestial.type.label.copy(color = Celestial.colors.ink))
            BasicText(
                stringResource(Res.string.hadith_count, topic.count),
                style = Celestial.type.caption.copy(color = Celestial.colors.inkMuted),
            )
        }
    }

internal fun LazyListScope.titleRows(titles: List<HadithTitle>, language: HadithLanguage, onOpen: (id: Int) -> Unit) =
    items(titles, key = { "hadith_${it.id}" }) { title ->
        LinkRow(onClick = { onOpen(title.id) }, Modifier.testTag("hadith_${title.id}")) {
            Beginning(title.title, Celestial.type.body.copy(color = Celestial.colors.ink), TITLE_LINES)
            val reference = hadithReferenceText(title.id, language)
            if (reference.isNotEmpty()) {
                Spacer(Modifier.height(Celestial.spacing.xs))
                BasicText(reference, style = Celestial.type.caption.copy(color = Celestial.colors.inkMuted))
            }
        }
    }

internal const val TITLE_LINES = 4

/**
 * How [text] begins: as many whole words as [maxLines] hold, and "…" if it goes on. A cut within a word could fall
 * within the name of Allah. A screen reader reads all of it.
 */
@Composable
internal fun Beginning(text: String, style: TextStyle, maxLines: Int, modifier: Modifier = Modifier) {
    var end by remember(text, style, maxLines) { mutableIntStateOf(text.length) }
    BasicText(
        if (end < text.length) text.take(end) + GOES_ON else text,
        style = style,
        maxLines = maxLines,
        onTextLayout = { layout ->
            if (layout.hasVisualOverflow && end > 0) {
                val fits = layout.getLineEnd(maxLines - 1, visibleEnd = true)
                end = if (fits < end) fits else text.lastIndexOf(' ', end - 1).coerceAtLeast(0)
            }
        },
        modifier = modifier.clearAndSetSemantics { this.text = AnnotatedString(text) },
    )
}

/** Stays on the line of the word before it. */
private const val GOES_ON = "\u00A0…"

/** A pane that opens something: [content], and a chevron after it. */
@Composable
private fun LinkRow(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    GlassSurface(modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            Modifier.padding(horizontal = Celestial.spacing.gutter, vertical = Celestial.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) { content() }
            Spacer(Modifier.width(Celestial.spacing.md))
            Glyph(CelestialIcons.Chevron, tint = Celestial.colors.inkMuted, size = 20.dp)
        }
    }
}

/** The way to the hadith from Home. */
@Composable
internal fun HadithCard(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    LinkRow(onOpen, modifier.testTag("hadith_card")) {
        Eyebrow(stringResource(Res.string.hadith_title))
        Spacer(Modifier.height(Celestial.spacing.xs))
        BasicText(
            stringResource(Res.string.hadith_offer),
            style = Celestial.type.label.copy(color = Celestial.colors.ink),
        )
        BasicText(
            stringResource(Res.string.hadith_unreviewed),
            style = Celestial.type.caption.copy(color = Celestial.colors.accent),
        )
    }
}

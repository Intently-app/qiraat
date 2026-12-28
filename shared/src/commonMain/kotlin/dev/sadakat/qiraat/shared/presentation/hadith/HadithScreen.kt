package dev.sadakat.qiraat.shared.presentation.hadith

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import dev.sadakat.qiraat.core.domain.hadith.Hadith
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.kit.SearchField
import dev.sadakat.qiraat.shared.presentation.components.CenteredMessage
import dev.sadakat.qiraat.shared.presentation.components.ScreenHeader
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.hadith_graded
import dev.sadakat.qiraat.shared.resources.hadith_nothing_text
import dev.sadakat.qiraat.shared.resources.hadith_nothing_title
import dev.sadakat.qiraat.shared.resources.hadith_search
import dev.sadakat.qiraat.shared.resources.hadith_source
import dev.sadakat.qiraat.shared.resources.hadith_title
import dev.sadakat.qiraat.shared.resources.hadith_today
import dev.sadakat.qiraat.shared.resources.hadith_topics
import org.jetbrains.compose.resources.stringResource

private const val TODAY_ARABIC_LINES = 3

/** The hadith's front page: a search, one for today, and the topics; or what the search found. */
@Composable
fun HadithScreen(state: HadithUiState, actions: HadithActions, modifier: Modifier = Modifier) {
    HadithFrame("hadith", actions.onBack, modifier) {
        item(key = "header") {
            ScreenHeader(stringResource(Res.string.hadith_title), subtitle = stringResource(Res.string.hadith_source))
        }
        item(key = "search") {
            SearchField(
                state.query,
                actions.onQueryChange,
                stringResource(Res.string.hadith_search),
                Modifier.fillMaxWidth().testTag("hadith_search"),
            )
        }
        if (state.isSearching) {
            fetching(state.searchFetch, actions.onRetry)
            titleRows(state.results, actions.onOpenHadith)
            if (state.searchFetch == Fetch.HERE && state.results.isEmpty()) {
                item(key = "nothing") {
                    CenteredMessage(
                        stringResource(Res.string.hadith_nothing_title),
                        stringResource(Res.string.hadith_nothing_text),
                    )
                }
            }
        } else {
            fetching(state.topicsFetch, actions.onRetry)
            state.today?.let { today ->
                item(key = "today") { TodayCard(today, onOpen = { actions.onOpenHadith(today.id) }) }
            }
            if (state.topics.isNotEmpty()) {
                item(key = "topics") { Section(stringResource(Res.string.hadith_topics)) }
                topicRows(state.topics, actions.onOpenTopic)
            }
        }
    }
}

/** A topic: the narrower topics within it, then every hadith it holds. */
@Composable
fun HadithTopicScreen(state: HadithTopicUiState, actions: HadithActions, modifier: Modifier = Modifier) {
    HadithFrame("hadith_topic", actions.onBack, modifier) {
        if (state.name.isNotEmpty()) item(key = "header") { ScreenHeader(state.name) }
        fetching(state.fetch, actions.onRetry)
        topicRows(state.topics, actions.onOpenTopic)
        if (state.topics.isNotEmpty() && state.titles.isNotEmpty()) {
            item(key = "all") { Section(stringResource(Res.string.hadith_title)) }
        }
        titleRows(state.titles, actions.onOpenHadith)
    }
}

/** A heading over a part of a page. */
@Composable
internal fun Section(text: String, modifier: Modifier = Modifier) = BasicText(
    text,
    style = Celestial.type.title.copy(color = Celestial.colors.ink),
    modifier = modifier.padding(top = Celestial.spacing.md).semantics { heading() },
)

/** Today's hadith: how it begins in Arabic, its first line in the listener's language, and how it is graded. */
@Composable
private fun TodayCard(hadith: Hadith, onOpen: () -> Unit) {
    val colors = Celestial.colors
    GlassSurface(Modifier.fillMaxWidth().clickable(onClick = onOpen).testTag("hadith_today")) {
        Column(Modifier.padding(Celestial.spacing.gutter)) {
            Eyebrow(stringResource(Res.string.hadith_today))
            Spacer(Modifier.height(Celestial.spacing.md))
            BasicText(
                hadith.arabic,
                style = Celestial.quran.label.copy(color = colors.arabic, textAlign = TextAlign.Right),
                maxLines = TODAY_ARABIC_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Celestial.spacing.md))
            BasicText(hadith.title, style = Celestial.type.title.copy(color = colors.ink))
            Spacer(Modifier.height(Celestial.spacing.xs))
            Graded(hadith)
        }
    }
}

/** Who narrated it and how it is graded, in the source's own words. */
@Composable
internal fun Graded(hadith: Hadith) = BasicText(
    stringResource(Res.string.hadith_graded, hadith.attribution, hadith.grade),
    style = Celestial.type.caption.copy(color = Celestial.colors.accent),
)

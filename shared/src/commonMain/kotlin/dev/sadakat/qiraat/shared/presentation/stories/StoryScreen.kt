package dev.sadakat.qiraat.shared.presentation.stories

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import dev.sadakat.qiraat.core.domain.model.Ayah
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.stories.ScenePicture
import dev.sadakat.qiraat.core.domain.stories.Story
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialIcons
import dev.sadakat.qiraat.shared.designsystem.kit.Eyebrow
import dev.sadakat.qiraat.shared.designsystem.kit.GlyphButton
import dev.sadakat.qiraat.shared.designsystem.kit.PrimaryButton
import dev.sadakat.qiraat.shared.designsystem.kit.ProgressLine
import dev.sadakat.qiraat.shared.designsystem.kit.QuietButton
import dev.sadakat.qiraat.shared.presentation.components.RecitedArabicText
import dev.sadakat.qiraat.shared.presentation.components.lowMarksRoom
import dev.sadakat.qiraat.shared.presentation.reels.ayahRange
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.stories_title
import dev.sadakat.qiraat.shared.resources.story_again
import dev.sadakat.qiraat.shared.resources.story_back
import dev.sadakat.qiraat.shared.resources.story_close
import dev.sadakat.qiraat.shared.resources.story_next
import dev.sadakat.qiraat.shared.resources.story_pause
import dev.sadakat.qiraat.shared.resources.story_picture_dark
import dev.sadakat.qiraat.shared.resources.story_picture_deep
import dev.sadakat.qiraat.shared.resources.story_picture_rise
import dev.sadakat.qiraat.shared.resources.story_picture_ship
import dev.sadakat.qiraat.shared.resources.story_picture_shore
import dev.sadakat.qiraat.shared.resources.story_picture_storm
import dev.sadakat.qiraat.shared.resources.story_picture_town
import dev.sadakat.qiraat.shared.resources.story_picture_vine
import dev.sadakat.qiraat.shared.resources.story_play
import dev.sadakat.qiraat.shared.resources.story_read
import dev.sadakat.qiraat.shared.resources.story_reference
import dev.sadakat.qiraat.shared.resources.story_scene
import dev.sadakat.qiraat.shared.resources.story_touch_dark
import dev.sadakat.qiraat.shared.resources.story_touch_town
import dev.sadakat.qiraat.shared.resources.story_touch_vine
import dev.sadakat.qiraat.shared.resources.story_yunus
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** How long a scene rests after its recitation, or its last touch, before the next one comes. */
internal const val REST_BEFORE_NEXT_SCENE_MS = 2_500L

private const val PICTURE_SHARE = 0.7f
private const val TEXT_SHARE = 0.36f
private const val GROUND = 0.88f
private val GROUND_FADE = 40.dp
private val EDGE_FADE = 36.dp
private const val LONG_SCENE_CHARS = 90
private const val CROSSFADE_MS = 700

internal val Story.title: StringResource
    get() = when (this) {
        Story.YUNUS -> Res.string.story_yunus
    }

private val ScenePicture.description: StringResource
    get() = when (this) {
        ScenePicture.SHORE -> Res.string.story_picture_shore
        ScenePicture.SHIP -> Res.string.story_picture_ship
        ScenePicture.STORM -> Res.string.story_picture_storm
        ScenePicture.DEEP -> Res.string.story_picture_deep
        ScenePicture.DARK -> Res.string.story_picture_dark
        ScenePicture.RISE -> Res.string.story_picture_rise
        ScenePicture.VINE -> Res.string.story_picture_vine
        ScenePicture.TOWN -> Res.string.story_picture_town
    }

/** What touching the picture does, in words; null for one that answers none. */
private val ScenePicture.touch: StringResource?
    get() = when (this) {
        ScenePicture.DARK -> Res.string.story_touch_dark
        ScenePicture.VINE -> Res.string.story_touch_vine
        ScenePicture.TOWN -> Res.string.story_touch_town
        else -> null
    }

/**
 * A story, a scene at a time: the picture above, the ayahs under it as they are recited. The next scene comes a
 * moment after the recitation ends; a picture that answers touches is waited for first. It is always night
 * here, whatever the theme: the pictures bring their own light.
 */
@Composable
fun StoryScreen(
    state: StoryUiState,
    pointer: WordPointer,
    progress: () -> Float,
    actions: StoryActions,
    modifier: Modifier = Modifier,
) {
    LifecycleStartEffect(Unit) {
        actions.onShown()
        onStopOrDispose { actions.onHidden() }
    }
    LaunchedEffect(state.movesOn, state.current) {
        if (state.movesOn) {
            delay(REST_BEFORE_NEXT_SCENE_MS)
            actions.onOpenScene(state.current + 1)
        }
    }
    BoxWithConstraints(modifier.fillMaxSize().background(ScenePaint.night).testTag("story")) {
        val tallest = maxHeight * TEXT_SHARE
        Picture(state, actions.onTouchPicture, Modifier.fillMaxWidth().fillMaxHeight(PICTURE_SHARE))
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Header(state, progress, actions)
            Spacer(Modifier.weight(1f))
            state.scene.picture.touch?.takeIf { state.waitsForTouch }?.let { touch ->
                TouchButton(
                    stringResource(touch),
                    actions.onTouchPicture,
                    Modifier.align(Alignment.CenterHorizontally).padding(bottom = Celestial.spacing.sm),
                )
            }
            SceneText(state, pointer, tallest, Modifier.fillMaxWidth())
            Controls(state, actions)
        }
    }
}

/** The scene's picture, fading into the night below it. A tap takes it a step further. */
@Composable
private fun Picture(state: StoryUiState, onTouch: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(state.scene.picture.description)
    Box(
        modifier
            .semantics { contentDescription = description }
            .then(
                if (state.waitsForTouch) {
                    // The button below says and does the same, so a screen reader needs no second one.
                    Modifier.clickable(remember { MutableInteractionSource() }, indication = null, onClick = onTouch)
                } else {
                    Modifier
                },
            ),
    ) {
        Crossfade(
            state.current,
            animationSpec = tween(if (Celestial.reduceMotion) 0 else CROSSFADE_MS),
        ) { shown ->
            val scene = state.story.scenes[shown]
            // A scene on its way out keeps what was reached in it.
            val touched = if (shown == state.current) state.touched else scene.picture.touches
            SceneDrawing(scene.picture, touched, Modifier.fillMaxSize())
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0f to ScenePaint.night.copy(alpha = 0.7f), 0.24f to Color.Transparent),
            ),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.72f to ScenePaint.night.copy(alpha = 0f), 1f to ScenePaint.night),
            ),
        )
    }
}

/** How far the story is, its name, and the ways out: closing it, or reading on in the Quran. */
@Composable
private fun Header(state: StoryUiState, progress: () -> Float, actions: StoryActions) {
    val colors = Celestial.colors
    val place = stringResource(Res.string.story_scene, state.current + 1, state.story.scenes.size)
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Celestial.spacing.lg, vertical = Celestial.spacing.sm)
                // Said as a scene opens, and no more than this: the recitation has begun.
                .clearAndSetSemantics {
                    contentDescription = place
                    liveRegion = LiveRegionMode.Polite
                },
            horizontalArrangement = Arrangement.spacedBy(Celestial.spacing.xs),
        ) {
            for (index in state.story.scenes.indices) {
                val done = when {
                    index < state.current -> 1f
                    index > state.current -> 0f
                    state.playback?.ended == true -> 1f
                    else -> progress()
                }
                ProgressLine(done, Modifier.weight(1f).height(3.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Celestial.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphButton(CelestialIcons.Down, stringResource(Res.string.story_close), actions.onClose)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Eyebrow(stringResource(Res.string.stories_title))
                BasicText(
                    stringResource(state.story.title),
                    style = Celestial.type.title.copy(color = colors.ink, textAlign = TextAlign.Center),
                    modifier = Modifier.semantics { heading() },
                )
            }
            GlyphButton(
                CelestialIcons.Quran,
                stringResource(Res.string.story_read),
                { actions.onReadInContext(state.scene.passage) },
                modifier = Modifier.testTag("story_read"),
            )
        }
    }
}

/**
 * The scene's ayahs with their meaning, up to [tallest] and scrolling past it, so that the picture always keeps its
 * place; and under them, always in sight, where they are in the Quran. A text with more to come fades at that edge,
 * and follows by itself what is being recited or read aloud.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SceneText(state: StoryUiState, pointer: WordPointer, tallest: Dp, modifier: Modifier = Modifier) {
    val text = state.text ?: return
    // Its own for each scene: every one starts at the top.
    val scroll = key(state.current) { rememberScrollState() }
    val ground = remember { listOf(ScenePaint.night.copy(alpha = 0f), ScenePaint.night.copy(alpha = GROUND)) }
    Column(
        modifier
            // Its own ground: a tall text reaches up over the picture.
            .drawBehind { drawRect(Brush.verticalGradient(ground, startY = 0f, endY = GROUND_FADE.toPx())) }
            .padding(horizontal = Celestial.spacing.gutter),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Celestial.spacing.md),
    ) {
        val lowMarks = lowMarksRoom(Celestial.quran.display)
        val clearOfTheFade = with(LocalDensity.current) {
            remember(this, lowMarks) { ClearOf(EDGE_FADE.toPx(), lowMarks.toPx()) }
        }
        var top by remember { mutableFloatStateOf(0f) }
        val faded = with(LocalDensity.current) { EDGE_FADE.toPx() } / 3
        CompositionLocalProvider(LocalBringIntoViewSpec provides clearOfTheFade) {
            Column(
                Modifier
                    .onGloballyPositioned { top = it.positionInRoot().y }
                    .heightIn(max = tallest)
                    .fadeWhereMore(scroll)
                    .verticalScroll(scroll)
                    .padding(top = GROUND_FADE),
                verticalArrangement = Arrangement.spacedBy(Celestial.spacing.lg),
            ) {
                for (ayah in text.ayahs) {
                    val voice = if (state.playback?.ayah == ayah.number) pointer else WordPointer.Off
                    SceneAyah(ayah, voice, state.translation?.let(ayah::translation), topEdge = { top + faded })
                }
            }
        }
        BasicText(
            stringResource(
                Res.string.story_reference,
                text.surah.nameEnglish,
                state.scene.passage.surah,
                state.scene.passage.ayahRange(),
            ),
            style = Celestial.type.caption.copy(color = Celestial.colors.accent, textAlign = TextAlign.Center),
        )
    }
}

@Composable
private fun SceneAyah(ayah: Ayah, pointer: WordPointer, translation: String?, topEdge: () -> Float) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        RecitedArabicText(
            text = ayah.arabic,
            pointer = pointer,
            style = if (ayah.arabic.length > LONG_SCENE_CHARS) Celestial.quran.title else Celestial.quran.display,
            textAlign = TextAlign.Center,
            keepCurrentLineInView = true,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = ayah.arabic },
            topEdge = topEdge,
        )
        // Else a meaning would run into the marks, and the scrolling box would cut them off where none follows.
        Spacer(Modifier.height(lowMarksRoom(Celestial.quran.display)))
        if (translation != null) {
            val requester = remember { BringIntoViewRequester() }
            LaunchedEffect(pointer) { if (pointer == WordPointer.Translating) requester.bringIntoView() }
            BasicText(
                translation,
                style = Celestial.type.body.copy(color = Celestial.colors.ink, textAlign = TextAlign.Center),
                modifier = Modifier.bringIntoViewRequester(requester),
            )
        }
    }
}

/**
 * Brings what is recited or read aloud fully out of the faded [edge]s, with the [marks] that hang below it; from its
 * beginning, if it is too tall.
 */
@OptIn(ExperimentalFoundationApi::class)
internal class ClearOf(private val edge: Float, private val marks: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val above = offset - edge
        val below = offset + size + marks + edge - containerSize
        return when {
            above < 0f || size + marks + 2 * edge > containerSize -> above
            below > 0f -> below
            else -> 0f
        }
    }
}

/** Fades the top or bottom edge that [scroll] can still move past; a text that fits is left as it is. */
private fun Modifier.fadeWhereMore(scroll: ScrollState): Modifier = this
    .graphicsLayer {
        compositingStrategy = if (scroll.maxValue > 0) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }
    .drawWithContent {
        drawContent()
        val edge = EDGE_FADE.toPx()
        val clearToSolid = listOf(Color.Transparent, Color.Black)
        if (scroll.canScrollBackward) {
            drawRect(Brush.verticalGradient(clearToSolid, 0f, edge), blendMode = BlendMode.DstIn)
        }
        if (scroll.canScrollForward) {
            val bottom = Brush.verticalGradient(clearToSolid.reversed(), size.height - edge, size.height)
            drawRect(bottom, blendMode = BlendMode.DstIn)
        }
    }

/** Back, pause and next. */
@Composable
private fun Controls(state: StoryUiState, actions: StoryActions) {
    val playing = state.playback?.isPlaying == true || state.playback?.isBuffering == true
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Celestial.spacing.lg, vertical = Celestial.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (state.current > 0) {
                QuietButton(
                    stringResource(Res.string.story_back),
                    onClick = { actions.onOpenScene(state.current - 1) },
                    modifier = Modifier.testTag("story_back"),
                )
            }
        }
        GlyphButton(
            if (playing) CelestialIcons.Pause else CelestialIcons.Play,
            stringResource(if (playing) Res.string.story_pause else Res.string.story_play),
            actions.onTogglePlay,
            modifier = Modifier.testTag("story_play"),
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            PrimaryButton(
                stringResource(if (state.isLast) Res.string.story_again else Res.string.story_next),
                onClick = { actions.onOpenScene(if (state.isLast) 0 else state.current + 1) },
                modifier = Modifier.testTag("story_next"),
            )
        }
    }
}

/** What a touch does to the picture, over it, in a thin gold ring: an offer, quieter than Next. */
@Composable
private fun TouchButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = Celestial.colors
    Box(
        modifier
            .heightIn(min = Celestial.shapes.touchTarget)
            .clip(CircleShape)
            .background(ScenePaint.night.copy(alpha = 0.6f))
            .border(1.dp, colors.accent, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Celestial.spacing.xl)
            .testTag("story_touch"),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = Celestial.type.label.copy(color = colors.accentBright))
    }
}

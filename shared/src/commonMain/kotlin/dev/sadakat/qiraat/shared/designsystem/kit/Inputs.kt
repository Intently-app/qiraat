package dev.sadakat.qiraat.shared.designsystem.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.shared.designsystem.Celestial

/**
 * One search field for everything: names, numbers and verse references. [placeholder] says what it searches, and is
 * its name for a screen reader too. The keyboard's Search key puts the keyboard away.
 *
 * What is typed stays in the field: [query] is the screen's state, which may answer a moment later.
 */
@Composable
fun SearchField(query: String, onQueryChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val colors = Celestial.colors
    val focus = LocalFocusManager.current
    val typed = remember { TypedText(query) }
    LaunchedEffect(query) { typed.answered(query) }
    GlassSurface(modifier, radius = Celestial.shapes.control) {
        Row(
            // Taller only for a hint in large text that takes two lines.
            Modifier
                .heightIn(min = 52.dp)
                .padding(horizontal = Celestial.spacing.lg, vertical = Celestial.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Glyph(CelestialIcons.Search, tint = colors.inkMuted, size = 20.dp)
            Spacer(Modifier.width(Celestial.spacing.md))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                BasicText(
                    placeholder,
                    // Keeps its place while something is typed, so the field's height doesn't change under the finger.
                    style = Celestial.type.body.copy(
                        color = if (typed.value.text.isEmpty()) colors.inkMuted else Color.Transparent,
                    ),
                    // The field says it.
                    modifier = Modifier.clearAndSetSemantics {},
                )
                BasicTextField(
                    value = typed.value,
                    onValueChange = { typed.type(it, onQueryChange) },
                    singleLine = true,
                    textStyle = Celestial.type.body.copy(color = colors.ink),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = placeholder },
                )
            }
        }
    }
}

/** The text in a field, and what of it the screen's state has yet to answer. */
private class TypedText(query: String) {
    var value by mutableStateOf(TextFieldValue(query, TextRange(query.length)))
        private set
    private val unanswered = mutableListOf<String>()

    fun type(new: TextFieldValue, tell: (String) -> Unit) {
        val changed = new.text != value.text
        value = new
        if (!changed) return
        unanswered += new.text
        tell(new.text)
    }

    /** The state now holds [query]: something typed here a moment ago, or a text set from elsewhere, which shows. */
    fun answered(query: String) {
        val at = unanswered.indexOf(query)
        if (at >= 0) {
            unanswered.subList(0, at + 1).clear()
        } else if (query != value.text) {
            unanswered.clear()
            value = TextFieldValue(query, TextRange(query.length))
        }
    }
}

/** Dragging [list] puts the keyboard away, so what was searched for has the whole screen. */
@Composable
fun KeyboardAwayOnDrag(list: LazyListState) {
    val focus = LocalFocusManager.current
    val dragged by list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) { if (dragged) focus.clearFocus() }
}

/** A row of choices in a glass capsule; the chosen one is lit gold. */
@Composable
fun <T> PillTabs(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    val colors = Celestial.colors
    GlassSurface(modifier.height(44.dp), radius = 22.dp) {
        Row(
            Modifier
                .fillMaxHeight()
                .padding(4.dp)
                .selectableGroup(),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isSelected) colors.accent else colors.accent.copy(alpha = 0f))
                        .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(option) }),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        label(option),
                        style = Celestial.type.label.copy(color = if (isSelected) colors.onAccent else colors.inkMuted),
                    )
                }
            }
        }
    }
}

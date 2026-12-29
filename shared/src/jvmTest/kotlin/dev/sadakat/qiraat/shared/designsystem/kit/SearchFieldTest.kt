package dev.sadakat.qiraat.shared.designsystem.kit

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class SearchFieldTest {

    @Test
    fun `it is named once for a screen reader, empty or not, and Search puts the keyboard away`() = runComposeUiTest {
        var query by mutableStateOf("")
        setContent {
            CelestialTheme(night = true, reduceMotion = true, clock = { 0f }) {
                SearchField(query, { query = it }, placeholder = "What to search")
            }
        }
        onAllNodesWithText("What to search").assertCountEquals(0)
        val field = onNodeWithContentDescription("What to search")
        field.performClick()
        field.assertIsFocused()
        field.performTextInput("kahf")
        assertEquals("kahf", query)
        field.performImeAction()
        field.assertIsNotFocused()
    }

    @Test
    fun `what is typed stays as typed, however late the state answers`() = runComposeUiTest {
        var query by mutableStateOf("")
        val asked = mutableListOf<String>()
        setContent {
            CelestialTheme(night = true, reduceMotion = true, clock = { 0f }) {
                SearchField(query, { asked += it }, placeholder = "What to search")
            }
        }
        val field = onNodeWithContentDescription("What to search")
        for (letter in "aishah") field.performTextInput(letter.toString())
        field.assertTextEquals("aishah")
        assertEquals(listOf("a", "ai", "ais", "aish", "aisha", "aishah"), asked)

        // The answers come one after another, some of them never.
        for (late in listOf("a", "ais", "aishah")) {
            query = late
            field.assertTextEquals("aishah")
        }
        // Typed, taken back and typed again, answered once; then a text comes from elsewhere.
        field.performTextInput("s")
        field.performTextReplacement("aishah")
        field.performTextInput("s")
        query = "aishahs"
        field.assertTextEquals("aishahs")
        query = "set from elsewhere"
        field.assertTextEquals("set from elsewhere")
    }

    @Test
    fun `dragging the list under it puts the keyboard away`() = runComposeUiTest {
        setContent {
            CelestialTheme(night = true, reduceMotion = true, clock = { 0f }) {
                val list = rememberLazyListState()
                KeyboardAwayOnDrag(list)
                LazyColumn(Modifier.height(300.dp).testTag("list"), list) {
                    item { SearchField("kahf", {}, placeholder = "What to search") }
                    items(40) { BasicText("Row $it", Modifier.height(48.dp)) }
                }
            }
        }
        val field = onNodeWithContentDescription("What to search")
        field.performClick()
        field.assertIsFocused()
        onNodeWithTag("list").performTouchInput { swipeUp(startY = bottom - 1f, endY = bottom - 40f) }
        field.assertIsNotFocused()
    }
}

package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.shared.presentation.hifz.daysToLearn
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.progress_listens
import dev.sadakat.qiraat.shared.resources.progress_listens_one
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** The text is English on every phone, so its singular and plural are too. */
@OptIn(ExperimentalTestApi::class)
class CountedTextTest {

    private val phone = Locale.getDefault()

    @After
    fun restore() = Locale.setDefault(phone)

    @Test
    fun `one is singular and all else plural, whatever the phone's language`() {
        // Indonesian has one form for every number; Russian's for 1 is also for 21.
        for (language in listOf("en", "id", "ru", "ar", "bn")) {
            Locale.setDefault(Locale.forLanguageTag(language))
            val said = listOf(0, 1, 2, 21).map { count ->
                text { countedText(count, Res.string.progress_listens_one, Res.string.progress_listens, count) }
            }
            assertEquals(language, listOf("0 listens", "1 listen", "2 listens", "21 listens"), said)
        }
    }

    @Test
    fun `a memorising plan counts its ayahs and its days apart`() {
        // Al-Kawthar has three ayahs, Al-Ikhlas four.
        val oneDay = text { daysToLearn(KhatmGoal.Surahs(setOf(108)), newPerDay = 3) }
        assertTrue(oneDay, oneDay.startsWith("3 ayahs, learnt in 1 day."))
        val twoDays = text { daysToLearn(KhatmGoal.Surahs(setOf(112)), newPerDay = 3) }
        assertTrue(twoDays, twoDays.startsWith("4 ayahs, learnt in 2 days."))
    }

    private fun text(content: @Composable () -> String): String {
        var text = ""
        runComposeUiTest {
            setContent { text = content() }
            waitUntil { text.isNotEmpty() }
        }
        return text
    }
}

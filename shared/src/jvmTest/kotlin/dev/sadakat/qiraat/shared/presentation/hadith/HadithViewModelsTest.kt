package dev.sadakat.qiraat.shared.presentation.hadith

import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.testing.FakeHadithLibrary
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class HadithViewModelsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val library = FakeHadithLibrary()
    private val settings = FakeQuranSettings(mode = RecitationMode.ARABIC_ENGLISH)

    private fun TestScope.home() = HadithViewModel(library, settings, today = { 0L }, EmptyCoroutineContext)
        .also { advanceUntilIdle() }

    @Test
    fun `the front page has the widest topics and a hadith for today`() = runTest {
        val state = home().uiState.value
        assertEquals(listOf("First topic", "Second topic"), state.topics.map { it.name })
        assertEquals(Fetch.HERE, state.topicsFetch)
        assertEquals(11, state.today?.id)
    }

    @Test
    fun `today's hadith is one the source grades authentic`() = runTest {
        library.weaker += listOf(11, 12)
        assertEquals(13, home().uiState.value.today?.id)
        library.weaker += 13
        val none = home().uiState.value
        assertNull(none.today)
        assertEquals(Fetch.HERE, none.topicsFetch)
        assertEquals("nothing to try again", Fetch.HERE, none.todayFetch)
    }

    @Test
    fun `today's hadith alone can be tried again`() = runTest {
        library.missing += listOf(11, 12, 13)
        val viewModel = home()
        assertEquals(Fetch.HERE, viewModel.uiState.value.topicsFetch)
        assertEquals(Fetch.FAILED, viewModel.uiState.value.todayFetch)
        library.missing.clear()
        library.asked.clear()
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(11, viewModel.uiState.value.today?.id)
        assertEquals(Fetch.HERE, viewModel.uiState.value.todayFetch)
        assertEquals("the topics are not asked for again", emptyList<String>(), library.asked.filter { "topics" in it })
    }

    @Test
    fun `without a network it says so, and trying again brings the page`() = runTest {
        library.online = false
        val viewModel = home()
        assertEquals(Fetch.FAILED, viewModel.uiState.value.topicsFetch)
        library.online = true
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.topics.size)
    }

    @Test
    fun `a search looks through every title once, on the phone`() = runTest {
        val viewModel = home()
        library.asked.clear()
        viewModel.search("title 1")
        advanceUntilIdle()
        assertEquals(listOf(10, 11, 12, 13), viewModel.uiState.value.results.map { it.id })
        viewModel.search("13")
        advanceUntilIdle()
        assertEquals(listOf(13), viewModel.uiState.value.results.map { it.id })
        assertEquals(listOf("en topics", "en titles 1", "en titles 5"), library.asked)

        viewModel.search("")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.results.isEmpty())
        assertTrue(!viewModel.uiState.value.isSearching)
    }

    @Test
    fun `a search without a network can be tried again`() = runTest {
        val viewModel = home()
        library.online = false
        viewModel.search("12")
        advanceUntilIdle()
        assertEquals(Fetch.FAILED, viewModel.uiState.value.searchFetch)
        library.online = true
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(listOf(12), viewModel.uiState.value.results.map { it.id })
    }

    @Test
    fun `another recitation language asks for everything in that language`() = runTest {
        val viewModel = home()
        viewModel.search("12")
        advanceUntilIdle()
        library.asked.clear()
        settings.mode.value = RecitationMode.ARABIC_BANGLA
        advanceUntilIdle()
        assertTrue(library.asked.toString(), library.asked.isNotEmpty() && library.asked.all { it.startsWith("bn") })
        assertEquals(listOf(12), viewModel.uiState.value.results.map { it.id })
    }

    @Test
    fun `a topic shows the narrower ones in it and all its hadith`() = runTest {
        val viewModel = HadithTopicViewModel(5, library, settings)
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals("Second topic", state.name)
        assertEquals(listOf(51), state.topics.map { it.id })
        assertEquals(listOf(11, 12, 13), state.titles.map { it.id })

        library.online = false
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(Fetch.FAILED, viewModel.uiState.value.fetch)
    }

    @Test
    fun `a hadith opens, or says it couldn't and may be tried again`() = runTest {
        library.online = false
        val viewModel = HadithReaderViewModel(12, library, settings)
        advanceUntilIdle()
        assertEquals(Fetch.FAILED, viewModel.uiState.value.fetch)
        library.online = true
        viewModel.retry()
        advanceUntilIdle()
        assertEquals("Meaning 12", viewModel.uiState.value.hadith?.meaning)
    }
}

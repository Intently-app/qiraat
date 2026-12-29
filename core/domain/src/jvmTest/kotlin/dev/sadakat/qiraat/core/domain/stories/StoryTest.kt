package dev.sadakat.qiraat.core.domain.stories

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryTest {

    @Test
    fun `Yunus is told by these ayahs, in this order`() {
        val ayahs = Story.YUNUS.scenes.map { it.passage.id }
        val told = listOf("37:139-139", "37:140-140", "37:141-141", "37:142-142", "21:87-87", "21:88-88") +
            listOf("37:145-146", "37:147-148")
        assertEquals(told, ayahs)
    }

    @Test
    fun `no picture is used twice in a story, and some answer a touch`() {
        for (story in Story.entries) {
            val pictures = story.scenes.map { it.picture }
            assertEquals(pictures.distinct(), pictures)
            assertTrue(story.name, pictures.any { it.touches > 0 })
        }
    }
}

package dev.sadakat.qiraat.core.data.listening

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import dev.sadakat.qiraat.core.domain.reels.ReelPassages
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomSavedPassagesTest {

    private val database = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        QuranDatabase::class.java,
    ).allowMainThreadQueries().build()
    private val saved = RoomSavedPassages(database)

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `nothing is saved at first`() = runTest {
        assertEquals(emptyList<Any>(), saved.saved.first())
    }

    @Test
    fun `saved passages come back newest first, with their weights`() = runTest {
        val fatiha = ReelPassages.all.first()
        saved.save(fatiha, atMs = 100)
        saved.save(ReelPassage(36, 1, 5), atMs = 200)

        val list = saved.saved.first()
        assertEquals(listOf("36:1-5", fatiha.id), list.map { it.passage.id })
        assertEquals(fatiha.weight, list.last().passage.weight)
        assertEquals(200L, list.first().savedAt)
    }

    @Test
    fun `saving again moves a passage to the top, removing forgets it`() = runTest {
        val a = ReelPassage(2, 255, 257)
        val b = ReelPassage(112, 1, 4)
        saved.save(a, atMs = 1)
        saved.save(b, atMs = 2)
        saved.save(a, atMs = 3)
        assertEquals(listOf(a.id, b.id), saved.saved.first().map { it.passage.id })

        saved.remove(a)
        saved.remove(a)
        assertEquals(listOf(b.id), saved.saved.first().map { it.passage.id })
    }
}

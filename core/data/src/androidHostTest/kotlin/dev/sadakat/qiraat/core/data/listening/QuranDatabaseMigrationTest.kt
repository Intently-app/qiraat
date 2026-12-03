package dev.sadakat.qiraat.core.data.listening

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * An install from before Reels has a version 1 `quran.db`: it must open as version 2 with what was
 * heard intact and room for saved passages. The old file is built from the exported version 1
 * schema, exactly as Room created it then.
 */
@RunWith(AndroidJUnit4::class)
class QuranDatabaseMigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "migration-test.db"

    @After
    fun tearDown() {
        context.deleteDatabase(name)
    }

    @Test
    fun `version 1 opens as version 2, keeping what was heard`() = runTest {
        createVersion1 { db ->
            db.execSQL("INSERT INTO ayah_listens (source, global_ayah, count) VALUES ('local', 262, 3)")
        }

        val database = Room.databaseBuilder(context, QuranDatabase::class.java, name)
            .allowMainThreadQueries()
            .build()
        try {
            val history = RoomListeningHistory(database)
            assertEquals(3, history.counts.first().count(262))

            val saved = RoomSavedPassages(database)
            saved.save(ReelPassage(2, 255, 257), atMs = 5)
            assertEquals(listOf("2:255-257"), saved.saved.first().map { it.passage.id })
        } finally {
            database.close()
        }
    }

    private fun createVersion1(fill: (SQLiteDatabase) -> Unit) {
        val schema = Json.parseToJsonElement(File(SCHEMA_1).readText()).jsonObject.getValue("database").jsonObject
        val db = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name).apply { parentFile?.mkdirs() }, null)
        schema.getValue("entities").jsonArray.forEach { entity ->
            val table = entity.jsonObject.getValue("tableName").jsonPrimitive.content
            db.execSQL(entity.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
        }
        schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
        db.version = 1
        fill(db)
        db.close()
    }

    private companion object {
        const val SCHEMA_1 = "schemas/dev.sadakat.qiraat.core.data.listening.QuranDatabase/1.json"
    }
}

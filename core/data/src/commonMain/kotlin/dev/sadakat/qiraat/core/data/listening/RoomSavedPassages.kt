package dev.sadakat.qiraat.core.data.listening

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import dev.sadakat.qiraat.core.domain.reels.ReelPassages
import dev.sadakat.qiraat.core.domain.repository.SavedPassage
import dev.sadakat.qiraat.core.domain.repository.SavedPassages
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** A passage saved from Reels: ayahs [fromAyah]..[toAyah] of [surah], kept at [savedAt] (epoch ms). */
@Entity(tableName = "saved_passages", primaryKeys = ["surah", "from_ayah", "to_ayah"])
internal data class SavedPassageEntity(
    val surah: Int,
    @ColumnInfo(name = "from_ayah") val fromAyah: Int,
    @ColumnInfo(name = "to_ayah") val toAyah: Int,
    @ColumnInfo(name = "saved_at") val savedAt: Long,
)

@Dao
internal interface SavedPassagesDao {

    @Query("SELECT * FROM saved_passages ORDER BY saved_at DESC")
    fun all(): Flow<List<SavedPassageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: SavedPassageEntity)

    @Query("DELETE FROM saved_passages WHERE surah = :surah AND from_ayah = :fromAyah AND to_ayah = :toAyah")
    suspend fun delete(surah: Int, fromAyah: Int, toAyah: Int)
}

/**
 * [SavedPassages] in [QuranDatabase], next to the listening history (and backed up with it). A row
 * that no longer makes a passage (it can't, short of a corrupt file) is skipped, not shown.
 */
class RoomSavedPassages internal constructor(database: QuranDatabase) : SavedPassages {

    private val dao = database.savedPassagesDao()

    override val saved: Flow<List<SavedPassage>> = dao.all().map { rows ->
        rows.mapNotNull { row ->
            val passage = runCatching { ReelPassage(row.surah, row.fromAyah, row.toAyah) }.getOrNull()
            passage?.let { SavedPassage(ReelPassages.byId(it.id) ?: it, row.savedAt) }
        }
    }

    override suspend fun save(passage: ReelPassage, atMs: Long) {
        dao.upsert(SavedPassageEntity(passage.surah, passage.from, passage.to, atMs))
    }

    override suspend fun remove(passage: ReelPassage) {
        dao.delete(passage.surah, passage.from, passage.to)
    }

    companion object
}

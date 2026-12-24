package dev.sadakat.qiraat.core.data.audio

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import dev.sadakat.qiraat.core.domain.audio.QueueEntry
import dev.sadakat.qiraat.core.domain.audio.QueueItemId
import dev.sadakat.qiraat.core.domain.audio.QueuePlan
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.model.Voices

/**
 * Media3 items for a surah's queue ([QueuePlan.plan]): uri = the file's URL (also the cache key, so
 * downloaded files play offline), media id = [dev.sadakat.qiraat.core.domain.audio.QueueItemId.toMediaId],
 * and metadata for the media notification (e.g. title "Al-Baqarah 2:255").
 */
object QuranMediaItems {

    fun build(surah: Surah, mode: RecitationMode, voices: Voices): List<MediaItem> =
        QueuePlan.plan(surah.number, mode, voices).map { item(surah, it) }

    /** The item of one file of [surah]. */
    fun item(surah: Surah, entry: QueueEntry): MediaItem = MediaItem.Builder()
        .setUri(entry.file.url)
        .setMediaId(entry.id.toMediaId())
        .setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
                .setEndPositionMs(entry.file.endMs ?: C.TIME_END_OF_SOURCE)
                .build(),
        )
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title(surah, entry.id))
                .setArtist(entry.id.track.artist)
                .setAlbumTitle(surah.nameEnglish)
                .build(),
        )
        .build()

    private fun title(surah: Surah, id: QueueItemId): String = if (id.ayah == 0) {
        "${surah.nameEnglish} · Bismillah"
    } else {
        "${surah.nameEnglish} ${surah.number}:${id.ayah}"
    }
}

package dev.sadakat.qiraat.car

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sadakat.qiraat.R
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.core.domain.model.SurahSearch
import dev.sadakat.qiraat.core.domain.repository.ListeningHistory
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import dev.sadakat.qiraat.core.domain.repository.SurahDownloadState
import dev.sadakat.qiraat.core.domain.repository.SurahDownloads
import dev.sadakat.qiraat.core.domain.repository.stateOf
import dev.sadakat.qiraat.core.domain.repository.voices
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Where to begin reciting; ayah 0 is the basmala. */
data class Start(val surah: Int, val ayah: Int, val mode: RecitationMode)

/**
 * What a car shows to choose from: what was heard lately, every surah, and the downloaded ones. A car
 * shows at most four lists, and each of these is one level deep.
 */
class ListeningLibrary @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val quranText: QuranText,
    private val settings: QuranSettings,
    private val history: ListeningHistory,
    private val downloads: SurahDownloads,
) {
    val root: MediaItem = item(ROOT, context.getString(R.string.app_name), playable = false)

    /**
     * What [parent] holds, or null when there is no such list. Unless [personal], only what everyone's
     * app has: not what was heard or downloaded here.
     */
    suspend fun children(parent: String, personal: Boolean): List<MediaItem>? = when {
        parent == ROOT -> listOfNotNull(
            list(RECENT, R.string.car_recent, R.drawable.car_recent).takeIf { personal },
            list(SURAHS, R.string.car_surahs, R.drawable.car_surahs),
            list(DOWNLOADED, R.string.car_downloaded, R.drawable.car_downloaded).takeIf { personal },
        )

        parent == SURAHS -> quranText.surahs().map(::item)

        !personal -> null

        parent == RECENT -> listOfNotNull(continueItem()) + recentSurahs().map(::item)

        parent == DOWNLOADED -> downloadedSurahs().map(::item)

        else -> null
    }

    /** The item with [id], or null. */
    suspend fun item(id: String, personal: Boolean): MediaItem? = when {
        id == ROOT -> root

        id == CONTINUE -> if (personal) continueItem() else null

        else -> surahOf(id)?.let { item(quranText.surah(it)) }
            ?: children(ROOT, personal).orEmpty().firstOrNull { it.mediaId == id }
    }

    suspend fun search(query: String): List<MediaItem> =
        quranText.surahs().filter { SurahSearch.matches(it, query) }.map(::item)

    /** Where [id] begins, or null when nothing plays by that name. */
    suspend fun startOf(id: String): Start? = if (id == CONTINUE) {
        continueStart()
    } else {
        surahOf(id)?.let { fromTheTop(it) }
    }

    /** What [spoken] words ask for; where it was last (else Al-Fatiha) when they name no surah. */
    suspend fun startOfSpoken(spoken: String): Start =
        SurahSearch.best(quranText.surahs(), spoken)?.let { fromTheTop(it.number) } ?: continueStart() ?: fromTheTop(1)

    /** Where it was last, in the way it was heard then; null before anything has played. */
    suspend fun continueStart(): Start? =
        settings.lastPosition.first()?.let { Start(it.ref.surah, it.ref.ayah.coerceAtLeast(1), it.mode) }

    private suspend fun fromTheTop(surah: Int) =
        Start(surah, if (QuranMeta.hasBasmalaPrefix(surah)) 0 else 1, settings.mode.first())

    private suspend fun continueItem(): MediaItem? = continueStart()?.let {
        val surah = quranText.surah(it.surah)
        item(
            CONTINUE,
            context.getString(R.string.car_continue),
            context.getString(R.string.car_place, surah.nameEnglish, "${it.surah}", "${it.ayah}"),
        )
    }

    private suspend fun recentSurahs(): List<Surah> = history.counts.first().lastHeardAt.entries
        .sortedByDescending { it.value }.take(RECENT_COUNT).map { quranText.surah(it.key) }

    /** The surahs that play without a connection in the way the listener has chosen. */
    private suspend fun downloadedSurahs(): List<Surah> {
        val tracks = settings.mode.first().tracks(settings.voices.first())
        val states = downloads.states.value
        return quranText.surahs().filter { surah ->
            tracks.all { states.stateOf(surah.number, it) == SurahDownloadState.Downloaded }
        }
    }

    private fun item(surah: Surah) =
        item("$SURAH${surah.number}", "${surah.number}. ${surah.nameEnglish}", surah.meaningEnglish)

    private fun list(id: String, @StringRes title: Int, @DrawableRes icon: Int): MediaItem {
        val uri = Uri.Builder().scheme(ContentResolver.SCHEME_ANDROID_RESOURCE).authority(context.packageName)
            .appendPath(context.resources.getResourceTypeName(icon))
            .appendPath(context.resources.getResourceEntryName(icon))
            .build()
        return item(id, context.getString(title), playable = false, icon = uri)
    }

    private fun item(
        id: String,
        title: String,
        subtitle: String? = null,
        playable: Boolean = true,
        icon: Uri? = null,
    ): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setArtworkUri(icon)
                .setIsBrowsable(!playable)
                .setIsPlayable(playable)
                .setMediaType(if (playable) MediaMetadata.MEDIA_TYPE_ALBUM else MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS)
                .build(),
        )
        .build()

    private fun surahOf(id: String): Int? = id.takeIf {
        it.startsWith(SURAH)
    }?.removePrefix(SURAH)?.toIntOrNull()?.takeIf { it in 1..QuranMeta.SURAH_COUNT }

    companion object {
        const val ROOT = "root"
        const val RECENT = "recent"
        const val SURAHS = "surahs"
        const val DOWNLOADED = "downloaded"
        const val CONTINUE = "continue"
        const val SURAH = "surah/"
        private const val RECENT_COUNT = 20
    }
}

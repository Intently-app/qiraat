package dev.sadakat.qiraat.wear.tile

import android.content.ComponentName
import androidx.wear.protolayout.ActionBuilders.booleanExtra
import androidx.wear.protolayout.ActionBuilders.launchAction
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.modifiers.clickable
import androidx.wear.tiles.Material3TileService
import androidx.wear.tiles.RequestBuilders.TileRequest
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.tile
import dagger.hilt.android.AndroidEntryPoint
import dev.sadakat.qiraat.core.domain.khatm.KhatmStatus
import dev.sadakat.qiraat.core.domain.repository.QuranText
import dev.sadakat.qiraat.wear.R
import dev.sadakat.qiraat.wear.presentation.MainActivity
import dev.sadakat.qiraat.wear.presentation.WearIntents
import dev.sadakat.qiraat.wear.sync.KhatmSource
import java.time.Duration
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlin.time.toKotlinDuration

/**
 * Today's portion of the phone's Khatm plan. Playing goes through the app, as for [QuranTileService]:
 * a tile in the background may not start the playback service.
 */
// Three arguments, positionally, for the reason given at QuranTileService.
@AndroidEntryPoint
class KhatmTileService : Material3TileService(false, QuranTileColorScheme, null) {

    @Inject
    lateinit var source: KhatmSource

    @Inject
    lateinit var quranText: QuranText

    override suspend fun MaterialScope.tileResponse(requestParams: TileRequest): Tile {
        val now = ZonedDateTime.now()
        val names = runCatching {
            quranText.surahs().associate { it.number to it.nameEnglish }
        }.getOrDefault(emptyMap())
        val app = ComponentName(this@KhatmTileService, MainActivity::class.java)
        val layout = khatmTileLayout(
            state = khatmTileStateOf(source.message(), now.toLocalDate().toEpochDay()),
            labels = labels { names[it] ?: getString(R.string.tile_surah_fallback, it) },
            open = clickable(action = launchAction(app), id = OPEN_ID),
            play = clickable(
                action = launchAction(app, mapOf(WearIntents.EXTRA_PLAY_KHATM to booleanExtra(true))),
                id = PLAY_ID,
            ),
        )
        // The next day has a portion of its own.
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
        return tile(
            timeline = Timeline.fromLayoutElement(layout),
            freshness = Duration.between(now, midnight).toKotlinDuration(),
        )
    }

    private fun labels(surahName: (Int) -> String) = KhatmTileLabels(
        name = getString(R.string.khatm_tile_label),
        noPlan = getString(R.string.khatm_tile_no_plan),
        outOfTouch = getString(R.string.khatm_tile_out_of_touch),
        portionHeard = getString(R.string.khatm_tile_portion_heard),
        goalHeard = getString(R.string.khatm_tile_goal_heard),
        open = getString(R.string.tile_open),
        play = getString(R.string.khatm_tile_play),
        day = {
            if (it.isOverdue) {
                getString(R.string.khatm_tile_day_late, it.day)
            } else {
                getString(R.string.khatm_tile_day, it.day, it.days)
            }
        },
        portion = { portionLabel(it, surahName) },
        left = ::leftLabel,
        heard = { getString(R.string.khatm_tile_heard, percent(it.goalHeard)) },
    )

    private fun portionLabel(status: KhatmStatus, surahName: (Int) -> String): String {
        val first = status.first ?: return ""
        val last = status.last ?: return ""
        val name = surahName(first.surah)
        val more = status.portion.size - 1
        return when {
            more == 0 -> getString(R.string.khatm_tile_one_surah, name, first.ayah, last.ayah)

            status.isUnbroken ->
                getString(R.string.khatm_tile_surahs, name, first.ayah, surahName(last.surah), last.ayah)

            more == 1 -> getString(R.string.khatm_tile_apart_one, name, more)

            else -> getString(R.string.khatm_tile_apart, name, more)
        }
    }

    private fun leftLabel(status: KhatmStatus): String {
        val minutes = Duration.ofMillis(status.portionLeftMs).toMinutes().toInt().coerceAtLeast(1)
        val hours = minutes / MINUTES_PER_HOUR
        return if (hours == 0) {
            getString(R.string.khatm_tile_minutes_left, minutes)
        } else {
            getString(R.string.khatm_tile_hours_left, hours, minutes % MINUTES_PER_HOUR)
        }
    }

    /** Never 100 before everything has been heard. */
    private fun percent(heard: Float): Int = (heard * PERCENT).roundToInt().coerceAtMost(PERCENT - 1)

    private companion object {
        const val OPEN_ID = "khatm_open"
        const val PLAY_ID = "khatm_play"
        const val MINUTES_PER_HOUR = 60
        const val PERCENT = 100
    }
}

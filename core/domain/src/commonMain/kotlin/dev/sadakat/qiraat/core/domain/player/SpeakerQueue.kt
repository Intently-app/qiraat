package dev.sadakat.qiraat.core.domain.player

import dev.sadakat.qiraat.core.domain.audio.QueueEntry
import dev.sadakat.qiraat.core.domain.audio.QueuePlan
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Voices

/** One file a speaker is to play: [entry], in the repeat's [round]; [playedOn] as in [NowPlaying]. */
data class SpeakerItem(
    val entry: QueueEntry,
    val round: RepeatProgress = RepeatProgress(),
    val playedOn: Boolean = false,
)

/**
 * What a speaker plays, one file after the other. The phone can't step in at the end of an ayah there, as it
 * does with its own player, so what would happen at each end is worked out ahead: a repeated ayah stands in the
 * queue as often as it is heard, and after the surah comes the next one. The queue has no end of its own and is
 * given to the speaker in short pieces ([after]): a long surah whole is more than a speaker accepts at once.
 */
data class SpeakerQueue(
    val mode: RecitationMode,
    val voices: Voices,
    val repeat: RepeatSetting = RepeatSetting.Off,
    val playOn: Boolean = true,
    val sleep: SleepOption? = null,
    /** Only these ayahs of the surah; null for all of it. */
    val passage: IntRange? = null,
) {
    /** [surah]'s files, in order. */
    fun plan(surah: Int): List<QueueEntry> = if (passage == null) {
        QueuePlan.plan(surah, mode, voices)
    } else {
        QueuePlan.passage(surah, passage.first, passage.last, mode, voices)
    }

    /** The first file of [ayah] (0 = basmala). */
    fun at(surah: Int, ayah: Int, round: RepeatProgress = RepeatProgress()): SpeakerItem {
        val plan = plan(surah)
        return SpeakerItem(plan[QueuePlan.indexOfAyah(plan.map { it.id }, ayah)], round)
    }

    /** Up to [count] files that follow [item]. */
    fun after(item: SpeakerItem, count: Int): List<SpeakerItem> =
        generateSequence(item, ::following).drop(1).take(count).toList()

    private fun following(item: SpeakerItem): SpeakerItem? {
        val id = item.entry.id
        val plan = plan(id.surah)
        val next = plan.getOrNull(plan.indexOfFirst { it.id == id } + 1)
        if (next?.id?.ayah == id.ayah) return item.copy(entry = next)
        if (sleep == SleepOption.EndOfSurah && id.ayah == QuranMeta.ayahCount(id.surah)) return null
        val (step, round) = RepeatPolicy.afterAyah(repeat, item.round, id.ayah)
        return when (step) {
            RepeatStep.Finish -> null
            is RepeatStep.JumpTo -> at(id.surah, step.ayah, round).copy(playedOn = item.playedOn)
            RepeatStep.Advance -> next?.let { SpeakerItem(it, round, item.playedOn) } ?: followingSurah(id.surah)
        }
    }

    private fun followingSurah(surah: Int): SpeakerItem? =
        PlayOn.surahAfter(surah, playOn, isPassage = passage != null, repeat, sleep)
            ?.let { SpeakerItem(plan(it).first(), playedOn = true) }
}

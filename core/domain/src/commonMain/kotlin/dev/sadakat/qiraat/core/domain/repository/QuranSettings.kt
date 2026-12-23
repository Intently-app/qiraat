package dev.sadakat.qiraat.core.domain.repository

import dev.sadakat.qiraat.core.domain.hifz.HifzPlan
import dev.sadakat.qiraat.core.domain.khatm.KhatmPlan
import dev.sadakat.qiraat.core.domain.model.ArabicReciter
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.BanglaVoice
import dev.sadakat.qiraat.core.domain.model.ReadingPrefs
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Voices
import dev.sadakat.qiraat.core.domain.player.PlaybackSpeed
import dev.sadakat.qiraat.core.domain.rating.RatingMemory
import dev.sadakat.qiraat.core.domain.reels.ReelQueue
import dev.sadakat.qiraat.core.domain.reels.ReelsPrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class LastPosition(val ref: AyahRef, val mode: RecitationMode)

/** User preferences and playback memory, persisted across app restarts. */
@Suppress("TooManyFunctions") // One setter per setting.
interface QuranSettings {

    /** The recitation mode the user picked; defaults to [RecitationMode.ARABIC_BANGLA]. */
    val mode: Flow<RecitationMode>

    suspend fun setMode(mode: RecitationMode)

    /** Who reads the Bangla (with their recording's Arabic) in Arabic + Bangla; defaults to [BanglaVoice.DEFAULT]. */
    val banglaVoice: Flow<BanglaVoice>

    suspend fun setBanglaVoice(voice: BanglaVoice)

    /** Who recites in Arabic only; defaults to [ArabicReciter.DEFAULT]. */
    val arabicReciter: Flow<ArabicReciter>

    suspend fun setArabicReciter(reciter: ArabicReciter)

    /** Where playback last was; null before anything has played. */
    val lastPosition: Flow<LastPosition?>

    suspend fun saveLastPosition(position: LastPosition)

    /** The reader's comfort settings; defaults until the user changes one. */
    val readingPrefs: Flow<ReadingPrefs>

    /** Applies [transform] to the stored prefs atomically. */
    suspend fun updateReadingPrefs(transform: (ReadingPrefs) -> ReadingPrefs)

    /** The recitation speed last chosen; defaults to [PlaybackSpeed.X1]. */
    val playbackSpeed: Flow<PlaybackSpeed>

    suspend fun setPlaybackSpeed(speed: PlaybackSpeed)

    /** Whether the next surah begins when one ends; true until turned off. */
    val playOn: Flow<Boolean>

    suspend fun setPlayOn(on: Boolean)

    /**
     * Whether onboarding is behind the user. Someone updating from a version without onboarding
     * (who already has settings) counts as done, so only new installs see it.
     */
    val onboardingDone: Flow<Boolean>

    suspend fun setOnboardingDone(done: Boolean)

    /** Where the user is in Reels (the shuffled round and the position in it); null before the first reel. */
    val reelQueue: Flow<ReelQueue?>

    suspend fun saveReelQueue(queue: ReelQueue)

    /** Reels' own settings; defaults until the user changes one. */
    val reelsPrefs: Flow<ReelsPrefs>

    /** Applies [transform] to the stored Reels settings atomically. */
    suspend fun updateReelsPrefs(transform: (ReelsPrefs) -> ReelsPrefs)

    /** The plan being followed (one at a time); null without one. */
    val khatmPlan: Flow<KhatmPlan?>

    suspend fun setKhatmPlan(plan: KhatmPlan?)

    /** What is being memorised, and how well each ayah holds; null without a plan. */
    val hifzPlan: Flow<HifzPlan?>

    /** Changes the plan in one step: what another part of the app, or the watch, changes meanwhile isn't lost. */
    suspend fun updateHifzPlan(transform: (HifzPlan?) -> HifzPlan?)

    /** The [dev.sadakat.qiraat.core.domain.model.TranslationPack.key] to read; null for the recitation's own. */
    val translation: Flow<String?>

    suspend fun setTranslation(key: String?)

    /** When the app was used and last asked for a store rating. */
    val ratingMemory: Flow<RatingMemory>

    /** Applies [transform] to the stored rating memory atomically. */
    suspend fun updateRatingMemory(transform: (RatingMemory) -> RatingMemory)
}

/** Both choices of voice, which with the mode name the recordings that play ([RecitationMode.tracks]). */
val QuranSettings.voices: Flow<Voices> get() = combine(arabicReciter, banglaVoice, ::Voices)

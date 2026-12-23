package dev.sadakat.qiraat.core.testing

import dev.sadakat.qiraat.core.domain.hifz.HifzPlan
import dev.sadakat.qiraat.core.domain.khatm.KhatmPlan
import dev.sadakat.qiraat.core.domain.model.ArabicReciter
import dev.sadakat.qiraat.core.domain.model.BanglaVoice
import dev.sadakat.qiraat.core.domain.model.ReadingPrefs
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.player.PlaybackSpeed
import dev.sadakat.qiraat.core.domain.rating.RatingMemory
import dev.sadakat.qiraat.core.domain.reels.ReelQueue
import dev.sadakat.qiraat.core.domain.reels.ReelsPrefs
import dev.sadakat.qiraat.core.domain.repository.LastPosition
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** In-memory [QuranSettings]. */
@Suppress("TooManyFunctions") // One setter per setting.
class FakeQuranSettings(
    mode: RecitationMode = RecitationMode.ARABIC_BANGLA,
    lastPosition: LastPosition? = null,
    readingPrefs: ReadingPrefs = ReadingPrefs(),
    playbackSpeed: PlaybackSpeed = PlaybackSpeed.X1,
    banglaVoice: BanglaVoice = BanglaVoice.DEFAULT,
    onboardingDone: Boolean = true,
) : QuranSettings {

    override val mode = MutableStateFlow(mode)
    override val lastPosition = MutableStateFlow(lastPosition)
    override val readingPrefs = MutableStateFlow(readingPrefs)
    override val playbackSpeed = MutableStateFlow(playbackSpeed)
    override val playOn = MutableStateFlow(true)
    override val banglaVoice = MutableStateFlow(banglaVoice)
    override val arabicReciter = MutableStateFlow(ArabicReciter.DEFAULT)
    override val onboardingDone = MutableStateFlow(onboardingDone)
    override val reelQueue = MutableStateFlow<ReelQueue?>(null)
    override val reelsPrefs = MutableStateFlow(ReelsPrefs())
    override val khatmPlan = MutableStateFlow<KhatmPlan?>(null)
    override val hifzPlan = MutableStateFlow<HifzPlan?>(null)
    override val translation = MutableStateFlow<String?>(null)
    override val ratingMemory = MutableStateFlow(RatingMemory())

    override suspend fun setMode(mode: RecitationMode) {
        this.mode.value = mode
    }

    override suspend fun setBanglaVoice(voice: BanglaVoice) {
        banglaVoice.value = voice
    }

    override suspend fun setArabicReciter(reciter: ArabicReciter) {
        arabicReciter.value = reciter
    }

    override suspend fun saveLastPosition(position: LastPosition) {
        lastPosition.value = position
    }

    override suspend fun updateReadingPrefs(transform: (ReadingPrefs) -> ReadingPrefs) {
        readingPrefs.update(transform)
    }

    override suspend fun setPlaybackSpeed(speed: PlaybackSpeed) {
        playbackSpeed.value = speed
    }

    override suspend fun setPlayOn(on: Boolean) {
        playOn.value = on
    }

    override suspend fun setOnboardingDone(done: Boolean) {
        onboardingDone.value = done
    }

    override suspend fun saveReelQueue(queue: ReelQueue) {
        reelQueue.value = queue
    }

    override suspend fun updateReelsPrefs(transform: (ReelsPrefs) -> ReelsPrefs) {
        reelsPrefs.update(transform)
    }

    override suspend fun setKhatmPlan(plan: KhatmPlan?) {
        khatmPlan.value = plan
    }

    override suspend fun updateHifzPlan(transform: (HifzPlan?) -> HifzPlan?) {
        hifzPlan.update(transform)
    }

    override suspend fun setTranslation(key: String?) {
        translation.value = key
    }

    override suspend fun updateRatingMemory(transform: (RatingMemory) -> RatingMemory) {
        ratingMemory.update(transform)
    }
}

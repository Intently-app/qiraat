package dev.sadakat.qiraat.shared.presentation.player

import dev.sadakat.qiraat.core.domain.model.ArabicReciter
import dev.sadakat.qiraat.core.domain.model.BanglaVoice
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.player.PlaybackSpeed
import dev.sadakat.qiraat.core.domain.player.RepeatSetting
import dev.sadakat.qiraat.core.domain.player.SleepOption

/** Everything the full player can do; the host binds it to [PlayerViewModel] and navigation. */
data class PlayerActions(
    val onClose: () -> Unit = {},
    val onTogglePlayPause: () -> Unit = {},
    val onPrevious: () -> Unit = {},
    val onNext: () -> Unit = {},
    /** Moves to a position (ms) in the whole surah. */
    val onSeek: (Long) -> Unit = {},
    val onModeChange: (RecitationMode) -> Unit = {},
    val onVoiceChange: (BanglaVoice) -> Unit = {},
    val onReciterChange: (ArabicReciter) -> Unit = {},
    val onRepeatChange: (RepeatSetting) -> Unit = {},
    val onSpeedChange: (PlaybackSpeed) -> Unit = {},
    /** Starts a sleep timer, or cancels it with null. */
    val onSleepTimerChange: (SleepOption?) -> Unit = {},
    val onOpenReader: (surah: Int, ayah: Int) -> Unit = { _, _ -> },
    val onStop: () -> Unit = {},
)

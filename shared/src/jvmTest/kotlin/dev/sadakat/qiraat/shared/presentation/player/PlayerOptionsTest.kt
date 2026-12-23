package dev.sadakat.qiraat.shared.presentation.player

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.domain.model.ArabicReciter
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.model.Voices
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.PlaybackProgress
import dev.sadakat.qiraat.core.domain.player.RepeatSetting
import dev.sadakat.qiraat.core.domain.player.SleepTimerStatus
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.shared.designsystem.CelestialTheme
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class PlayerOptionsTest {

    @Test
    fun `every option is whole on the narrowest phone, whoever recites`() = runComposeUiTest {
        val state = PlayerUiState(
            nowPlaying = NowPlaying(
                surah = 18,
                ayah = 2,
                track = Track.ARABIC,
                mode = RecitationMode.ARABIC_ONLY,
                isPlaying = false,
                isBuffering = false,
                repeat = RepeatSetting.Range(1, 110, 10),
            ),
            voices = Voices(arabic = ArabicReciter.entries.last()),
            sleepTimer = SleepTimerStatus.EndOfSurah,
        )
        setContent {
            CelestialTheme(night = true, reduceMotion = true) {
                PlayerScreen(
                    state,
                    WordPointer.Off,
                    { PlaybackProgress.START },
                    PlayerActions(),
                    Modifier.size(320.dp, 568.dp),
                )
            }
        }
        val player = onNodeWithTag("player").getUnclippedBoundsInRoot()
        for (tag in listOf("player_mode", "player_repeat", "player_speed", "player_sleep")) {
            val bounds = onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertTrue(tag, bounds.left >= player.left && bounds.right <= player.right)
            assertTrue(tag, bounds.bottom <= player.bottom)
        }
    }
}

package dev.sadakat.qiraat.cast

import androidx.media3.common.Player
import dev.sadakat.qiraat.core.domain.player.Speakers

/** Google Cast on this phone: the [speakers] in reach, and Media3's [player] for the one in use. */
class Casting(val speakers: Speakers, val player: Player)

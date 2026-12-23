package dev.sadakat.qiraat.shared.app

import kotlinx.serialization.Serializable

/** The four tabs. */
@Serializable
data object TabsRoute

/** One surah in the reader, opened at [ayah] (0 = the top). */
@Serializable
data class ReaderRoute(val surah: Int, val ayah: Int = 0)

/** The full player, over everything. */
@Serializable
data object PlayerRoute

/** Your listening. */
@Serializable
data object ProgressRoute

/** About and credits. */
@Serializable
data object AboutRoute

/** Today's ayahs to memorise, one at a time. */
@Serializable
data object HifzRoute

/** The passages saved from Reels. */
@Serializable
data object SavedRoute

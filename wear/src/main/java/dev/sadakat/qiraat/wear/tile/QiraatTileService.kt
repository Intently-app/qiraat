package dev.sadakat.qiraat.wear.tile

import androidx.wear.tiles.Material3TileService

/**
 * The base of the app's tiles, in its colours. Hilt puts a class of its own between a tile and its base, and
 * can't do that for a base whose constructor has default arguments, as [Material3TileService]'s has.
 */
abstract class QiraatTileService : Material3TileService(false, QuranTileColorScheme, null)

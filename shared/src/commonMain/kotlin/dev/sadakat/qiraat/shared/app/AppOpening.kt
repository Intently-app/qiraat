package dev.sadakat.qiraat.shared.app

/** A place in the app that something outside it (a widget) opens. */
sealed interface AppOpening {
    data object Home : AppOpening
    data object Player : AppOpening
    data object Progress : AppOpening

    /** The reader of [surah], at [ayah]. */
    data class Reader(val surah: Int, val ayah: Int) : AppOpening
}

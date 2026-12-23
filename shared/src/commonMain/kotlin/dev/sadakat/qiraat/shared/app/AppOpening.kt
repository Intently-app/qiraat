package dev.sadakat.qiraat.shared.app

/** A place in the app that something outside it (a widget, a link) opens. */
sealed interface AppOpening {
    data object Home : AppOpening
    data object Player : AppOpening
    data object Progress : AppOpening

    /** The reader of [surah], at [ayah]; 0 is its top. */
    data class Reader(val surah: Int, val ayah: Int) : AppOpening
}

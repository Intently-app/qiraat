package dev.sadakat.qandeel.core.data

/** Informational logging, per platform (Log on Android, NSLog on iOS). */
internal expect fun logInfo(tag: String, message: String, error: Throwable? = null)

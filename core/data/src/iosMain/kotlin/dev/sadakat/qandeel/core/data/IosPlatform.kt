package dev.sadakat.qandeel.core.data

import platform.Foundation.NSLog

internal actual fun logInfo(tag: String, message: String, error: Throwable?) {
    if (error == null) NSLog("%s: %s", tag, message) else NSLog("%s: %s (%s)", tag, message, error.toString())
}

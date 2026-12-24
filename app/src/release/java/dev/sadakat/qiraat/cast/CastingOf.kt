package dev.sadakat.qiraat.cast

import android.content.Context

/** No casting in the release yet: it is to be tried on a real speaker first (the debug build has it). */
@Suppress("UnusedParameter", "FunctionOnlyReturningNull") // The debug build's needs the context, and may answer.
fun castingOf(context: Context): Casting? = null

package dev.sadakat.qiraat.shared.presentation.components

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * [one] when [count] is 1, or else [other], with [args] in it. The app's text is English on every phone, but a
 * plural resource goes by the phone's language: on an Indonesian one it would read "1 surahs heard".
 */
@Composable
internal fun countedText(count: Int, one: StringResource, other: StringResource, vararg args: Any): String =
    stringResource(if (count == 1) one else other, *args)

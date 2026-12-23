package dev.sadakat.qiraat.wear.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import dev.sadakat.qiraat.core.designsystem.QiraatTheme

/** A few words in place of a screen's content, in the middle, where a round display is widest. */
@Composable
internal fun ScreenMessage(text: String, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxSize().padding(horizontal = QiraatTheme.spacing.xl),
    ) {
        Text(text = text, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
    }
}

package dev.sadakat.qiraat.wear.presentation.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.style.TextAlign
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import dev.sadakat.qiraat.core.designsystem.QiraatTheme
import dev.sadakat.qiraat.wear.testing.wearSnapshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The watch theme on a round screen: brand roles on black, Arabic at the watch size. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.WearOSLargeRound)
class QiraatWearThemeScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun theme() = composeRule.wearSnapshot("wear_theme_large_round") { Specimen() }
}

@Composable
private fun Specimen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(QiraatTheme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(QiraatTheme.spacing.sm, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Al-Kahf 18:10", style = MaterialTheme.typography.titleMedium)
        Text(
            text = "رَبَّنَآ ءَاتِنَا مِن لَّدُنكَ رَحْمَةً",
            style = QiraatTheme.arabic.watchBody,
            color = QiraatTheme.colors.arabicText,
            textAlign = TextAlign.Center,
        )
        Button(onClick = {}) { Text("Continue") }
    }
}

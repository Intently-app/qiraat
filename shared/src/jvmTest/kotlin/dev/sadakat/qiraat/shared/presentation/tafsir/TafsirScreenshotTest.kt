package dev.sadakat.qiraat.shared.presentation.tafsir

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.sadakat.qiraat.core.domain.repository.TafsirLanguage
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.effects.CelestialSky
import dev.sadakat.qiraat.shared.designsystem.kit.GlassSurface
import dev.sadakat.qiraat.shared.designsystem.phoneSnapshot
import org.junit.Test

/** The explanation of 113:2, as bundled: as it is offered, and with a choice of both languages. */
class TafsirScreenshotTest {

    @Test
    fun englishAtNight() = sheet(
        "tafsir_english_night",
        night = true,
        TafsirLanguage.ENGLISH,
        TafsirLanguage.offered,
        text =
        "“From the evils of the harms of all creation.”",
    )

    @Test
    fun banglaAtDawn() = sheet(
        "tafsir_bangla_dawn",
        night = false,
        TafsirLanguage.BANGLA,
        TafsirLanguage.entries,
        text =
        "কষ্টদায়ক সকল সৃষ্টির অনিষ্ট থেকে।",
    )

    private fun sheet(
        name: String,
        night: Boolean,
        language: TafsirLanguage,
        languages: List<TafsirLanguage>,
        text: String,
    ) = phoneSnapshot(name, night = night) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            CelestialSky(Modifier.fillMaxSize())
            GlassSurface(Modifier.padding(Celestial.spacing.sm), strong = true) {
                TafsirContent(
                    TafsirUi(113, "Al-Falaq", 2, 2, "مِن شَرِّ مَا خَلَقَ", language, text, languages),
                    onLanguageChange = {},
                    onPrevious = {},
                    onNext = {},
                    modifier = Modifier.padding(Celestial.spacing.gutter),
                )
            }
        }
    }
}

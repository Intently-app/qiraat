package dev.sadakat.qiraat.shared.presentation.components

import dev.sadakat.qiraat.core.domain.model.Ayah
import java.io.File

/** An ayah taller than a small phone, as bundled: Al-Baqara 2:187, and the ones around it. */
internal object LongAyah {
    private const val NUMBER = 187

    val ayah: Ayah by lazy { bundled(NUMBER) }
    val before: Ayah by lazy { bundled(NUMBER - 1) }
    val after: Ayah by lazy { bundled(NUMBER + 1) }

    private val text = File("../core/data/src/androidMain/assets/quran/text/002.json").readText()

    private fun bundled(number: Int): Ayah {
        val found = Regex("\"n\":$number,.*?\"ar\":\"([^\"]+)\",\"en\":\"((?:[^\"\\\\]|\\\\.)+)\"").find(text)
        val (arabic, english) = requireNotNull(found).destructured
        // Al-Faatiha's seven come first.
        return Ayah(2, number, number + 7, arabic, english.replace("\\\"", "\""), "")
    }
}

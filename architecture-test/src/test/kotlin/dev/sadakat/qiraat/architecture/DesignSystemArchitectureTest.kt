package dev.sadakat.qiraat.architecture

import org.junit.Test
import java.io.File

/**
 * The design system is shared by a Material 3 phone and a Wear Material 3 watch, so it depends on
 * Compose UI only. Its reference palettes are read by theme code alone: screens pick semantic roles.
 * It also owns the app's single font source.
 */
class DesignSystemArchitectureTest {

    private val designSystem = "dev.sadakat.qiraat.core.designsystem"

    @Test
    fun `the design system depends on neither Material library, Wear, nor the app's layers`() {
        val forbidden = listOf(
            "androidx.compose.material.",
            "androidx.compose.material3.",
            "androidx.wear.",
            "dev.sadakat.qiraat.core.domain.",
            "dev.sadakat.qiraat.core.data.",
        )
        val violations = projectFiles()
            .filter { it.packagee?.name?.startsWith(designSystem) == true }
            .flatMap { file ->
                file.imports
                    .filter { import -> forbidden.any { import.name.startsWith(it) } }
                    .map { "${file.path}: forbidden import ${it.name}" }
            }
        report(violations, "The design system must stay Compose-UI only:")
    }

    @Test
    fun `only theme code reads the reference palettes`() {
        val allowed =
            listOf(designSystem, "dev.sadakat.qiraat.ui.theme", "dev.sadakat.qiraat.wear.presentation.theme")
        val violations = projectFiles()
            .filter { "/src/main/" in it.path }
            .filterNot { file -> allowed.any { file.packagee?.name?.startsWith(it) == true } }
            .flatMap { file ->
                file.imports
                    .filter { it.name.startsWith("$designSystem.ref.") }
                    .map { "${file.path}: ${it.name} — use a semantic role from QiraatTheme.colors" }
            }
        report(violations, "Reference tokens used outside theme code:")
    }

    /** `inkFaint` can't be read where the sky's glow and nebula fall, so each text in it is checked by hand. */
    @Test
    fun `faint text stays in the places known to be away from the glow`() {
        val checked = listOf("ShareCard.kt", "PlayerSheets.kt", "OnboardingScreen.kt")
        val faintText = Regex("""(?:color\s*=|\belse)\s*(?:\w+\.)*inkFaint\b(?!\.copy)""")
        val violations = projectFiles()
            .filter { "/shared/src/commonMain/" in it.path }
            .filterNot { file -> checked.any { file.path.endsWith("/$it") } }
            .filter { faintText.containsMatchIn(it.code) }
            .map { "${it.path}: use inkMuted, or ink on the recited ayah" }
        report(violations, "Text in inkFaint outside the checked places:")
    }

    @Test
    fun `fonts live in the design system only`() {
        val fontDirs = listOf("app", "wear").map { File(projectRoot, "$it/src/main/res/font") }.filter { it.exists() }
        val fontRefs = appMainFiles()
            .filter { "R.font." in it.code }
            .map { "${it.path}: R.font — use QiraatFonts" }
        report(
            fontDirs.map {
                "${it.path}: move fonts to core/designsystem"
            } + fontRefs,
            "Fonts outside the design system:",
        )
    }
}

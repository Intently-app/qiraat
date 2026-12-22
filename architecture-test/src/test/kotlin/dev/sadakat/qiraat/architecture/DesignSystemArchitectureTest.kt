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

    /**
     * `inkFaint` can't be read as text where the sky's glow and nebula fall, so every use is counted here:
     * marks, and the text on the share card and the repeat sheet, which are away from the glow.
     */
    @Test
    fun `faint ink stays in the places known to be away from the glow`() {
        val known = mapOf(
            "Sheet.kt" to 1,
            "Choices.kt" to 2,
            "Octagram.kt" to 1,
            "ReelsScreen.kt" to 1,
            "SurahRow.kt" to 1,
            "ShareCard.kt" to 1,
            "PlayerSheets.kt" to 1,
            "CelestialColors.kt" to 1,
            "CelestialTokenValues.kt" to 2,
        )
        val faint = Regex("""\binkFaint\b""")
        val violations = projectFiles()
            .filter { "/shared/src/commonMain/" in it.path }
            .map { it to faint.findAll(it.code).count() }
            .filter { (file, uses) -> uses > (known[file.path.substringAfterLast('/')] ?: 0) }
            .map { (file, _) -> "${file.path}: use inkMuted for text, or ink on the recited ayah" }
        report(violations, "New uses of inkFaint:")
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

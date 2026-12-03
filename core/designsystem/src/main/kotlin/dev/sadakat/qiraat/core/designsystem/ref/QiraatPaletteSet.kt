package dev.sadakat.qiraat.core.designsystem.ref

import androidx.compose.runtime.Immutable

/**
 * The tonal palettes one look is built from. The [dev.sadakat.qiraat.core.designsystem.color.QiraatColors]
 * builders take a set, so the same role mappings dress every look: only the palettes — and the page
 * tone's tone numbers — differ. Every set shares Material's standard error palette.
 */
@Immutable
data class QiraatPaletteSet(
    val primary: TonalPalette,
    val secondary: TonalPalette,
    val tertiary: TonalPalette,
    val neutral: TonalPalette,
    val neutralVariant: TonalPalette,
    val error: TonalPalette,
) {
    companion object {
        /** The brand's palettes: deep green, sage, gold over warm paper. */
        val Mushaf = QiraatPaletteSet(
            primary = QiraatPalettes.primary,
            secondary = QiraatPalettes.secondary,
            tertiary = QiraatPalettes.tertiary,
            neutral = QiraatPalettes.neutral,
            neutralVariant = QiraatPalettes.neutralVariant,
            error = QiraatPalettes.error,
        )

        /** Material 3's baseline palettes, from its seed #6750A4. */
        val Baseline = QiraatPaletteSet(
            primary = QiraatPalettes.baselinePrimary,
            secondary = QiraatPalettes.baselineSecondary,
            tertiary = QiraatPalettes.baselineTertiary,
            neutral = QiraatPalettes.baselineNeutral,
            neutralVariant = QiraatPalettes.baselineNeutralVariant,
            error = QiraatPalettes.error,
        )
    }
}

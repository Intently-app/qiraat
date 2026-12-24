package dev.sadakat.qiraat.core.domain.model

/** How big the Quran's Arabic is drawn, relative to the default. */
enum class ArabicTextSize(val scale: Float) {
    SMALL(0.85f),
    MEDIUM(1f),
    LARGE(1.2f),
    XLARGE(1.45f),
    XXLARGE(1.75f),
}

/** The page: follow the system's light or dark, or always light (Dawn, on warm parchment) or dark (Night). */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * The app's visual language: the brand's mushaf look, stock Material 3, Material 3 Expressive or
 * frosted glass. It changes the chrome (surfaces, shapes, type, motion), never the Quran's text.
 */
enum class UiStyle { MUSHAF, MATERIAL, EXPRESSIVE, GLASS }

/** The language of the meaning shown under each Arabic word, or [OFF] for the ayah's text alone. */
enum class WordByWord { OFF, ENGLISH, BANGLA }

/** The reader's comfort settings. */
data class ReadingPrefs(
    val arabicTextSize: ArabicTextSize = ArabicTextSize.MEDIUM,
    /** Show the recitation mode's translation under each ayah. */
    val showTranslation: Boolean = true,
    /** Keep the reciting ayah in view while audio plays. */
    val followAlong: Boolean = true,
    /** Each Arabic word's meaning under it, lit with the word as it is recited. */
    val wordByWord: WordByWord = WordByWord.OFF,
    /** Letters coloured by the rule of tajweed they are read with. */
    val tajweed: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Wallpaper colors (Android 12+) instead of the brand's. */
    val dynamicColor: Boolean = false,
    val uiStyle: UiStyle = UiStyle.MUSHAF,
    /** Still the sky and the lamp: no drifting, turning or twinkling. */
    val reduceMotion: Boolean = false,
)

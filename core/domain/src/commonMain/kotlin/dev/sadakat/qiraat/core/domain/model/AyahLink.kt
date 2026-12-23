package dev.sadakat.qiraat.core.domain.model

/**
 * An ayah's address on the website, https://qiraat.liveintently.app/surah/18-al-kahf/#ayah-10: a link to share,
 * which the app opens itself where it is installed.
 */
object AyahLink {

    private const val SITE = "https://qiraat.liveintently.app/surah/"
    private const val AYAH = "ayah-"

    fun of(surah: Surah, ayah: Int): String = "$SITE${surah.number}-${slug(surah.nameEnglish)}/#$AYAH$ayah"

    /**
     * Where [url] leads: its surah and ayah, or ayah 0 for a surah's page as a whole. Null for any other
     * address, or an ayah there isn't. Only the numbers count, so a renamed surah's old links still open.
     */
    fun parse(url: String): AyahRef? {
        if (!url.startsWith(SITE)) return null
        val page = url.removePrefix(SITE).substringBefore('#')
        val fragment = url.substringAfter('#', "")
        val surah = page.substringBefore('-').toIntOrNull()?.takeIf { it in 1..QuranMeta.SURAH_COUNT }
        val ayah = if (fragment.startsWith(AYAH)) fragment.removePrefix(AYAH).toIntOrNull() else 0
        return when {
            surah == null || ayah == null -> null
            fragment.startsWith(AYAH) && ayah !in 1..QuranMeta.ayahCount(surah) -> null
            else -> AyahRef(surah, ayah)
        }
    }

    /**
     * The website's spelling of a surah's name in its addresses: al-fatiha for Al-Faatiha. The same rules as
     * its `tools/import-quran.mjs`.
     */
    private fun slug(name: String): String = name.lowercase()
        .replace("aa", "a").replace("ee", "i").replace("oo", "u").replace("ii", "i").replace("uu", "u")
        .replace(Regex("['’`]"), "")
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
}

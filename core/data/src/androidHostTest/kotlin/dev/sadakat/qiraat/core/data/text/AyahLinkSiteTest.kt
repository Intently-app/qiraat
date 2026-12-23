package dev.sadakat.qiraat.core.data.text

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.core.data.quranAssets
import dev.sadakat.qiraat.core.domain.model.AyahLink
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AyahLinkSiteTest {

    /** The names in the addresses of the website's 114 surah pages, as they were on 2026-12-23. */
    private val pages = (
        "al-fatiha al-baqara al-i-imran an-nisa al-maida al-anam al-araf al-anfal at-tawba yunus " +
            "hud yusuf ar-rad ibrahim al-hijr an-nahl al-isra al-kahf maryam ta-ha al-anbiya al-hajj " +
            "al-muminun an-nur al-furqan ash-shuara an-naml al-qasas al-ankabut ar-rum luqman as-sajda " +
            "al-ahzab saba fatir yasin as-saffat sad az-zumar ghafir fussilat ash-shura az-zukhruf " +
            "ad-dukhan al-jathiya al-ahqaf muhammad al-fath al-hujurat qaf adh-dhariyat at-tur an-najm " +
            "al-qamar ar-rahman al-waqia al-hadid al-mujadila al-hashr al-mumtahana as-saff al-jumua " +
            "al-munafiqun at-taghabun at-talaq at-tahrim al-mulk al-qalam al-haqqa al-maarij nuh " +
            "al-jinn al-muzzammil al-muddaththir al-qiyama al-insan al-mursalat an-naba an-naziat abasa " +
            "at-takwir al-infitar al-mutaffifin al-inshiqaq al-buruj at-tariq al-ala al-ghashiya " +
            "al-fajr al-balad ash-shams al-lail ad-dhuha ash-sharh at-tin al-alaq al-qadr al-bayyina " +
            "az-zalzala al-adiyat al-qaria at-takathur al-asr al-humaza al-fil quraish al-maun " +
            "al-kawthar al-kafirun an-nasr al-masad al-ikhlas al-falaq an-nas"
        ).split(' ')

    @Test
    fun `every surah's link is its page on the website`() = runBlocking {
        val surahs = AssetQuranText(
            ApplicationProvider.getApplicationContext<android.content.Context>().quranAssets(),
        ).surahs()
        assertEquals(
            pages.mapIndexed { index, page -> "https://qiraat.liveintently.app/surah/${index + 1}-$page/#ayah-1" },
            surahs.map { AyahLink.of(it, 1) },
        )
    }
}

package dev.sadakat.qiraat.core.domain.model

import dev.sadakat.qiraat.core.testing.TestQuran
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AyahLinkTest {

    private val site = "https://qiraat.liveintently.app"

    @Test
    fun `a link leads back to its ayah`() {
        val link = AyahLink.of(TestQuran.surah(2), 255)
        assertEquals("$site/surah/2-al-baqara/#ayah-255", link)
        assertEquals(AyahRef(2, 255), AyahLink.parse(link))
    }

    @Test
    fun `a surah's page is the surah from its top, whatever its name is spelled like`() {
        assertEquals(AyahRef(18, 0), AyahLink.parse("$site/surah/18-al-kahf/"))
        assertEquals(AyahRef(18, 0), AyahLink.parse("$site/surah/18-the-cave/#listen"))
        assertEquals(AyahRef(18, 10), AyahLink.parse("$site/surah/18/#ayah-10".replace("/18/", "/18-/")))
    }

    @Test
    fun `an ayah there isn't leads to the surah, and what a browser adds changes nothing`() {
        for (ayah in listOf("8", "0", "one", "", "99999999999")) {
            assertEquals(ayah, AyahRef(1, 0), AyahLink.parse("$site/surah/1-al-fatiha/#ayah-$ayah"))
        }
        assertEquals(AyahRef(18, 16), AyahLink.parse("$site/surah/18-al-kahf/#ayah-16:~:text=cave"))
    }

    @Test
    fun `other addresses lead nowhere`() {
        for (url in listOf(
            "$site/",
            "$site/surah/",
            "$site/surah/115-none/",
            "https://example.com/surah/1-al-fatiha/#ayah-1",
        )) {
            assertNull(url, AyahLink.parse(url))
        }
    }
}

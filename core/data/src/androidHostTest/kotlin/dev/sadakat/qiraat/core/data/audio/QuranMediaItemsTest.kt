package dev.sadakat.qiraat.core.data.audio

import androidx.media3.common.C
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.core.domain.audio.QuranAudioUrls
import dev.sadakat.qiraat.core.domain.model.ArabicReciter
import dev.sadakat.qiraat.core.domain.model.BanglaVoice
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.model.Voices
import dev.sadakat.qiraat.core.testing.TestQuran
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuranMediaItemsTest {

    private val alBaqara = TestQuran.surah(2)

    @Test
    fun `build maps every queue entry to a media item`() {
        val items = QuranMediaItems.build(alBaqara, RecitationMode.ARABIC_ENGLISH, Voices())

        assertEquals(574, items.size)
        assertEquals("2:0:ar", items[0].mediaId)
        assertEquals("2:0:en", items[1].mediaId)
        assertEquals("2:286:en", items.last().mediaId)
    }

    @Test
    fun `a file with the next verse in it is clipped where its own ends`() {
        val items = QuranMediaItems.build(
            alBaqara,
            RecitationMode.ARABIC_ONLY,
            Voices(arabic = ArabicReciter.HUSARY_MUALLIM),
        )

        // After the basmala: 2:145, then 2:146.
        assertEquals("2:145:ar.husary-muallim", items[145].mediaId)
        assertEquals(66_800L, items[145].clippingConfiguration.endPositionMs)
        assertEquals(C.TIME_END_OF_SOURCE, items[146].clippingConfiguration.endPositionMs)
    }

    @Test
    fun `build streams the file url of each track without a custom cache key`() {
        val items = QuranMediaItems.build(alBaqara, RecitationMode.ARABIC_BANGLA, Voices())

        // The Bangla intro, then 2:1 on both tracks (global ayah 8).
        assertEquals(
            "${QuranAudioUrls.HF_DATASET}/bangla/bangla-translation-verses/intro/002.mp3",
            items[0].localConfiguration?.uri.toString(),
        )
        assertEquals(
            QuranAudioUrls.verse(Track.ARABIC, 8).url,
            items[1].localConfiguration?.uri.toString(),
        )
        assertEquals(
            QuranAudioUrls.verse(Track.BANGLA, 8).url,
            items[2].localConfiguration?.uri.toString(),
        )
        assertNull(items[0].localConfiguration?.customCacheKey)
    }

    @Test
    fun `build queues the voice's own arabic and bangla`() {
        val toha = QuranMediaItems.build(
            alBaqara,
            RecitationMode.ARABIC_BANGLA,
            Voices(bangla = BanglaVoice.SAYED_ISMAT_TOHA),
        )
        val baezeed = QuranMediaItems.build(
            alBaqara,
            RecitationMode.ARABIC_BANGLA,
            Voices(bangla = BanglaVoice.SHAREEF_BAEZEED_MAHMOOD),
        )

        // Toha's intro has no Arabic in it, so Basit's basmala plays before it.
        assertEquals("2:0:ar.basit", toha[0].mediaId)
        assertEquals("2:0:bn.toha", toha[1].mediaId)
        assertEquals("2:1:ar.basit", toha[2].mediaId)
        assertEquals("2:1:bn.toha", toha[3].mediaId)
        assertEquals("2:286:bn.toha", toha.last().mediaId)
        assertEquals("2:0:ar.sudais", baezeed[0].mediaId)
        assertEquals("2:0:bn.baezeed", baezeed[1].mediaId)
    }

    @Test
    fun `build titles the basmala and each ayah`() {
        val items = QuranMediaItems.build(alBaqara, RecitationMode.ARABIC_ENGLISH, Voices())

        assertEquals("Al-Baqara · Bismillah", items[0].mediaMetadata.title)
        assertEquals("Al-Baqara 2:1", items[2].mediaMetadata.title)
        assertEquals("Al-Baqara 2:286", items.last().mediaMetadata.title)
    }

    @Test
    fun `build sets the artist per track and the surah as album`() {
        val arabicEnglish = QuranMediaItems.build(alBaqara, RecitationMode.ARABIC_ENGLISH, Voices())
        val islamicFoundation = QuranMediaItems.build(alBaqara, RecitationMode.ARABIC_BANGLA, Voices())
        val toha = QuranMediaItems.build(
            alBaqara,
            RecitationMode.ARABIC_BANGLA,
            Voices(bangla = BanglaVoice.SAYED_ISMAT_TOHA),
        )
        val baezeed = QuranMediaItems.build(
            alBaqara,
            RecitationMode.ARABIC_BANGLA,
            Voices(bangla = BanglaVoice.SHAREEF_BAEZEED_MAHMOOD),
        )

        assertEquals("Mishary Alafasy", arabicEnglish[0].mediaMetadata.artist)
        assertEquals("Saheeh International", arabicEnglish[1].mediaMetadata.artist)
        assertEquals("Bangla translation", islamicFoundation[0].mediaMetadata.artist)
        assertEquals("Abdul Basit Abdus Samad", toha[0].mediaMetadata.artist)
        assertEquals("Sayed Ismat Toha", toha[1].mediaMetadata.artist)
        assertEquals("Abdur-Rahman As-Sudais", baezeed[0].mediaMetadata.artist)
        assertEquals("Shareef Baezeed Mahmood", baezeed[1].mediaMetadata.artist)
        assertEquals("Al-Baqara", arabicEnglish[0].mediaMetadata.albumTitle)
    }
}

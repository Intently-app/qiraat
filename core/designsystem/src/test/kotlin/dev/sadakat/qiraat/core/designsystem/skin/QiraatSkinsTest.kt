package dev.sadakat.qiraat.core.designsystem.skin

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.sadakat.qiraat.core.designsystem.color.QiraatColors
import dev.sadakat.qiraat.core.designsystem.color.darkQiraatColors
import dev.sadakat.qiraat.core.designsystem.color.lightQiraatColors
import dev.sadakat.qiraat.core.designsystem.scale.QiraatMotion
import dev.sadakat.qiraat.core.designsystem.scale.QiraatRadius
import dev.sadakat.qiraat.core.designsystem.scale.QiraatSprings
import dev.sadakat.qiraat.core.designsystem.scale.QiraatSurfaces
import dev.sadakat.qiraat.core.designsystem.shape.QiraatBadge
import dev.sadakat.qiraat.core.designsystem.shape.QiraatBadgeShape
import dev.sadakat.qiraat.core.designsystem.type.QiraatUiType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QiraatSkinsTest {

    @Test
    fun `the mushaf skins on light and dark are the brand's look, unchanged`() {
        assertEquals(
            QiraatSkin(style = QiraatStyle.MUSHAF, tone = QiraatTone.LIGHT, colors = lightQiraatColors()),
            QiraatSkins.of(QiraatStyle.MUSHAF, QiraatTone.LIGHT),
        )
        assertEquals(
            QiraatSkin(style = QiraatStyle.MUSHAF, tone = QiraatTone.DARK, colors = darkQiraatColors()),
            QiraatSkins.of(QiraatStyle.MUSHAF, QiraatTone.DARK),
        )
    }

    @Test
    fun `there is a skin for every style on every tone`() {
        val all = QiraatSkins.all

        assertEquals(QiraatStyle.entries.size * QiraatTone.entries.size, all.size)
        QiraatStyle.entries.forEach { style ->
            QiraatTone.entries.forEach { tone ->
                val skin = QiraatSkins.of(style, tone)
                assertEquals(style, skin.style)
                assertEquals(tone, skin.tone)
                assertEquals(tone == QiraatTone.DARK, skin.colors.isDark)
            }
        }
    }

    @Test
    fun `each style wears its own badge, type and radius`() {
        val expected = mapOf(
            QiraatStyle.MUSHAF to Triple(QiraatBadge(QiraatBadgeShape.OCTAGRAM), QiraatUiType(), QiraatRadius()),
            QiraatStyle.MATERIAL to Triple(
                QiraatBadge(QiraatBadgeShape.CIRCLE, filled = true),
                QiraatUiType.sans(),
                QiraatRadius(xs = 4.dp, sm = 8.dp, md = 12.dp, lg = 16.dp, xl = 28.dp),
            ),
            QiraatStyle.EXPRESSIVE to Triple(
                QiraatBadge(QiraatBadgeShape.COOKIE, filled = true),
                QiraatUiType.emphasized(),
                QiraatRadius(xs = 8.dp, sm = 12.dp, md = 16.dp, lg = 20.dp, xl = 32.dp),
            ),
            QiraatStyle.GLASS to Triple(
                QiraatBadge(QiraatBadgeShape.OCTAGRAM),
                QiraatUiType.sans(headingWeight = FontWeight.Medium),
                QiraatRadius(xs = 8.dp, sm = 12.dp, md = 16.dp, lg = 24.dp, xl = 32.dp),
            ),
        )
        QiraatSkins.all.forEach { skin ->
            val (badge, type, radius) = expected.getValue(skin.style)
            assertEquals("${skin.style} ${skin.tone} badge", badge, skin.badge)
            assertEquals("${skin.style} ${skin.tone} type", type, skin.type)
            assertEquals("${skin.style} ${skin.tone} radius", radius, skin.radius)
        }
    }

    @Test
    fun `expressive moves on its springs, floats its chrome, glass does not shadow`() {
        val expressive = QiraatSkins.of(QiraatStyle.EXPRESSIVE, QiraatTone.LIGHT)
        assertEquals(QiraatSprings.Expressive, expressive.motion.springs)
        assertEquals(12.dp, expressive.surfaces.floatingInset)
        assertEquals(6.dp, expressive.surfaces.shadow)

        val glass = QiraatSkins.of(QiraatStyle.GLASS, QiraatTone.LIGHT)
        assertEquals(QiraatMotion(), glass.motion)
        assertEquals(0.dp, glass.surfaces.shadow)
    }

    @Test
    fun `sepia is a light page that keeps its style's accents`() {
        QiraatStyle.entries.forEach { style ->
            val sepia = QiraatSkins.of(style, QiraatTone.SEPIA).colors
            val light = QiraatSkins.of(style, QiraatTone.LIGHT).colors

            assertFalse(sepia.isDark)
            assertNotEquals(light.surface, sepia.surface)
            listOf(
                QiraatColors::primary, QiraatColors::onPrimary, QiraatColors::primaryContainer,
                QiraatColors::onPrimaryContainer, QiraatColors::inversePrimary, QiraatColors::secondary,
                QiraatColors::onSecondary, QiraatColors::secondaryContainer, QiraatColors::onSecondaryContainer,
                QiraatColors::tertiary, QiraatColors::onTertiary, QiraatColors::tertiaryContainer,
                QiraatColors::onTertiaryContainer, QiraatColors::error, QiraatColors::onError,
                QiraatColors::errorContainer, QiraatColors::onErrorContainer, QiraatColors::playingAyahHighlight,
                QiraatColors::onPlayingAyahHighlight, QiraatColors::currentWordHighlight,
                QiraatColors::onCurrentWordHighlight, QiraatColors::currentWord,
                QiraatColors::currentWordOnHighlight, QiraatColors::upcomingWordOnHighlight, QiraatColors::ornament,
                QiraatColors::progressTrack,
            ).forEach { role ->
                assertEquals("$style keeps ${role.name} in sepia", role.get(light), role.get(sepia))
            }
        }
    }

    @Test
    fun `only glass lets the page show through`() {
        QiraatSkins.all.forEach { skin ->
            assertEquals(skin.style == QiraatStyle.GLASS, skin.surfaces.isTranslucent)
        }
    }

    @Test
    fun `the mushaf type scale is the default one`() {
        assertEquals(QiraatUiType(), QiraatUiType.mushaf())
    }
}

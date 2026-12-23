package dev.sadakat.qiraat.wear.tile

import android.app.Activity
import android.app.Application
import android.graphics.Color
import android.os.Looper
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.wear.protolayout.DeviceParametersBuilders
import androidx.wear.protolayout.LayoutElementBuilders.Layout
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.protolayout.expression.VersionBuilders.VersionInfo
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.modifiers.clickable
import androidx.wear.tiles.renderer.TileRenderer
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import dev.sadakat.qiraat.core.data.link.KhatmMessage
import dev.sadakat.qiraat.core.domain.khatm.KhatmPiece
import dev.sadakat.qiraat.core.domain.khatm.KhatmStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Khatm tile: which state the phone's message comes to, and each state's words, taps and look. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = RobolectricDeviceQualifiers.WearOSLargeRound)
class KhatmTileTest {

    private val today = KhatmStatus(
        day = 3,
        days = 30,
        portion = listOf(KhatmPiece(2, 253, 286), KhatmPiece(3, 0, 92)),
        portionHeard = 0.4f,
        portionLeftMs = 74 * 60_000,
        goalHeard = 0.08f,
        left = listOf(KhatmPiece(3, 0, 92)),
    )

    private val labels = KhatmTileLabels(
        name = "Khatm",
        noPlan = "Plan a Khatm in Qira’at on your phone",
        outOfTouch = "Open Qira’at on your phone for today’s portion",
        portionHeard = "Today’s portion is heard. The next one comes tomorrow",
        goalHeard = "You’ve heard it all. Alhamdulillah",
        open = "Open",
        play = "Play",
        day = { "Day ${it.day} of ${it.days}" },
        portion = { "Al-Baqara 253 – Aal-i-Imraan 92" },
        left = { "1 h 14 min left" },
        heard = { "8% heard" },
    )

    private fun message(status: KhatmStatus?, day: Long = TODAY) = KhatmMessage(
        listOfNotNull(status).map {
            KhatmMessage.Day(
                day = day,
                number = it.day,
                of = it.days,
                portion = it.portion.map(::numbers),
                portionHeard = it.portionHeard,
                portionLeftMs = it.portionLeftMs,
                goalHeard = it.goalHeard,
                left = it.left.map(::numbers),
            )
        },
    )

    private fun numbers(piece: KhatmPiece) = listOf(piece.surah, piece.from, piece.to)

    @Test
    fun `the message and the day make the state`() {
        assertEquals(KhatmTileState.NoPlan, khatmTileStateOf(null, TODAY))
        assertEquals(KhatmTileState.NoPlan, khatmTileStateOf(message(null), TODAY))
        assertEquals(KhatmTileState.Portion(today), khatmTileStateOf(message(today), TODAY))
        assertEquals(KhatmTileState.OutOfTouch, khatmTileStateOf(message(today, day = TODAY - 1), TODAY))
        assertEquals(KhatmTileState.PortionHeard, khatmTileStateOf(message(today.copy(left = emptyList())), TODAY))
        val done = today.copy(portion = emptyList(), left = emptyList())
        assertEquals(KhatmTileState.GoalHeard, khatmTileStateOf(message(done), TODAY))
    }

    @Test
    fun `only a portion with something left can be played`() {
        val portion = layout(KhatmTileState.Portion(today)).toString()
        assertTrue(portion.contains("id=play,"))
        assertTrue(portion.contains("1 h 14 min left"))

        for (state in listOf(KhatmTileState.NoPlan, KhatmTileState.PortionHeard, KhatmTileState.GoalHeard)) {
            val tile = layout(state).toString()
            assertTrue("$state", tile.contains("id=open,"))
            assertFalse("$state", tile.contains("id=play,"))
        }
    }

    @Test
    fun portion() = snapshot("wear_tile_khatm_large", KhatmTileState.Portion(today))

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.WearOSSmallRound)
    fun portionOnASmallWatch() = snapshot("wear_tile_khatm_small", KhatmTileState.Portion(today), SMALL_DP)

    @Test
    fun noPlan() = snapshot("wear_tile_khatm_no_plan_large", KhatmTileState.NoPlan)

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.WearOSSmallRound)
    fun portionHeard() = snapshot("wear_tile_khatm_heard_small", KhatmTileState.PortionHeard, SMALL_DP)

    private fun layout(state: KhatmTileState, sizeDp: Int = LARGE_DP): LayoutElement {
        val device = DeviceParametersBuilders.DeviceParameters.Builder()
            .setScreenWidthDp(sizeDp)
            .setScreenHeightDp(sizeDp)
            .setScreenDensity(2f)
            .setFontScale(1f)
            .setScreenShape(DeviceParametersBuilders.SCREEN_SHAPE_ROUND)
            .setDevicePlatform(DeviceParametersBuilders.DEVICE_PLATFORM_WEAR_OS)
            .setRendererSchemaVersion(VersionInfo.Builder().setMajor(1).setMinor(SCHEMA_MINOR).build())
            .build()
        return materialScope(
            ApplicationProvider.getApplicationContext(),
            device,
            allowDynamicTheme = false,
            defaultColorScheme = QuranTileColorScheme,
        ) {
            khatmTileLayout(state, labels, open = clickable(id = "open"), play = clickable(id = "play"))
        }
    }

    /** The tile as the watch's own renderer draws it. */
    private fun snapshot(name: String, state: KhatmTileState, sizeDp: Int = LARGE_DP) {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val root = FrameLayout(activity).apply { setBackgroundColor(Color.BLACK) }
        activity.setContentView(root)
        val tile = TileRenderer(activity, { it.run() }) {}.inflateAsync(
            Layout.fromLayoutElement(layout(state, sizeDp)),
            Resources.Builder().setVersion("1").build(),
            root,
        )
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(tile.isDone)
        root.captureRoboImage(
            "src/test/screenshots/$name.png",
            roborazziOptions = RoborazziOptions(
                compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f),
            ),
        )
    }

    private companion object {
        const val TODAY = 20_000L
        const val LARGE_DP = 227
        const val SMALL_DP = 192
        const val SCHEMA_MINOR = 500
    }
}

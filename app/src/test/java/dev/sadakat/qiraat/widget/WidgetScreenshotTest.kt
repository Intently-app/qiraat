package dev.sadakat.qiraat.widget

import android.app.Activity
import android.app.Application
import android.content.Context
import android.graphics.Color
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.action.Action
import androidx.glance.action.action
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import dev.sadakat.qiraat.core.data.quranAssets
import dev.sadakat.qiraat.core.data.text.AssetQuranText
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.ThemeMode
import dev.sadakat.qiraat.core.domain.model.Track
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The widgets as a home screen shows them: Glance's RemoteViews, inflated and laid out at a size. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w411dp-h891dp-xhdpi")
class WidgetScreenshotTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val night = WidgetLook(ThemeMode.DARK)
    private val dawn = WidgetLook(ThemeMode.LIGHT)
    private val listening = ContinueState("Al-Kahf", AyahRef(18, 10), 110, isPlaying = true)

    // 94:5 and 2:152, as bundled.
    private val short = AyahState(
        AyahRef(94, 5),
        "Ash-Sharh",
        "فَإِنَّ مَعَ ٱلْعُسْرِ يُسْرًا",
        "For indeed, with hardship [will be] ease.",
        "Saheeh International",
    )
    private val long = AyahState(
        AyahRef(2, 152),
        "Al-Baqara",
        "فَٱذْكُرُونِىٓ أَذْكُرْكُمْ وَٱشْكُرُوا۟ لِى وَلَا تَكْفُرُونِ",
        "So remember Me; I will remember you. And be grateful to Me and do not deny Me.",
        "Saheeh International",
    )

    private fun snapshot(name: String, size: DpSize, content: @Composable (Action) -> Unit) {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val home = FrameLayout(activity).apply { setBackgroundColor(Color.GRAY) }
        activity.setContentView(home, FrameLayout.LayoutParams(context.px(size.width), context.px(size.height)))
        home.show(context, size) { content(action {}) }
        home.captureRoboImage(
            "src/test/screenshots/$name.png",
            RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f)),
        )
    }

    @Test
    fun continuePlaying() = snapshot("widget_continue_night", DpSize(330.dp, 100.dp)) {
        ContinueContent(listening, night, it, it)
    }

    @Test
    fun continuePausedOneRowHigh() = snapshot("widget_continue_dawn_low", DpSize(250.dp, 70.dp)) {
        ContinueContent(listening.copy(isPlaying = false), dawn, it, it)
    }

    @Test
    fun continueEmpty() = snapshot("widget_continue_empty_night", DpSize(330.dp, 100.dp)) {
        ContinueContent(null, night, it, it)
    }

    @Test
    fun ayahNight() = snapshot("widget_ayah_night", DpSize(330.dp, 200.dp)) { AyahContent(short, night, it) }

    @Test
    fun ayahDawn() = snapshot("widget_ayah_dawn", DpSize(330.dp, 200.dp)) { AyahContent(long, dawn, it) }

    /** Room for the translation but not for its translator, who gives way to both texts. */
    @Test
    fun ayahWithoutTranslator() =
        snapshot("widget_ayah_unnamed_dawn", DpSize(330.dp, 165.dp)) { AyahContent(long, dawn, it) }

    /** Bangla's lines are higher than the phone's own: a name that would be cut under them is left out. */
    @Test
    fun ayahBangla() = snapshot("widget_ayah_bangla_dawn", DpSize(220.dp, 260.dp)) {
        AyahContent(bangla(AyahRef(2, 152), "Al-Baqara"), dawn, it)
    }

    /** The size the widget is first given: a long translation goes a size smaller before it is left out. */
    @Test
    fun ayahSmallerTranslation() = snapshot("widget_ayah_bangla_smaller_night", DpSize(276.dp, 220.dp)) {
        AyahContent(bangla(AyahRef(6, 162), "Al-An'aam"), night, it)
    }

    private fun bangla(ref: AyahRef, surah: String) = runBlocking {
        val ayah = AssetQuranText(context.quranAssets()).ayahs(ref.surah)[ref.ayah - 1]
        AyahState(ref, surah, ayah.arabic, ayah.bangla, ayah.credit(Track.BANGLA))
    }

    /** Too small for both: the Arabic whole, without its translation. */
    @Test
    fun ayahSmall() = snapshot("widget_ayah_small_night", DpSize(220.dp, 150.dp)) { AyahContent(long, night, it) }

    @Test
    fun progressNight() = snapshot("widget_progress_night", DpSize(160.dp, 160.dp)) {
        ProgressContent(ProgressState(2_120, 0.34f), night, it)
    }

    @Test
    fun progressDawn() = snapshot("widget_progress_dawn", DpSize(160.dp, 160.dp)) {
        ProgressContent(ProgressState(7, 0.0011f), dawn, it)
    }
}

package dev.sadakat.qiraat.widget

import android.app.Activity
import android.app.Application
import android.content.Context
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.action.Action
import androidx.glance.action.action
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The widgets as a home screen shows them: Glance's RemoteViews, inflated and laid out at a size. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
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

    private fun snapshot(name: String, size: DpSize, content: @Composable (Action) -> Unit) = runBlocking {
        val views = GlanceRemoteViews().compose(context, size) { content(action {}) }.remoteViews
        val density = context.resources.displayMetrics.density
        val width = (size.width.value * density).toInt()
        val height = (size.height.value * density).toInt()
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val home = FrameLayout(activity).apply { setBackgroundColor(Color.GRAY) }
        home.addView(views.apply(context, home), FrameLayout.LayoutParams(width, height))
        activity.setContentView(home, FrameLayout.LayoutParams(width, height))
        home.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        home.layout(0, 0, width, height)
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

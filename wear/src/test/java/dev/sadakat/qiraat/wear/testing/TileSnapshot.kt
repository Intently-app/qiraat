package dev.sadakat.qiraat.wear.testing

import android.app.Activity
import android.graphics.Color
import android.os.Looper
import android.widget.FrameLayout
import androidx.wear.protolayout.LayoutElementBuilders.Layout
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.tiles.renderer.TileRenderer
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

/** Compares the tile, as the watch's own renderer draws it, with its golden. */
fun tileSnapshot(name: String, layout: LayoutElement) {
    val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    val root = FrameLayout(activity).apply { setBackgroundColor(Color.BLACK) }
    activity.setContentView(root)
    val tile = TileRenderer(activity, { it.run() }) {}.inflateAsync(
        Layout.fromLayoutElement(layout),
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

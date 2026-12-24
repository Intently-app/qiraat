package dev.sadakat.qiraat.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

/** The phone app's applicationId (still Qandeel's); the generator and benchmarks drive the installed app. */
internal const val PACKAGE = "dev.sadakat.qandeel"

private const val TIMEOUT_MS = 10_000L
private const val SHORT_TIMEOUT_MS = 2_000L

/** Cold start to the first frame of home, past onboarding on a fresh install. */
internal fun MacrobenchmarkScope.startApp() {
    pressHome()
    startActivityAndWait()
    device.wait(Until.findObject(By.res("onboarding_skip")), SHORT_TIMEOUT_MS)?.click()
    find("home_list")
}

/**
 * The screen or button with this test tag. A journey that can't find one must fail: going on without it, it would
 * quietly record a profile of the welcome screen alone.
 */
private fun MacrobenchmarkScope.find(tag: String): UiObject2 =
    checkNotNull(device.wait(Until.findObject(By.res(tag)), TIMEOUT_MS)) { "Nothing on the screen is tagged $tag" }

/** The list with this test tag, its flings kept off the gesture-navigation edges. */
private fun MacrobenchmarkScope.findList(tag: String): UiObject2 =
    find(tag).apply { setGestureMargin(device.displayWidth / GESTURE_MARGIN_DIVISOR) }

/**
 * What people do most: scroll home, then the surahs in the Quran tab, open one and read, open the
 * full player when something is queued, and swipe through a few reels. The screens' test tags are
 * exposed as resource ids.
 */
internal fun MacrobenchmarkScope.commonJourney() {
    findList("home_list").fling(Direction.DOWN)
    device.waitForIdle()

    find("tab_quran").click()
    findList("quran_list").fling(Direction.DOWN)
    device.waitForIdle()
    findList("quran_list").fling(Direction.UP)
    device.waitForIdle()

    find("surah_1").click()
    findList("ayah_list").fling(Direction.DOWN)
    device.waitForIdle()
    device.pressBack()
    find("quran_list")

    // Only when something is queued: a fresh install has nothing to show.
    device.findObject(By.res("mini_player"))?.let { miniPlayer ->
        miniPlayer.click()
        find("player_ayah")
        device.pressBack()
    }

    find("tab_reels").click()
    repeat(REEL_SWIPES) {
        findList("reels").swipe(Direction.UP, 1f)
        device.waitForIdle()
    }
    find("tab_home").click()
    find("home_list")
}

private const val REEL_SWIPES = 3

private const val GESTURE_MARGIN_DIVISOR = 5

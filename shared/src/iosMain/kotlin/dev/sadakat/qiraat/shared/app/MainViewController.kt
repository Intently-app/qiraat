package dev.sadakat.qiraat.shared.app

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sadakat.qiraat.core.domain.model.ThemeMode
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIViewController

/**
 * The Shared framework's entry point: the whole app, [QiraatApp] over the iOS graph, as one view
 * controller the SwiftUI shell wraps. The graph (and with it the player and downloads) lives for
 * the process: ViewModels keep its ports.
 */
@Suppress("FunctionNaming", "ktlint:standard:function-naming") // Swift calls this; iOS naming convention.
fun MainViewController(): UIViewController = ComposeUIViewController {
    val graph = remember { IosQiraatGraph() }
    val platform = remember { IosQiraatPlatform() }
    val prefs by graph.settings.readingPrefs.collectAsStateWithLifecycle(null)
    val style = prefs?.themeMode?.let { if (platform.barsForNight) ThemeMode.DARK else it }?.interfaceStyle()
    // Until the settings arrive the window keeps the phone's own appearance.
    LaunchedEffect(style) { if (style != null) platform.applyInterfaceStyle(style) }
    QiraatApp(graph = graph, platform = platform)
}

/**
 * The window's appearance for a theme setting: iOS draws the status bar's content, the share sheet and
 * the keyboard to suit it. On Auto it is left to the phone, which is also what `isSystemInDarkTheme` reads.
 */
internal fun ThemeMode.interfaceStyle(): UIUserInterfaceStyle = when (this) {
    ThemeMode.SYSTEM -> UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified
    ThemeMode.DARK -> UIUserInterfaceStyle.UIUserInterfaceStyleDark
    ThemeMode.LIGHT -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
}

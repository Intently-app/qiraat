package dev.sadakat.qiraat.shared.app

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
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
    QiraatApp(graph = graph, platform = platform)
}

import Shared
import SwiftUI

/// The iOS shell: everything else — onboarding, the tabs, the reader, the player — is the shared
/// Compose UI in the Shared framework's `MainViewController`.
@main
struct QiraatApp: App {
    var body: some Scene {
        WindowGroup {
            QiraatRoot()
                .ignoresSafeArea()
        }
    }
}

/// The shared app as one UIKit view controller Compose cannot see past.
private struct QiraatRoot: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}

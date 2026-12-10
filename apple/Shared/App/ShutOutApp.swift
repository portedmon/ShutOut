import SwiftUI

@main
struct ShutOutApp: App {
    var body: some Scene {
        WindowGroup {
            ContentView()
                .preferredColorScheme(.dark)
        }
        #if os(macOS)
        .windowResizability(.contentSize)
        #endif
    }
}

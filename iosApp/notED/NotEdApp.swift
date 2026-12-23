import SwiftUI

@main
struct NotEdApp: App {
    @StateObject private var appState = AppState()
    @StateObject private var storeKit = StoreKitManager()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(appState)
                .environmentObject(storeKit)
        }
    }
}

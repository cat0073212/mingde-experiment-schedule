import SwiftUI

@main
struct MingDeScheduleApp: App {
    @StateObject private var store = AppStore()
    @AppStorage("appearance") private var appearance = "system"

    var body: some Scene {
        WindowGroup {
            ContentView()
                .mdAppFont()
                .environmentObject(store)
                .tint(.mdBlue)
                .preferredColorScheme(colorScheme)
        }
    }

    private var colorScheme: ColorScheme? {
        switch appearance {
        case "light": return .light
        case "dark": return .dark
        default: return nil
        }
    }
}

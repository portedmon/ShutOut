import SwiftUI
#if os(macOS)
import SafariServices
#endif

/// コンパニオンアプリ。ブロック自体は Safari 拡張機能が行い、この画面では
/// 有効化の手順と、できること・できないことを説明する。
struct ContentView: View {
    #if os(macOS)
    @State private var extensionEnabled: Bool?
    #endif

    private let targets: [(String, String, String)] = [
        ("play.rectangle.on.rectangle", "YouTube Shorts", "The Shorts player and Shorts shelves"),
        ("film.stack", "Instagram Reels", "The Reels tab and Reels opened anywhere"),
        ("circle.dashed", "Instagram Stories", "Full-screen Stories"),
        ("photo.on.rectangle", "Instagram photo posts", "Home feed, Explore and single posts"),
        ("bubble.left.and.bubble.right", "X (Twitter)", "All of x.com and twitter.com"),
    ]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 22) {
                header
                #if os(macOS)
                macStatus
                #endif
                card(title: "Turn it on") { setupSteps }
                card(title: "What it can block") { targetList }
                card(title: "How limits work") {
                    VStack(alignment: .leading, spacing: 8) {
                        bullet("Pick a daily limit for each one: off, 0 minutes (fully blocked), or a number of minutes.")
                        bullet("A tighter limit applies straight away.")
                        bullet("A looser limit only applies after a wait of at least a day.")
                        bullet("Opening something blocked during that wait cancels the request, and you start over.")
                        bullet("Change limits from the ShutOut button in Safari.")
                    }
                }
                #if os(iOS)
                card(title: "About the YouTube, Instagram and X apps") {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Apple doesn't let any iPhone app look inside other apps, so ShutOut works in Safari only. To keep it effective:")
                            .foregroundStyle(Palette.muted)
                        bullet("Delete the YouTube, Instagram and X apps and use them in Safari instead.")
                        bullet("Or set an App Limit on them in Settings › Screen Time, and let someone else set the Screen Time passcode.")
                    }
                }
                #endif
            }
            .padding(24)
            .frame(maxWidth: 620, alignment: .leading)
            .frame(maxWidth: .infinity)
        }
        .background(Palette.background.ignoresSafeArea())
        .foregroundStyle(Palette.text)
        #if os(macOS)
        .frame(minWidth: 520, minHeight: 640)
        .task { refreshMacState() }
        #endif
    }

    private var header: some View {
        HStack(spacing: 14) {
            Image(systemName: "shield.lefthalf.filled")
                .font(.system(size: 38, weight: .semibold))
                .foregroundStyle(Palette.teal)
            VStack(alignment: .leading, spacing: 2) {
                Text("ShutOut").font(.largeTitle.bold())
                Text("Daily limits for Shorts, Reels and feeds in Safari")
                    .foregroundStyle(Palette.muted)
            }
        }
    }

    @ViewBuilder private var setupSteps: some View {
        VStack(alignment: .leading, spacing: 10) {
            #if os(iOS)
            step(1, "Open the Settings app, then go to Apps › Safari › Extensions.")
            step(2, "Tap ShutOut and switch it on.")
            step(3, "Under Permissions, set youtube.com, instagram.com and x.com to Allow (or allow All Websites).")
            step(4, "In Safari, tap the page menu (the icon at the left of the address bar), choose ShutOut, and set your limits.")
            #else
            step(1, "Open Safari, then Safari › Settings › Extensions.")
            step(2, "Tick ShutOut. If it isn't listed, turn on Safari › Settings › Advanced › Show features for web developers, then Developer › Allow unsigned extensions.")
            step(3, "Click ShutOut's “Edit Websites…” and allow youtube.com, instagram.com and x.com.")
            step(4, "Click the ShutOut button in Safari's toolbar to set your limits.")
            #endif
        }
    }

    private var targetList: some View {
        VStack(alignment: .leading, spacing: 12) {
            ForEach(targets, id: \.1) { icon, name, detail in
                HStack(alignment: .top, spacing: 12) {
                    Image(systemName: icon)
                        .frame(width: 26)
                        .foregroundStyle(Palette.teal)
                    VStack(alignment: .leading, spacing: 1) {
                        Text(name).fontWeight(.semibold)
                        Text(detail).font(.callout).foregroundStyle(Palette.muted)
                    }
                }
            }
        }
    }

    #if os(macOS)
    private var extensionIdentifier: String {
        (Bundle.main.bundleIdentifier ?? "") + ".Extension"
    }

    @ViewBuilder private var macStatus: some View {
        HStack(spacing: 12) {
            Circle()
                .fill(extensionEnabled == true ? Palette.teal : Palette.amber)
                .frame(width: 10, height: 10)
            Text(statusText)
            Spacer()
            Button("Open Safari Settings") {
                SFSafariApplication.showPreferencesForExtension(withIdentifier: extensionIdentifier) { _ in
                    DispatchQueue.main.asyncAfter(deadline: .now() + 1) { refreshMacState() }
                }
            }
            Button("Check again") { refreshMacState() }
        }
        .padding(14)
        .background(Palette.card, in: RoundedRectangle(cornerRadius: 14))
    }

    private var statusText: String {
        switch extensionEnabled {
        case .some(true): return "ShutOut is on in Safari."
        case .some(false): return "ShutOut is off in Safari."
        case .none: return "Checking Safari…"
        }
    }

    private func refreshMacState() {
        SFSafariExtensionManager.getStateOfSafariExtension(withIdentifier: extensionIdentifier) { state, _ in
            DispatchQueue.main.async { extensionEnabled = state?.isEnabled ?? false }
        }
    }
    #endif

    private func card<Content: View>(title: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(title).font(.headline)
            content()
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Palette.card, in: RoundedRectangle(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(Palette.line))
    }

    private func step(_ number: Int, _ text: String) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 10) {
            Text("\(number)")
                .font(.callout.bold())
                .frame(width: 24, height: 24)
                .background(Palette.tealDark, in: Circle())
                .foregroundStyle(Palette.teal)
            Text(text).fixedSize(horizontal: false, vertical: true)
        }
    }

    private func bullet(_ text: String) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            Text("•").foregroundStyle(Palette.teal)
            Text(text).fixedSize(horizontal: false, vertical: true)
        }
    }
}

/// Android 版のテーマと同じ配色。
enum Palette {
    static let background = Color(red: 0x07 / 255, green: 0x0B / 255, blue: 0x14 / 255)
    static let card = Color(red: 0x0F / 255, green: 0x17 / 255, blue: 0x2A / 255)
    static let line = Color(red: 0x1E / 255, green: 0x29 / 255, blue: 0x3B / 255)
    static let text = Color(red: 0xF1 / 255, green: 0xF5 / 255, blue: 0xF9 / 255)
    static let muted = Color(red: 0x94 / 255, green: 0xA3 / 255, blue: 0xB8 / 255)
    static let teal = Color(red: 0x2D / 255, green: 0xD4 / 255, blue: 0xBF / 255)
    static let tealDark = Color(red: 0x13 / 255, green: 0x4E / 255, blue: 0x4A / 255)
    static let amber = Color(red: 0xFB / 255, green: 0xBF / 255, blue: 0x24 / 255)
}

#Preview {
    ContentView()
}

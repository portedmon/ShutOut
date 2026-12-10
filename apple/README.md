# ShutOut for iPhone and Mac

The iPhone, iPad and Mac version of ShutOut. It uses the same rules as the Android app:

- Set a daily limit for **YouTube Shorts**, **Instagram Reels**, **Instagram Stories**, **Instagram photo posts** and **X (Twitter)**. Each limit can be off, 0 minutes (fully blocked), or a number of minutes a day.
- A **tighter** limit applies straight away.
- A **looser** limit (or turning one off) only applies after a wait of **at least 24 hours**.
- Opening something blocked during that wait **resets** the request, and you have to start over.

## How it's different from Android

Android lets ShutOut read other apps' screens. iPhone apps can't do that: Apple doesn't let any app look inside the YouTube, Instagram or X apps. So on iPhone and Mac, ShutOut is a **Safari extension**, and it blocks those sites in Safari.

To make it hard to get around on iPhone:
- delete the YouTube, Instagram and X apps and use them in Safari, or
- put an App Limit on those apps in **Settings › Screen Time**, and let someone else set the Screen Time passcode.

Google Discover isn't included. On iPhone it only exists inside the Google app, which ShutOut can't see into.

## Install on your iPhone (over a USB cable, from a Mac)

You need a Mac with **Xcode** (free from the Mac App Store) and an Apple ID. A free Apple ID works.

1. Plug the iPhone into the Mac and unlock it. If it asks, tap **Trust**.
2. Double-click **`Install on iPhone.command`** in this folder.
   - If macOS says it can't be opened, right-click it, choose **Open**, then click **Open** again.
3. Follow what the window says. The first time, it may ask you to:
   - sign in to Xcode with your Apple ID,
   - turn on **Developer Mode** on the iPhone (Settings › Privacy & Security › Developer Mode), and
   - trust your Apple ID on the iPhone (Settings › General › VPN & Device Management).
4. Switch on the extension: **Settings › Apps › Safari › Extensions › ShutOut**. Allow youtube.com, instagram.com and x.com (or All Websites).
5. In Safari, tap the page menu at the left of the address bar, choose **ShutOut**, and set your limits.

**With a free Apple ID, the app stops opening after 7 days.** When that happens, plug in and double-click the installer again. Your limits are kept. A paid Apple Developer account ($99 a year) makes an install last a year.

## Install on your Mac

1. Double-click **`Install on Mac.command`**. It builds ShutOut, copies it to Applications and opens it.
2. In Safari, go to **Settings › Extensions** and tick **ShutOut**. Allow youtube.com, instagram.com and x.com.
3. Click the ShutOut button in Safari's toolbar to set your limits.

If Xcode has no Apple ID signed in, the Mac app is signed for this Mac only. Safari then shows it only after you turn on **Settings › Advanced › Show features for web developers**, then **Settings › Developer › Allow unsigned extensions**.

## What's in this folder

| Path | What it is |
| --- | --- |
| `Shared/Extension/Resources/engine.js` | The rule engine: a direct port of the Android `BlockRuleEngine.kt` |
| `Shared/Extension/Resources/targets.js` | What counts as Shorts, Reels, Stories, posts and X, worked out from the page address |
| `Shared/Extension/Resources/content.js` | Runs on those sites: counts time and shows the block screen |
| `Shared/Extension/Resources/store.js`, `background.js` | Saves all changes one at a time, so open tabs and the popup never overwrite each other |
| `Shared/Extension/Resources/popup.*` | The settings popup: Shields, Log and Settings |
| `Shared/App/` | The companion app (SwiftUI, iPhone + Mac) with setup steps |
| `project.yml` | XcodeGen spec that `ShutOut.xcodeproj` is generated from |
| `scripts/common.sh` | Shared installer steps |
| `tests/` | Tests for the rule engine and storage: `node --test apple/tests/*.test.js` |

To open it in Xcode yourself, open `ShutOut.xcodeproj`. Under Signing & Capabilities, pick your team, and change the build setting `BUNDLE_ID_PREFIX` to something unique, like `com.yourname.shutout`.

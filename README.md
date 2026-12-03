# FrostBrowser (Android)

A fast, Safari-inspired Android browser powered by **Mozilla GeckoView** and **Jetpack Compose**.

## Features
- **Mozilla GeckoView Engine**: Full Firefox WebExtensions support (`.xpi` install, permission prompts, and interactive extension popups like uBlock Origin & Dark Reader).
- **Built-in Speed & Privacy**: Bundled network-level ad/tracker blocker + strict tracking protection + inactive tab suspension (`setActive(false)`).
- **Safari-Style Frosted Glass UI**: Floating bottom pill bar with specular glass styling and horizontal swipe tab switching.
- **Customizable Persistent Home Screen**: Speed-dial shortcuts, GPU-blurred gradient presets, persistent gallery wallpaper picker, and bookmarks saved via Jetpack DataStore.
- **Background Mode**: Android `mediaPlayback` Foreground Service + Page Visibility API patch so audio/video keeps playing when switching apps or locking the screen.

## How to Build

### Option 1: GitHub Actions (No PC Required)
1. Upload `FrostBrowser-v2.zip` to your GitHub Codespace.
2. Run:
   ```bash
   unzip -o FrostBrowser-v2.zip && cp -r FrostBrowser/. . && rm -rf FrostBrowser FrostBrowser-v2.zip && git add . && git commit -m "Update FrostBrowser v2" && git push
   ```
3. Open the **Actions** tab on GitHub and download the `FrostBrowser-debug-apk` artifact once the build turns green.

### Option 2: Android Studio
1. Extract `FrostBrowser-v2.zip`.
2. Open the extracted `FrostBrowser` folder in Android Studio.
3. Let Gradle sync with JDK 17 and select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

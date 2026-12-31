# DashCast — Agent Guide

This file captures the project context, architectural decisions, local build/ADB/DHU setup, and repository conventions for agents working on **DashCast**.

---

## 1. Project Overview

- **What it is:** Open-source (**MIT**) Kotlin Android application (`dev.dashcast.app`) providing an independent **Car Browser** and **Phone Mirror** on **Android Auto** for modern, **non-rooted** Android devices.
- **Target platform:** `minSdk = 33` (Android 13+), `compileSdk = 37`, `targetSdk = 37` (Android 17). Actively tested on Samsung Galaxy S24 FE (One UI / Android 17) over wired touchscreen Android Auto.
- **Distribution:** Single universal signed APK on [GitHub Releases](https://github.com/amirhoseinsalimi/dashcast/releases) (not distributed on Google Play). Nothing is installed on the car head unit.
- **Core documentation:**
  - `README.md` — concise landing page, features, flagged language list, and links (no inline install guide).
  - `INSTALL.md` — thorough illustrated installation & troubleshooting guide (Shizuku + KingInstaller + Android Auto setup).
  - `ARCHITECTURE.md` — plain-English technical overview and `.jsonl` log-filtering guide.
  - `CHANGELOG.md` — Keep-a-Changelog + 3-screenshot release showcases.
  - `docs/SRS.md` — Software Requirements Specification and release/documentation standards.

### Source Layout (`app/src/main/java/dev/dashcast/app/`)
- `car/` — `WeatherCarAppService`, `NavigationCarAppService` (`BaseCarAppService.kt`), `DashCastSession`, `SafetyGateScreen`, `CarHostScreen`, `CarSearchScreen`, `CarBookmarksScreen`, `VirtualWebViewRenderer`.
- `mirror/` — `ScreenMirrorService`, `MirrorConsentActivity`, `MirrorController`, `EglMirrorRenderer`, `MirrorCoordinateMapper`, `KeepAwakeDimController`, `MirrorAccessibilityService`.
- `media/` — `WheelMediaController` and privacy-minimal `DashCastMediaListenerService`.
- `data/` — `AppPreferences` (DataStore), `CarSessionRepository`, `CarCategoryManager`.
- `logging/` — `DashCastLogger` (NDJSON `.jsonl` rolling logger) and `MainThreadWatchdog`.
- `ui/` — Jetpack Compose Material 3 companion app (`MainScreen`, `HomeScreen`, `HomeStage`, `SettingsScreen`, `SetupHelpScreen`, `CompanionSheets`, `DesignIcons`, `theme/Theme.kt`).

---

## 2. Key Architectural & Product Decisions

### Mandatory Per-Session Safety Gate
- Every new Android Auto `DashCastSession` opens `SafetyGateScreen` first.
- No `WebView`, `VirtualDisplay`, OpenGL surface, or `MediaProjection` may initialize until the user explicitly confirms on the car screen.
- Confirmation persists for the active Android Auto session (switching away and returning does not re-prompt) and resets on disconnect.

### Android Auto Category Slot
- **`WEATHER` (`WeatherCarAppService`) is enabled by default** so Google Maps/Waze remain in the primary navigation slot and split-screen keeps working.
- **`NAVIGATION` (`NavigationCarAppService`)** is an optional fallback toggled via `CarCategoryManager` (`PackageManager.setComponentEnabledSetting`). Reconnecting Android Auto refreshes the launcher.
- Switching slots or creating a new `DashCastSession` must detach any stale car EGL surface; `CarSessionRepository` tracks `activeSessionTag` so a late `onDestroy` from an older session cannot disconnect a newer active session.

### Single-Producer OpenGL ES 2.0 Compositor (`EglMirrorRenderer`)
- Android Auto provides one output `Surface`. Direct producer handoffs between Car Browser and Phone Mirror fail on SurfaceFlinger (`EGL_BAD_SURFACE` / `0x300d`).
- `EglMirrorRenderer` exclusively owns the car `Surface` and maintains two external OES `SurfaceTexture` inputs (Browser & Mirror); switching modes simply swaps the active texture.
- **Backpressure & freeze prevention:** Always drain `SurfaceTexture.updateTexImage()` immediately on every frame; pace output draws (**30 FPS** Mirror, **60 FPS** Browser) with `eglSwapInterval(0)`; guard against invalid native `Surface` references; detect `eglSwapBuffers` failures and clean up dead surfaces.
- **GPU resilience:** Multi-profile EGL fallback (`RGBA8888` → `RGB888` → minimal ES2).
- **Universal APK:** Pure Kotlin + standard OpenGL ES 2.0 (no custom C/C++), `jniLibs.useLegacyPackaging = false` for 16 KB page alignment across `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`.

### Car Browser vs. Phone Mirror
- **Car Browser (`VirtualWebViewRenderer`):** Private `VirtualDisplay` + `Presentation` hosting a hardware-accelerated Chromium `WebView`. Phone stays completely free and lockable. Car touches map directly to `MotionEvent`s (no Accessibility permission). `CarSearchScreen` (`SearchTemplate`) provides native on-car keyboard & voice search because off-screen `WebView` inputs do not trigger the AA keyboard. Recovers cleanly from `onRenderProcessGone`.
- **Phone Mirror (`ScreenMirrorService`):** `MediaProjection` foreground service with adaptive capture sizing (`1280px` long edge for standard head units, up to `1920px` on ultra-high-res car displays), debounced `DisplayListener` resize handling, and `MirrorCoordinateMapper` Fit/Fill math using **physical display coordinates** for touch injection.
- **Keep awake & dim (`KeepAwakeDimController`):** Starting on Android 16, screen lock terminates `MediaProjection`. Attaches a `1×1` transparent, non-touchable overlay with `FLAG_KEEP_SCREEN_ON` and configurable `screenBrightness` (`5%`–`100%`, **default `20%`**, live-updated via `updateViewLayout`) so the phone OLED dims without darkening the car display.
- **Car touch control (`MirrorAccessibilityService`):** Optional, gesture-only (`dispatchGesture`), never reads window content, guards against overlapping in-flight gesture floods.

### Configurable Steering-Wheel Next / Prev (`±10s` Seek)
- Settings toggle (`WheelButtonMode`): `TRACK_SKIP` (default native behavior) vs. `SEEK_10S` (deterministic `±10s`).
- **Car Browser:** Document-start JS shim (`WebViewCompat.addDocumentStartJavaScript`) wrapping `MediaSession.prototype.setActionHandler` for `nexttrack`/`previoustrack` (saves and restores original handlers when toggled back). Zero extra permissions; completely isolated to the WebView.
- **Third-party apps (`WheelMediaController` + `DashCastMediaListenerService`):** Requires optional Notification access (never reads/logs notification text). Uses `MediaSessionManager`, a proxy `MediaSession`, and a brief zero-volume `AudioTrack` pulse (without requesting audio focus) to remap Next/Prev to `transportControls.seekTo(pos ± 10_000ms)` generically across apps.
  - **Strict scoping invariant:** `WheelMediaController` must **only** engage when `MirrorState.ACTIVE` (never when AA is merely bound in the background), so native Next/Prev in apps like Telegram or Spotify is never hijacked outside mirroring.
  - Observes **all** active third-party `MediaController`s (including `STATE_NONE`/`STATE_STOPPED`) and runs a follow-up priority check (`1400ms`) so players like YouTube ExoPlayer do not silently reclaim media buttons right after playback starts.

### Companion UI, Bottom Sheets & App Icon
- Single-screen Material 3 companion hub with a color-coded hero stage (**Blue** = live, **Amber** = action needed / safety confirm / paused by lock, **Gray** = idle/ready), live LTR car display preview, shape-morphing mode switcher, and high-visibility crimson (`#C8372D`) **Stop mirroring** button for readability on dimmed screens.
- **Bottom sheets (`DashCastModalSheet`):** Must open directly to full expanded height (`enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)` — skipping `PartiallyExpanded`) with primary action buttons pinned in a sticky footer outside the scrollable body so users never have to scroll to reach actions.
- **Launcher icon (`High beam`):** `#FFC65C` amber background (`108dp × 108dp` `<vector>` — never a sizeless `<shape>`, which causes Android Auto to fall back to a white circular backdrop), `#201500` lamp + `#1F4FD8` beams, monochrome themed icon, and full-bleed raster `mipmap-mdpi`–`xxxhdpi` PNGs. Both `CarAppService` declarations use `@mipmap/ic_launcher`.

### Zero-Permission Forensic Debug Logging (`.jsonl`)
- Writes rolling NDJSON (`.jsonl`) logs (max 5 × 1 MB) to `Android/data/dev.dashcast.app/files/logs/` (zero runtime storage permissions; Share/Save/Clear in **Settings → Debug logs**).
- Automatically strips URL query strings & fragments; never logs pixels, accessibility text, clipboard, cookies, or notification text.
- Uses `fsync` on `WARN`/`ERROR`/`CRASH`/`logSync`, mirrors `WARN`/`ERROR` to logcat, captures `UncaughtExceptionHandler` + `CoroutineExceptionHandler` crashes, runs `MainThreadWatchdog` (`> 1.5s` stall dumps of `main` + `EglMirrorRenderer` threads while active), imports `ApplicationExitInfo` history (`previous_process_exit`), and records 15s EGL `render_stats`, memory/thermal events, and full lifecycle telemetry.
- **Diagnostic rule:** When investigating a user-reported crash, freeze, or car issue, **always inspect the real device logs first** (`dashcast-current.jsonl`, `dumpsys activity exit-info`, `dumpsys dropbox`, `logcat`) rather than guessing from code. If the logs did not capture enough detail to explain the issue, improve the logging as part of the fix.

---

## 3. Build, Test, ADB & DHU Setup

### Local Toolchain
- **JDK:** Gradle `9.3.1` / AGP `9.1.1` requires **JDK 21** (the system default `java` may be newer, e.g. OpenJDK 27, which breaks Gradle/jlink). Local JDK 21 is installed at `~/.local/share/jdk-21`.
- **Android SDK:** Installed at `~/Android/Sdk` (referenced by gitignored `local.properties`).
- Always pass `JAVA_HOME=~/.local/share/jdk-21` (or `-Dorg.gradle.java.home=~/.local/share/jdk-21`) and `ANDROID_HOME=~/Android/Sdk` when running `./gradlew`.

### Common Gradle Commands
```bash
# Unit, Car App integration, and Compose UI tests (Robolectric across API 33 & 35)
JAVA_HOME=~/.local/share/jdk-21 ANDROID_HOME=~/Android/Sdk ./gradlew testDebugUnitTest

# Merged JaCoCo coverage report (XML + HTML under app/build/reports/jacoco/jacocoMergedReport/)
JAVA_HOME=~/.local/share/jdk-21 ANDROID_HOME=~/Android/Sdk ./gradlew testDebugUnitTest jacocoMergedReport

# Debug APK & androidTest compilation check
JAVA_HOME=~/.local/share/jdk-21 ANDROID_HOME=~/Android/Sdk ./gradlew assembleDebug compileDebugAndroidTestKotlin

# On-device instrumented E2E tests (phone screen MUST be unlocked)
JAVA_HOME=~/.local/share/jdk-21 ANDROID_HOME=~/Android/Sdk ./gradlew connectedDebugAndroidTest

# Signed universal release APK + SHA256SUMS.txt (runs R8 + lintVitalRelease)
JAVA_HOME=~/.local/share/jdk-21 ANDROID_HOME=~/Android/Sdk ./gradlew testDebugUnitTest generateReleaseChecksums
```
- Release signing reads gitignored `keystore.properties` + `dashcast-release.jks` at the repo root (or `DASHCAST_KEYSTORE_PATH` / `DASHCAST_KEYSTORE_PASSWORD` / `DASHCAST_KEY_ALIAS` / `DASHCAST_KEY_PASSWORD` env vars).
- `generateReleaseChecksums` outputs `app/build/outputs/apk/release/dashcast-<versionName>-universal.apk` and `SHA256SUMS.txt`.

### ADB & Real-Car Deployment Rules (Critical)
- **Do NOT install real-car builds via `adb install`!** Even `adb install -i com.android.vending` stamps `initiatingPackageName=com.android.shell` (`packageSource=1`), which works on DHU but causes Android Auto on real cars (Android 14–17) to hide `CarAppService` apps.
- **How to deploy a build for real-car testing:**
  1. Build the signed release APK (`assembleRelease` or `generateReleaseChecksums`).
  2. Push it to the phone's Downloads folder:
     ```bash
     adb push app/build/outputs/apk/release/app-release.apk /sdcard/Download/dashcast-test.apk
     ```
  3. Let the user install/update it on-device using **KingInstaller** (**Shizuku ON**, **Root OFF**, **Classic** mode). Because it shares the same release signing key, it updates in place while preserving settings, permissions, and `installerPackageName=com.android.vending` + `initiatingPackageName=com.google.android.packageinstaller`.
  4. Ignore KingInstaller's *"Not Android Auto-compatible"* warning on R8 release APKs (harmless false positive from resource-path obfuscation of `res/xml/automotive_app_desc.xml`).
- **Quick real-car visibility check (without going to the car):** In Android Auto settings on the phone, verify **Developer settings → Application mode = Developer** and **Unknown sources** is checked, force-stop & clear cache of Android Auto, then check **Android Auto → Customize launcher**.
- **Useful ADB diagnostic commands** *(ADB needs host USB/socket access outside the terminal sandbox)*:
  ```bash
  adb devices -l
  adb pull /sdcard/Android/data/dev.dashcast.app/files/logs/
  adb shell dumpsys activity exit-info dev.dashcast.app
  adb shell dumpsys package dev.dashcast.app | grep -iE 'versionCode|versionName|installer|initiating|packageSource|disabledComponents'
  adb shell dumpsys media_session | head -n 90
  ```
- **Samsung One UI ADB tips:**
  - If `adb devices` shows `unauthorized` and no prompt appears, revoke USB debugging authorizations in Developer options and toggle USB debugging OFF → ON while unlocked.
  - Android blocks tapping Accessibility **Allow** if any screen overlay (including DashCast's dimmer) is active (`FLAG_WINDOW_IS_OBSCURED`), and One UI only reveals **App info → ⋮ → Allow restricted settings** after tapping the blocked Accessibility toggle once.

### Desktop Head Unit (DHU) Simulator
- Installed at `~/Android/Sdk/extras/google/auto/desktop-head-unit` (requires `libc++` and `libc++abi` on Arch Linux).
- On the phone: **Android Auto settings → ⋮ → Start head unit server**.
- On the host (re-run after every USB reconnect):
  ```bash
  adb forward tcp:5277 tcp:5277
  ~/Android/Sdk/extras/google/auto/desktop-head-unit
  ```
- Note: DHU bypasses Android Auto's real-car package-source validator, so DHU visibility does not prove real-car launcher visibility.

---

## 4. Conventions & Standing Rules

1. **Git, Commits & Releases:**
   - Default branch is `master`.
   - Follow **Conventional Commits** (`feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `build:`, `chore:`) and **Semantic Versioning** (`vMAJOR.MINOR.PATCH`).
   - Do not commit, push, tag, or publish releases unless explicitly requested.
   - Bump both `versionCode` and `versionName` in `app/build.gradle.kts` when cutting a release.
2. **Mandatory Safety Disclaimer:**
   - Every GitHub Release page, `CHANGELOG.md`, `README.md`, and `docs/SRS.md` **must** include the red GitHub `[!CAUTION]` driving-safety & user-responsibility disclaimer prominently near the top.
   - Never describe DashCast as an "experimental project"; use the established wording: *"DashCast is an independent open-source project provided as-is and is not affiliated with Google or Android Auto..."*
3. **Release Changelog Showcases:**
   - Include a 3-column screenshot showcase table at the top of each new release in `CHANGELOG.md` and in the GitHub Release notes (using pinned tag raw URLs `https://raw.githubusercontent.com/amirhoseinsalimi/dashcast/<tag>/screenshots/...` in GitHub release notes so they render in activity feeds).
   - Attach `dashcast-<version>-universal.apk` and `SHA256SUMS.txt` to every GitHub Release.
4. **Screenshots Rule:**
   - **Never** leave the Android top status bar or bottom gesture navigation handle in any screenshot under `screenshots/`. Always crop them out (e.g., on `1080×2340`: `magick png:- -crop 1080x2192+0+92 +repage -strip out.png` — adjust top offset `+92`–`+104` as needed and visually inspect every capture).
   - Keep `README.md` focused (2–3 featured screenshots linking to `screenshots/` and `INSTALL.md` for full install steps).
5. **Localization (All 10 Languages + RTL):**
   - Every user-facing string change must be updated across all 10 locales: `values` (EN-US), `values-en-rGB` (EN-UK), `values-ar` (Arabic RTL), `values-de`, `values-es`, `values-fa` (Persian RTL), `values-fr`, `values-it`, `values-nl`, and `values-uk`.
   - Keep Android Auto `MessageTemplate` strings concise (must fit within **2 lines** without truncation/ellipsis).
   - Keep user-facing UI copy calm, concise, and free of internal API jargon (`MediaProjection`, `AccessibilityService`, `VirtualDisplay`).
6. **Privacy, Secrets & Public-Repo Hygiene:**
   - Never commit `*.jks`, `*.keystore`, `keystore.properties`, `local.properties`, local `.html` design mockups, personal `/home/...` paths, device serials, or prompt text/leakage.
   - Do not commit competitor/alternatives research notes into the repository.
   - Do not reintroduce pre-rename working names.
7. **Quality & Verification:**
   - Keep builds warning-free (Kotlin compiler + `lintVitalRelease`).
   - Update/add unit, Robolectric integration, and Compose UI tests (preserving API 33/35 and RTL coverage) whenever behavior or UI changes.

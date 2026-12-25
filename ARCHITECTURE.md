# How DashCast Works

This document explains the technical design behind **DashCast** in plain language — why each choice was made, how frames reach your car display without root, and how to inspect the local debug logs.

---

## 1. Running on Android Auto Without Root

DashCast is built on Google's official **Jetpack Android for Cars App Library (`androidx.car.app`)**. Nothing is installed on the car itself; Android Auto streams the rendered surface directly from your phone over USB or wireless Android Auto.

- **Weather category by default (`WEATHER`):** Android Auto only allows one active navigation app in its primary map slot. By declaring `WeatherCarAppService` enabled by default, DashCast leaves **Google Maps** or **Waze** untouched and works cleanly in split-screen.
- **Navigation fallback (`NAVIGATION`):** Some head units do not display Weather apps. Toggling **Place in the car → Navigation** in Settings swaps the enabled Android service component (`PackageManager.setComponentEnabledSetting`) to `NavigationCarAppService`. Reconnecting Android Auto refreshes the launcher.
- **Per-session safety gate:** Every new Android Auto session opens `SafetyGateScreen` first. No `WebView`, `VirtualDisplay`, OpenGL surface, or screen capture is initialized until the user explicitly confirms on the car screen.

---

## 2. Two Projection Modes, One Graphics Pipeline

DashCast offers two distinct ways to show content on your car screen:

### Car Browser (Off-Screen Virtual Display)
- Creates a private `VirtualDisplay` + `Presentation` hosting a hardware-accelerated Chromium `WebView`.
- Because it renders off-screen, **your phone stays completely free** — you can switch apps or lock your phone without interrupting playback on the car display.
- Car touch events (`onClick`, `onScroll`, `onFling`) are translated directly into `MotionEvent`s on the `WebView` with zero extra permissions.
- WebView renderer crashes (`onRenderProcessGone`) are caught gracefully so the app stays alive and logs the failure.

### Phone Mirror (`MediaProjection`)
- Uses Android's standard `MediaProjection` API inside a `mediaProjection` foreground service (`ScreenMirrorService`) to mirror any app on your phone.
- Capture dimensions are capped at a `1920px` long edge (preserving exact aspect ratio) so high-resolution displays do not overload memory or mid-range GPUs.
- Automatically reacts to phone rotation via `DisplayManager.DisplayListener`.

### Why a Single OpenGL ES 2.0 Compositor?
Android Auto gives each app a single output `Surface`. If Car Browser and Phone Mirror tried to disconnect and reconnect directly to that `Surface` when switching modes, Android's SurfaceFlinger can reject the producer handoff (`EGL_BAD_SURFACE`).

To avoid that completely, **`EglMirrorRenderer`** owns the car `Surface` exclusively and keeps two external OES `SurfaceTexture` inputs (one for Car Browser, one for Phone Mirror). Switching modes simply changes which GPU texture is drawn — zero surface teardown, instant switching, and smooth **Fit / Fill** aspect-ratio scaling on the GPU.

---

## 3. Device, Chip & Android Version Compatibility

- **Android 13+ (`minSdk = 33`, `targetSdk = 37`):** All core platform APIs used by DashCast — per-app `LocaleManager`, `POST_NOTIFICATIONS`, type-safe `Parcelable` extras, monochrome themed icons, and edge-to-edge system bars — are natively supported from Android 13 onward. Android 14+ `MediaProjectionConfig` is version-gated cleanly while keeping Android 15–17 security hardening (`targetSdk = 37`, HTTPS-only `usesCleartextTraffic="false"`).
- **Universal single APK:** DashCast has no custom C/C++ native code — only pure Kotlin and standard Android OpenGL ES 2.0. The tiny AndroidX helper libraries (`~58 KB` total) are packaged uncompressed and 16 KB page-aligned across all four ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`), so one APK works on almost every phone and head unit.
- **GPU driver resilience:** `EglMirrorRenderer` selects `RGBA8888` first and gracefully falls back to `RGB888` or a minimal OpenGL ES 2.0 config for broader compatibility across Adreno, Exynos Xclipse, Mali, and PowerVR GPUs.

---

## 4. Keep Awake & OLED Dimming

Starting with Android 16, locking your phone automatically terminates active `MediaProjection` sessions.

Instead of drawing a black rectangle over the screen (which would also darken the mirrored car image!), **`KeepAwakeDimController`** attaches a **1×1 pixel transparent, non-touchable overlay** with `FLAG_KEEP_SCREEN_ON` and `screenBrightness = 0.01f`. This keeps the phone unlocked and dims its physical backlight/OLED panel while the car display remains at full brightness.

---

## 5. Optional Car Touch Control & Privacy

When you enable **DashCast Touch Control** in Android Accessibility settings:
- Car touchscreen taps, scrolls, and flings are mapped through **`MirrorCoordinateMapper`** (accounting for Fit/Fill letterboxing or cropping) and injected onto your phone via `AccessibilityService.dispatchGesture()`.
- **Privacy by design:** The accessibility service requests gesture dispatch only — it never inspects windows, never reads on-screen text, and only operates while you are mirroring.
- **Why "Restricted settings" appears:** Android blocks Accessibility toggles for apps installed outside an app store by default. Allowing restricted settings in **App info → ⋮** lifts that block for DashCast.

---

## 6. Zero-Permission Local Debug Logs (`.jsonl`)

Android Auto bugs are often specific to a car head unit, phone OEM, or Android version. DashCast records structured local logs so you — or an AI debugging agent — can pinpoint issues in seconds without granting any storage permissions.

- **Where logs live:** `Android/data/dev.dashcast.app/files/logs/` (app-specific external storage — requires **zero** runtime storage permissions and is deleted automatically on uninstall).
- **Easy export:** Open **Settings → Debug logs** to toggle logging, **Share logs** (via `FileProvider`), **Save copy** to Downloads (via Android's system document picker), or **Clear logs**. You can also pull them directly over USB:
  ```bash
  adb pull /sdcard/Android/data/dev.dashcast.app/files/logs/
  ```
- **Format:** Rolling **NDJSON / JSON Lines (`.jsonl`)**, capped at **5 MB** (5 files × 1 MB), including an `app_started` environment snapshot and synchronous uncaught crash stack traces:
  ```json
  {"ts":"2026-12-25T06:40:12.418Z","seq":12,"session":"a1b2c3d4","lvl":"INFO","cat":"MIRROR","ev":"capture_started","thread":"main","data":{"w":1080,"h":1920,"dpi":369,"keepAwake":true}}
  ```
- **Privacy guardrails:** URL query parameters and fragments (`?token=...`, search terms) are stripped automatically before writing. Screen pixels, accessibility text, clipboard contents, and cookies are never logged.
- **Quick filtering examples:**
  ```bash
  # Show only warnings and errors
  jq 'select(.lvl=="WARN" or .lvl=="ERROR")' dashcast-logs.jsonl

  # Trace the mirroring and OpenGL pipeline
  jq 'select(.cat=="MIRROR" or .cat=="EGL")' dashcast-logs.jsonl

  # Fast grep for a specific event
  rg '"ev":"egl_' dashcast-logs.jsonl
  ```

---

## 7. Project Layout

```text
app/src/main/java/dev/dashcast/app/
├── car/        # Android Auto services, safety gate, CarHostScreen, VirtualWebViewRenderer
├── data/       # DataStore preferences, bookmarks, AA category slot switcher, session state
├── logging/    # Zero-permission NDJSON (.jsonl) rolling debug logger & crash handler
├── mirror/     # MediaProjection service, EglMirrorRenderer, coordinate mapper, dimmer, touch bridge
└── ui/         # Jetpack Compose Material 3 companion app, stage preview, settings, sheets
```

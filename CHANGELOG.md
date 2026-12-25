# Changelog

> [!CAUTION]
> **Drive Safely — Use Responsibly**
>
> DashCast is an independent open-source project provided as-is and is not affiliated with Google or Android Auto. **Never watch video or interact with distracting content while driving.** This app is intended strictly for **passengers or parked use only**. You are solely responsible for your driving, your passengers' safety, and complying with all local traffic laws.

All notable changes to **DashCast** are documented in this file.
This project adheres to [Semantic Versioning](https://semver.org/) and [Conventional Commits](https://www.conventionalcommits.org/).

## [1.1.0] - 2026-12-25

| Live on Android Auto | Phone Mirror (Light) | Steering-Wheel ±10s Seek |
| :---: | :---: | :---: |
| <img src="screenshots/home-connected.png" alt="Live on Android Auto" width="220" /> | <img src="screenshots/home-light.png" alt="Phone Mirror (Light)" width="220" /> | <img src="screenshots/settings-wheel-seek.png" alt="Steering-Wheel ±10s Seek" width="220" /> |

### Added
- **Configurable Steering Wheel Next / Prev (`±10s` Seek):** New **Settings → Steering wheel Next / Prev** selector switching between standard **Next / previous track** and deterministic **Seek ±10 seconds** across all 10 supported languages.
  - Works out of the box on any site in **Car Browser** via document-start `navigator.mediaSession` interception (`±10.0s` exact HTML5 `<video>`/`<audio>` seek).
  - Works generically across third-party media apps (YouTube, Spotify, VLC, podcasts, etc.) without hardcoding package names via optional Notification access (`DashCastMediaListenerService` + `WheelMediaController` proxy `MediaSession`).
- **Forensic Debug Logging & Freeze Watchdog:**
  - `MainThreadWatchdog` (runs only while car/mirroring is active) synchronously persists both `main` and `EglMirrorRenderer` stack traces with `fsync` if the UI thread stalls `> 1.5s`.
  - Captures previous-session `ApplicationExitInfo` (`previous_process_exit`), `onTrimMemory` memory pressure, `PowerManager` thermal status changes, `KeepAwakeDimController` events, `CarHostScreen` templates, and periodic 15s EGL `render_stats` + slow/failed `eglSwapBuffers` telemetry.
- **Illustrated Installation Guide:** Overhauled `INSTALL.md` with 15+ real-device step-by-step screenshots covering Shizuku, KingInstaller, Android Auto Developer settings, Steering wheel ±10s Notification access, Car Touch Control, Restricted settings, and Keep Awake & Dim.

### Fixed
- **Phone Mirroring Freeze & Backpressure:** Paced `EglMirrorRenderer` output (30 FPS in Mirror mode, 60 FPS in Browser mode) with `eglSwapInterval(0)` while immediately draining every incoming `SurfaceTexture` frame so 60–120Hz `MediaProjection` streams never back up SurfaceFlinger or stall `eglSwapBuffers`; added `eglSwapBuffers` error detection and dead-surface cleanup.
- **Adaptive Capture Resolution & Physical Touch Coordinates:** `ScreenMirrorService` now adapts capture resolution to the car display (`1280px` long edge for standard head units, up to `1920px` for ultra-high-res displays), debounces `onDisplayChanged` resizes, and maps Car Touch Control gestures using exact physical screen coordinates.
- **Keep Awake & Dim Safety:** Fixed a DataStore startup race in `ScreenMirrorService`, raised minimum dim brightness from `0.01f` to `0.05f` so the phone stays readable if picked up, and guarded `MirrorAccessibilityService` against overlapping in-flight gesture floods.
- Fixed a missing space before the bold *"Allow restricted settings"* label in the Restricted Settings guide sheet.

## [1.0.0] - 2026-12-25

### Added
- Mandatory per-session Android Auto safety confirmation gate before any browser or mirroring surface initializes.
- **Car Browser** mode: private `VirtualDisplay` + Chromium `WebView` projected to Android Auto while keeping the phone free and lockable, with native on-car **Search (🔍)** keyboard & voice search, pinned sites, phone URL/search handoff, and car toolbar controls.
- **Phone Mirror** mode: `MediaProjection` foreground capture with single-producer OpenGL ES 2.0 compositing, Fit/Fill scaling, high-visibility red **Stop mirroring** control, optional keep-awake OLED dimming overlay, and optional gesture-only `AccessibilityService` touch forwarding.
- Android Auto **Weather** category by default (preserving Google Maps/Waze and split-screen) with an optional **Navigation** fallback toggle.
- Expressive Material 3 companion UI with color-coded live stage header, live car display preview, System/Light/Dark themes, and **10 languages** (English US/UK, French, Spanish, German, Dutch, Italian, Ukrainian, Arabic RTL, and Persian RTL).
- Zero-permission local NDJSON (`.jsonl`) debug logging with automatic URL query redaction, 5 MB rolling cap, crash capture, and Share/Save/Clear controls in Settings.
- Android 13+ (`minSdk = 33`, `targetSdk = 37`) universal signed release APK with R8 shrinking, multi-profile EGL fallback, WebView renderer crash recovery, 16 KB page-aligned native packaging, and `SHA256SUMS.txt` verification.
- Complete documentation: `README.md`, `INSTALL.md`, `ARCHITECTURE.md`, `docs/SRS.md`, MIT `LICENSE`, and GitHub bug report template.

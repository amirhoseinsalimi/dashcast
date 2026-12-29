# Changelog

> [!CAUTION]
> **Drive Safely — Use Responsibly**
>
> DashCast is an independent open-source project provided as-is and is not affiliated with Google or Android Auto. **Never watch video or interact with distracting content while driving.** This app is intended strictly for **passengers or parked use only**. You are solely responsible for your driving, your passengers' safety, and complying with all local traffic laws.

All notable changes to **DashCast** are documented in this file.
This project adheres to [Semantic Versioning](https://semver.org/) and [Conventional Commits](https://www.conventionalcommits.org/).

## [1.2.0] - 2026-12-29

| Mirroring Screen Brightness | Expanded Bottom Sheet Actions | Setup & Help (`INSTALL.md` Link) |
| :---: | :---: | :---: |
| <img src="screenshots/settings-brightness.png" alt="Mirroring Screen Brightness" width="220" /> | <img src="screenshots/install-touch-sheet.png" alt="Expanded Bottom Sheet Actions" width="220" /> | <img src="screenshots/setup-help.png" alt="Setup and Help with INSTALL.md Link" width="220" /> |

### Added
- **Adjustable Mirroring Screen Brightness:** Added a **Mirroring screen brightness** slider (`5%`–`100%`, default **20%**) in **Settings** across all 10 languages. Adjusts the phone display brightness live while **Keep awake and dim** is active without darkening the car display.
- **Full Installation Guide Link in Setup & Help:** Added a direct **Full installation guide (`INSTALL.md`)** card inside **Setup and help** opening the illustrated GitHub guide in one tap.
- **Comprehensive Forensic Debug Logging:** Added `CoroutineExceptionHandler` crash capture (`uncaught_coroutine_exception`), human-readable `ApplicationExitInfo` reason names + `pssKb`, process `pid` and Android Auto package version in startup snapshots, `Log.w`/`Log.e` logcat mirroring, full Activity / `CarAppService` / `DashCastSession` / `CarHostScreen` / `ScreenMirrorService` lifecycle telemetry, `VirtualWebViewRenderer` failure logging, and detailed `WheelMediaController` diagnostics.

### Fixed
- **Bottom Sheet Action Visibility:** Modal bottom sheets now open directly to full expanded height (skipping `PartiallyExpanded`) with sticky action buttons pinned outside the scrollable body, so drivers and passengers never need to scroll to see primary actions.
- **Steering-Wheel Next/Prev Isolation & YouTube Mirroring Seek:**
  - Scoped `WheelMediaController` so third-party media apps (Telegram, Spotify, etc.) are no longer hijacked when DashCast is only bound in the background or not actively mirroring — Car Browser keeps its own isolated WebView `MediaSession` seek, and native default `Next / previous track` behavior is always preserved.
  - Fixed YouTube mirroring ±10s seek by observing all active third-party `MediaController`s (including sessions starting in `STATE_NONE`/`STATE_STOPPED`) and adding a follow-up media-button priority reclaim after ExoPlayer initializes audio.
- **Stale Car EGL Surface (`EGL_BAD_SURFACE` / `0x300d`) & Overlapping Sessions:** Detached stale car surfaces when switching Android Auto category slots or starting a new `DashCastSession`, guarded `EglMirrorRenderer` against invalid native `Surface` draws, tracked active `sessionTag` so a late `onDestroy` from an older session cannot clobber a newer active session, and fixed a DataStore startup race in `ScreenMirrorService`.
- **Car Launcher Icon Background:** Replaced the sizeless `<shape>` adaptive background with a `108dp × 108dp` `#FFC65C` `<vector>`, added full-bleed raster `mipmap-mdpi`–`xxxhdpi` icons, and unified `CarAppService` icons to `@mipmap/ic_launcher` so the Android Auto icon matches the mobile icon without a white circular background.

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

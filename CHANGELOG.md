# Changelog

> [!CAUTION]
> **Drive Safely — Use Responsibly**
>
> DashCast is an independent open-source project provided as-is and is not affiliated with Google or Android Auto. **Never watch video or interact with distracting content while driving.** This app is intended strictly for **passengers or parked use only**. You are solely responsible for your driving, your passengers' safety, and complying with all local traffic laws.

All notable changes to **DashCast** are documented in this file.
This project adheres to [Semantic Versioning](https://semver.org/) and [Conventional Commits](https://www.conventionalcommits.org/).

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

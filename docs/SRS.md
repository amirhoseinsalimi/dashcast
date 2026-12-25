# Software Requirements Specification (SRS)

## 1. Overview
DashCast is an open-source, Kotlin-based Android application that brings web media playback and phone screen mirroring to Android Auto on modern, non-rooted Android devices.

It is designed for sideloading and personal use. Nothing needs to be installed on the vehicle itself—the application runs entirely on the phone and projects onto the car's head unit over Android Auto.

> **Safety Notice:** Watching video or interacting with distracting content while driving is dangerous and illegal in most jurisdictions. This software is intended for passengers or parked use only. By using this application, you accept full responsibility for obeying local laws and operating your vehicle safely.

---

## 2. Target Environment & Requirements
- **Minimum Android Version:** Android 13 (API 33) and above
- **Root Access:** Not required
- **Vehicle Side:** Any head unit supporting Android Auto (wired or wireless); no vehicle modifications required
- **Distribution:** Open-source sideloaded universal APK (not distributed on Google Play)

---

## 3. Functional Requirements

### 3.1 Mandatory Safety Confirmation
- Every time a new Android Auto session starts, the app must display a blocking safety confirmation screen on the car display.
- No browser, media stream, or screen capture may initialize until the user explicitly confirms.
- Confirmation persists for the active Android Auto session (switching away and returning does not re-prompt) and resets when disconnected.

### 3.2 Independent Car Browser (Off-Screen Mode)
- Renders a built-in Chromium `WebView` on a private virtual display projected onto Android Auto's surface.
- Keeps the phone screen completely independent (users can use other apps or lock the phone while playback continues).
- Supports standard browser controls from the car display (back, forward, reload, home, bookmarks) and touch gestures (tap, scroll, fling) without requiring `AccessibilityService` or `MediaProjection`.
- Allows sending URLs or media links from the phone companion app directly to the car browser.

### 3.3 Full Screen Mirroring (Mirror Mode)
- Captures and mirrors the phone's screen onto Android Auto using Android's `MediaProjection` API via a foreground service.
- Renders through an aspect-ratio and rotation-aware pipeline (supporting fit/fill modes without distortion).
- Provides an optional keep-awake and OLED-dim/black overlay on the phone to prevent burn-in and avoid capture termination on screen lock.
- Supports optional bidirectional touch control from the car touchscreen via `AccessibilityService` (falls back to view-only mode if not enabled).

### 3.4 Android Auto Category Integration
- Built on the Jetpack Android for Cars App Library (`androidx.car.app`).
- Registers under the `WEATHER` category by default so primary navigation apps (e.g., Google Maps, Waze) remain intact and usable in split-screen.
- Provides a setting in the phone app to switch to the `NAVIGATION` category if a specific head unit requires it.

---

## 4. UI, Theming & Localization

### 4.1 Design System & Themes
- **Phone App:** Follows Material 3 design guidelines using Jetpack Compose.
- **Car Interface:** Follows the Android Auto / Jetpack Car App Library template and action-strip guidelines.
- **Themes:** Supports **Light**, **Dark**, and **System** (default) modes on the phone, while respecting Android Auto's automatic day/night theming on the car display.

### 4.2 Internationalization (i18n)
- Ships with **English (US)** (default), **English (UK)**, **French**, **Spanish**, **German**, **Dutch**, **Italian**, **Ukrainian**, **Arabic (RTL)**, and **Persian (RTL)**.
- Includes an in-app language switcher backed by Android's per-app language preferences (`LocaleManager`).
- All user-facing strings are externalized in standard Android XML resources (`res/values-<locale>/strings.xml`) so additional languages can be contributed without code changes.

---

## 5. Known Platform Limitations
- **Sideloading on Android 14+:** Android Auto verifies package installation sources for Car App Library apps. Installing via `adb install -i com.android.vending` (or an equivalent installer tool) with Android Auto Developer Mode enabled is required.
- **Protected Content (`FLAG_SECURE`):** Apps enforcing hardware DRM or screen-capture protection (e.g., Netflix, Disney+, banking apps) render as a black screen in Full Screen Mirroring mode on unrooted devices.
- **Screen Lock in Mirror Mode:** Starting with Android 16, locking the phone automatically stops active `MediaProjection` sessions. Use the built-in keep-awake overlay in Mirror Mode, or use Independent Car Browser mode when you want the phone locked.

---

## 6. Release & Contribution Standards
- Commit history follows **Conventional Commits** (`feat`, `fix`, `docs`, `refactor`, `build`, `chore`).
- Versioning follows **Semantic Versioning** (`MAJOR.MINOR.PATCH`).
- Every GitHub release page and changelog entry must include the driving safety and user-responsibility disclaimer prominently near the top.
- All documentation screenshots must be cropped to exclude the Android status bar and bottom gesture navigation handle.

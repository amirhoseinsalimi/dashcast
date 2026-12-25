# DashCast

Open-source **Car Browser** and **Phone Mirror** for Android Auto — built for modern, non-rooted Android devices (Android 13+).

[![Latest Release](https://img.shields.io/github/v/release/amirhoseinsalimi/dashcast?include_prereleases&label=Download%20APK&color=1F4FD8)](https://github.com/amirhoseinsalimi/dashcast/releases)
[![License: MIT](https://img.shields.io/badge/License-MIT-53565E)](LICENSE)
[![How It Works](https://img.shields.io/badge/Docs-Architecture-53565E)](ARCHITECTURE.md)

> [!CAUTION]
> **Drive Safely — Use Responsibly**
>
> DashCast is an independent open-source project provided as-is and is not affiliated with Google or Android Auto. **Never watch video or interact with distracting content while driving.** This app is intended strictly for **passengers or parked use only**. You are solely responsible for your driving, your passengers' safety, and complying with all local traffic laws.

---

## Download

Non-technical users can grab prebuilt APKs directly from the **[GitHub Releases page](https://github.com/amirhoseinsalimi/dashcast/releases)**.

Nothing needs to be installed on your car — DashCast runs entirely on your phone and projects onto your head unit through Android Auto.

---

## Screenshots

Browse all 8 captures in the **[`screenshots/`](screenshots/)** folder.

| Live on Android Auto | Phone Mirror (Light) | Settings |
| :---: | :---: | :---: |
| <img src="screenshots/home-connected.png" alt="Live on Android Auto" width="240" /> | <img src="screenshots/home-light.png" alt="Phone Mirror (Light)" width="240" /> | <img src="screenshots/settings.png" alt="Settings" width="240" /> |

---

## Features

- **Mandatory Safety Gate:** Blocks loading on every new Android Auto session until confirmed on the car display.
- **Car Browser (Phone Stays Free):** Runs an independent Chromium browser on a private virtual display projected to your car. Use or lock your phone freely while playback continues, send links or searches from your phone, and manage pinned sites.
- **Phone Mirror (Cast Any App):** Mirrors your phone screen to Android Auto with smooth **Fit / Fill** OpenGL scaling, optional **Keep awake and dim** (prevents screen lock while dimming your phone screen without darkening the car display), and optional **Car touch control**.
- **Works Alongside Navigation:** Uses Android Auto's **Weather** category by default so Google Maps, Waze, and split-screen keep working, with a **Navigation** fallback toggle in Settings if your car hides weather apps.
- **Themes & Languages:** Supports **System**, **Light**, and **Dark** themes, plus **10 languages**: English (US & UK), French, Spanish, German, Dutch, Italian, Ukrainian, Arabic (RTL), and Persian (RTL).
- **Zero-Permission Debug Logs:** Records filterable local `.jsonl` logs (with automatic URL query redaction) in **Settings → Debug logs** so you or an AI agent can trace device-specific issues easily.

---

## Requirements

- **Android 13 (API 33) or newer**
- **No root required**
- Any head unit supporting **Android Auto** (wired or wireless)

---

## How to Set Up

### 1. Install DashCast
1. Download the latest universal APK from **[Releases](https://github.com/amirhoseinsalimi/dashcast/releases)**.
2. Because Android 14+ checks the installer source for Android Auto apps, install it via ADB from a computer:
   ```bash
   adb install -i com.android.vending -r dashcast.apk
   ```
   *(If you install directly on the phone without `-i com.android.vending`, Android Auto may hide the app from the car launcher.)*

### 2. Enable Unknown Sources in Android Auto (One-Time)
1. Open **Android Auto** settings on your phone.
2. Scroll to the bottom, tap **Version**, then tap **Version and permission info** **10 times** and tap **OK** to unlock Developer settings.
3. Tap the menu **⋮** in the top corner → **Developer settings** → turn on **Unknown sources**.
4. Plug your phone into your car (or connect wirelessly), open **DashCast** on your car display, and confirm the safety notice.

### 3. Enable Car Touch Control *(Optional — for Phone Mirror)*
Phone Mirror works in view-only mode out of the box. If you also want taps and swipes on your car screen to control your phone:

1. In DashCast, switch to **Phone Mirror** and tap **Car touch control** → **Open Android settings**.
2. Open **Installed apps** (or **Downloaded apps**) → **DashCast Touch Control** and turn it on.
   - *Privacy note:* This service never reads screen content and only forwards touch gestures while mirroring is active.
3. **If Android blocks the toggle ("Restricted setting"):**
   1. Open **Settings → Apps → DashCast** (App info) — or tap **Android blocked the setting?** inside DashCast.
   2. Tap the **⋮** menu in the top corner and choose **Allow restricted settings**.
   3. Return to **Accessibility → Installed apps → DashCast Touch Control** and enable it.

### 4. Enable Keep Awake & Dim *(Optional — for Phone Mirror)*
Android stops screen mirroring whenever your phone locks. To keep the phone unlocked with low screen brightness while keeping the car screen bright:
1. In **Phone Mirror**, tap **Allow** next to **Keep awake and dim**.
2. Grant **Display over other apps** for DashCast, then toggle **Keep awake and dim** on.

---

## Technical Details & Docs

- **[ARCHITECTURE.md](ARCHITECTURE.md)** — Plain-English guide to how DashCast works under the hood (OpenGL compositor, Android 13+ compatibility, privacy guardrails, and `.jsonl` debug log filtering).
- **[CHANGELOG.md](CHANGELOG.md)** — Version history and release notes.
- **[docs/SRS.md](docs/SRS.md)** — Software Requirements Specification.
- **License:** Released under the **[MIT License](LICENSE)**.
- **Protected content note:** Apps that use hardware DRM (`FLAG_SECURE`) show a black screen in Phone Mirror mode on unrooted devices. Try opening the service in **Car Browser** instead.

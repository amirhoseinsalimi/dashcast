# DashCast

Open-source **Car Browser** and **Phone Mirror** for Android Auto — built for modern, non-rooted Android devices (Android 13+).

[![Latest Release](https://img.shields.io/github/v/release/amirhoseinsalimi/dashcast?include_prereleases&label=Download%20APK&color=1F4FD8)](https://github.com/amirhoseinsalimi/dashcast/releases)
[![Install Guide](https://img.shields.io/badge/Guide-How%20to%20Install-1F4FD8)](INSTALL.md)
[![License: MIT](https://img.shields.io/badge/License-MIT-53565E)](LICENSE)
[![How It Works](https://img.shields.io/badge/Docs-Architecture-53565E)](ARCHITECTURE.md)

> [!CAUTION]
> **Drive Safely — Use Responsibly**
>
> DashCast is an independent open-source project provided as-is and is not affiliated with Google or Android Auto. **Never watch video or interact with distracting content while driving.** This app is intended strictly for **passengers or parked use only**. You are solely responsible for your driving, your passengers' safety, and complying with all local traffic laws.

---

## Download & Installation

- **Download APK:** Grab the latest signed universal APK from the **[GitHub Releases page](https://github.com/amirhoseinsalimi/dashcast/releases)**.
- **Step-by-step setup:** Follow **[`INSTALL.md`](INSTALL.md)** for the complete non-technical installation guide (KingInstaller, Android Auto Developer settings, optional Car Touch Control, and Keep awake & dim).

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
- **Car Browser (Phone Stays Free):** Runs an independent Chromium browser on a private virtual display projected to your car. Use or lock your phone freely while playback continues, search or open sites via Android Auto's native on-car keyboard & voice search (🔍), or send links and manage pinned sites from your phone.
- **Phone Mirror (Cast Any App):** Mirrors your phone screen to Android Auto with paced, freeze-resistant OpenGL scaling (**Fit / Fill**), a high-visibility red **Stop mirroring** control, optional **Keep awake and dim** (prevents screen lock while dimming your phone screen without darkening the car display), and optional **Car touch control**.
- **Configurable Steering-Wheel Next / Prev (`±10s` Seek):** Switch in Settings between standard **Next / previous track** and deterministic **Seek ±10 seconds** — works immediately across all sites in Car Browser, and across third-party media apps (YouTube, Spotify, VLC, podcasts, etc.) via optional Notification access.
- **Works Alongside Navigation:** Uses Android Auto's **Weather** category by default so Google Maps, Waze, and split-screen keep working, with a **Navigation** fallback toggle in Settings if your car hides weather apps.
- **Themes:** Supports **System**, **Light**, and **Dark** themes with a color-coded status stage.
- **Zero-Permission Debug Logs:** Records filterable local `.jsonl` logs (with automatic URL query redaction) in **Settings → Debug logs** so you or an AI agent can trace device-specific issues easily.

---

## Languages

DashCast includes an in-app language switcher supporting **10 languages** (including full RTL layout support):

- 🇺🇸 **English (US)**
- 🇬🇧 **English (UK)**
- 🇫🇷 **Français** *(French)*
- 🇪🇸 **Español** *(Spanish)*
- 🇩🇪 **Deutsch** *(German)*
- 🇳🇱 **Nederlands** *(Dutch)*
- 🇮🇹 **Italiano** *(Italian)*
- 🇺🇦 **Українська** *(Ukrainian)*
- 🇸🇦 **العربية** *(Arabic — RTL)*
- 🇮🇷 **فارسی** *(Persian — RTL)*

---

## Requirements

- **Android 13 (API 33) or newer**
- **No root required**
- Any head unit supporting **Android Auto** (wired or wireless)

---

## Technical Details & Docs

- **[INSTALL.md](INSTALL.md)** — Complete installation & troubleshooting guide.
- **[ARCHITECTURE.md](ARCHITECTURE.md)** — Plain-English guide to how DashCast works under the hood (OpenGL compositor, Android 13+ compatibility, privacy guardrails, and `.jsonl` debug log filtering).
- **[CHANGELOG.md](CHANGELOG.md)** — Version history and release notes.
- **[docs/SRS.md](docs/SRS.md)** — Software Requirements Specification.
- **License:** Released under the **[MIT License](LICENSE)**.
- **Protected content note:** Apps that use hardware DRM (`FLAG_SECURE`) show a black screen in Phone Mirror mode on unrooted devices. Try opening the service in **Car Browser** instead.

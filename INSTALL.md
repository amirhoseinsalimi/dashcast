# Installing & Setting Up DashCast

> [!CAUTION]
> **Drive Safely — Use Responsibly**
>
> DashCast is an independent open-source project provided as-is and is not affiliated with Google or Android Auto. **Never watch video or interact with distracting content while driving.** This app is intended strictly for **passengers or parked use only**. You are solely responsible for your driving, your passengers' safety, and complying with all local traffic laws.

Nothing needs to be installed on your car — DashCast runs entirely on your **Android 13+ phone (no root required)** and streams to your head unit over wired or wireless Android Auto.

---

## Table of Contents

- [Quick-Start Checklist](#quick-start-checklist)
- [Step 1: Download DashCast](#step-1-download-dashcast)
- [Step 2: Install with KingInstaller (+ Shizuku)](#step-2-install-with-kinginstaller--shizuku)
- [Step 3: Unlock Android Auto Developer Settings (One-Time)](#step-3-unlock-android-auto-developer-settings-one-time)
- [Step 4: Choose Place in the Car (Weather vs. Navigation)](#step-4-choose-place-in-the-car-weather-vs-navigation)
- [Step 5: Configure Steering Wheel Next / Prev (±10s Seek) *(Optional)*](#step-5-configure-steering-wheel-next--prev-10s-seek-optional)
- [Step 6: Enable Car Touch Control *(Optional — for Phone Mirror)*](#step-6-enable-car-touch-control-optional--for-phone-mirror)
- [Step 7: Enable Keep Awake & Dim *(Optional — for Phone Mirror)*](#step-7-enable-keep-awake--dim-optional--for-phone-mirror)
- [Step 8: First Connection in Your Car](#step-8-first-connection-in-your-car)
- [Updating DashCast Later](#updating-dashcast-later)
- [Troubleshooting & Debug Logs](#troubleshooting--debug-logs)

---

## Quick-Start Checklist

| # | Step | Required? | Time |
| :-: | :--- | :---: | :-: |
| 1 | Download the signed universal APK from GitHub Releases | **Required** | 30 sec |
| 2 | Install via **KingInstaller** (Classic or Shizuku mode) | **Required** | 2 min |
| 3 | Enable **Developer mode** & **Unknown sources** in Android Auto | **Required** *(one-time)* | 1 min |
| 4 | Pick **Weather** (default) or **Navigation** slot in Settings | Optional | 10 sec |
| 5 | Set steering-wheel Next/Prev to **Seek ±10s** (+ Notification access for all media apps) | Optional | 30 sec |
| 6 | Enable **Car Touch Control** (Accessibility) for Phone Mirror taps/swipes | Optional | 1 min |
| 7 | Enable **Keep Awake & Dim** (Appear on top) so screen lock doesn't stop mirroring | Optional | 30 sec |

---

## Step 1: Download DashCast

1. On your phone, open the **[GitHub Releases page](https://github.com/amirhoseinsalimi/dashcast/releases)** and download the latest universal APK (`dashcast-*-universal.apk`) to your **Downloads** folder.
2. *(Optional)* Verify the file's SHA-256 checksum against the `SHA256SUMS.txt` attached to the release.
3. **Do not tap the APK directly in your file manager** — proceed to Step 2 so Android Auto recognizes DashCast.

---

## Step 2: Install with KingInstaller (+ Shizuku)

On Android 13–17, Android Auto checks which installer package placed an app on the device and **hides** sideloaded apps installed directly from a file manager or via raw `adb install`. Using **KingInstaller** installs DashCast with the installer metadata Android Auto expects — **without root**.

1. Download and install **Shizuku** from **[github.com/RikkaApps/Shizuku/releases](https://github.com/RikkaApps/Shizuku/releases)**.
2. Download and install **KingInstaller (v2.6.x or newer)** from **[github.com/fcaronte/KingInstaller/releases](https://github.com/fcaronte/KingInstaller/releases)**.
3. *(If you previously installed a debug build or installed DashCast without KingInstaller, uninstall DashCast first so the installer metadata starts fresh.)*
4. Open **KingInstaller**:
   - Tap **Select APK to install** and pick your downloaded `dashcast-*-universal.apk`.
   - Leave **Shizuku** off to try **Classic** mode first and tap **Install as king**.
   - **If Classic mode doesn't work on your Android version (common on Android 14–17 / Samsung One UI):**
     1. Open **Shizuku** and tap **Start via Wireless debugging** (tap **Pairing**, open Android *Developer options → Wireless debugging → Pair device with pairing code*, enter the code in the Shizuku notification, then tap **Start**). You can also start Shizuku over USB from a computer.
     2. Return to **KingInstaller**, toggle **Shizuku** **ON**, and tap **Install as king**.

| Shizuku (Wireless Debugging / USB) | KingInstaller (Select APK → Install as king) |
| :---: | :---: |
| <img src="screenshots/install-shizuku.png" alt="Shizuku start screen" width="260" /> | <img src="screenshots/install-kinginstaller.png" alt="KingInstaller main screen" width="260" /> |

> [!NOTE]
> KingInstaller may show a *"Not Android Auto-compatible"* notice on the optimized release APK. This is a harmless false positive caused by Android's resource shrinking (`isShrinkResources = true`) — continue and complete the install.

---

## Step 3: Unlock Android Auto Developer Settings (One-Time)

DashCast also includes an interactive copy of these steps inside **Settings → Setup and help** with a one-tap shortcut straight to Android Auto settings.

<p align="center">
  <img src="screenshots/setup-help.png" alt="DashCast Setup and Help Guide" width="260" />
</p>

1. Open **Android Auto** settings on your phone:
   - Either go to **Settings → Connected devices → Android Auto** (on Samsung: **Settings → Connected devices → Android Auto**),
   - Or open **DashCast → Settings → Setup and help → Open Android Auto settings**.
2. Scroll all the way to the bottom and tap **Version** to expand **Version and permission info**.
3. Tap **Version and permission info** **10 times** rapidly, then tap **OK** on the *"Allow development settings?"* dialog.
4. Tap the **⋮** menu in the top-right corner → **Developer settings**:
   - Tap **Application Mode** and set it to **Developer**.
   - Scroll down and check **Unknown sources**.

| 1. Scroll to Version (tap 10×) | 2. Set Application Mode → Developer | 3. Check Unknown sources |
| :---: | :---: | :---: |
| <img src="screenshots/install-aa-version.png" alt="Android Auto Version at bottom" width="240" /> | <img src="screenshots/install-aa-dev-settings.png" alt="Android Auto Developer settings Application Mode" width="240" /> | <img src="screenshots/install-aa-dev-unknown.png" alt="Android Auto Developer settings Unknown sources" width="240" /> |

5. **Refresh Android Auto's app cache:**
   - Open **Settings → Apps → Android Auto** → tap **Force stop**, then **Storage → Clear cache**.
6. Open **DashCast** once on your phone.
7. **Verify before going to your car:** open **Android Auto settings → Customize launcher** and confirm **DashCast** appears in the list and is checked.

---

## Step 4: Choose Place in the Car (Weather vs. Navigation)

<p align="center">
  <img src="screenshots/settings.png" alt="DashCast Settings" width="260" />
</p>

- **Weather (recommended — default):** Android Auto allows only one active Navigation app in the primary map slot. Using the Weather category leaves **Google Maps**, **Waze**, and **split-screen** completely intact.
- **Navigation (fallback):** Some factory head units hide Weather apps in the launcher. If DashCast appears in *Customize launcher* on your phone but does not appear on your car screen:
  1. Open **DashCast → Settings → Place in the car** and select **Navigation**.
  2. Force-stop **Android Auto**, unplug your USB cable (or disconnect wireless AA), and reconnect your phone.

---

## Step 5: Configure Steering Wheel Next / Prev (±10s Seek) *(Optional)*

By default, your car's steering-wheel **Next** / **Previous** buttons skip to the next or previous video/track. You can switch them to a deterministic **±10 second** jump in **DashCast → Settings → Steering wheel Next / Prev**:

- **In Car Browser:** Works immediately on **every website** (YouTube, Twitch, Vimeo, HTML5 video/audio players) with **zero extra permissions**.
- **Across all phone media apps (Phone Mirror & background audio):** Works generically for **any** media app (YouTube app, Spotify, VLC, Plex, podcast players, etc.) without knowing them in advance:
  1. In **DashCast → Settings → Steering wheel Next / Prev**, select **Seek ±10 seconds**.
  2. Tap **Allow notification access** inside the helper card.
  3. On Android's **Notification access** screen, turn **DashCast** **ON**.
     - *Privacy:* DashCast never reads, stores, or logs notification text — Android simply requires Notification access to query `MediaSessionManager` so DashCast can issue deterministic `seekTo(±10s)` commands to the active player.
     - If Android shows a *"Restricted setting"* popup on the toggle, follow the 3-step unblock guide in [Step 6](#if-android-blocks-the-toggle-restricted-settings) below (allowing restricted settings once unlocks both Accessibility and Notification access).

| Select Seek ±10 seconds in Settings | Enable DashCast in Notification access |
| :---: | :---: |
| <img src="screenshots/settings-wheel-seek.png" alt="Steering wheel Seek ±10 seconds setting" width="260" /> | <img src="screenshots/install-notification-access.png" alt="Android Notification access screen showing DashCast" width="260" /> |

---

## Step 6: Enable Car Touch Control *(Optional — for Phone Mirror)*

**Car Browser** touch works out of the box with no permissions. **Phone Mirror** works in view-only mode out of the box; enable **Car touch control** if you also want taps and swipes on your car screen to control your phone:

1. In DashCast, switch to **Phone Mirror** and tap **Car touch control**.
2. Tap **Open Android settings** on the sheet.
3. Open **Installed apps** *(or **Downloaded apps** on Pixel/AOSP)* → **DashCast Touch Control**.
4. Turn **DashCast Touch Control** **ON** and tap **Allow**.
   - *Privacy:* DashCast's accessibility service is gesture-only — it never inspects windows, never reads on-screen text, and only dispatches gestures while mirroring.

| 1. Tap Car touch control | 2. Accessibility → Installed apps | 3. Enable DashCast Touch Control |
| :---: | :---: | :---: |
| <img src="screenshots/install-touch-sheet.png" alt="DashCast Car Touch Control sheet" width="240" /> | <img src="screenshots/install-accessibility.png" alt="Android Accessibility Installed apps" width="240" /> | <img src="screenshots/install-accessibility-toggle.png" alt="DashCast Touch Control enabled" width="240" /> |

### If Android blocks the toggle ("Restricted settings")

Android 13+ blocks Accessibility and Notification access toggles for sideloaded apps until you lift the guard once:

1. Tap the blocked **DashCast Touch Control** toggle **once** and dismiss the *"For your security, this setting is currently unavailable"* popup.
   - *(Important on Samsung One UI: the **Allow restricted settings** menu item only appears after you tap the blocked switch at least once.)*
2. Open **Settings → Apps → DashCast** (App info) — or tap **Android blocked the setting? → Open app info** inside DashCast.
3. Tap the **⋮** menu in the top-right corner of **App info** and choose **Allow restricted settings** (confirm with PIN/fingerprint).
4. Return to **Accessibility → Installed apps → DashCast Touch Control** and turn it **ON**.

| Restricted settings guide inside DashCast | App info → DashCast (tap ⋮ top-right) |
| :---: | :---: |
| <img src="screenshots/install-restricted-sheet.png" alt="Restricted settings guide" width="260" /> | <img src="screenshots/install-app-info.png" alt="Android App info for DashCast" width="260" /> |

### If the "Allow" button on the confirmation dialog won't respond to taps

Android blocks taps on Accessibility confirmation dialogs whenever **any screen overlay** is active (anti-tapjacking protection):
- Temporarily stop active mirroring and turn off any floating chat bubbles, blue-light filters, screen dimmers, or edge widgets, then tap **Allow** again.

---

## Step 7: Enable Keep Awake & Dim *(Optional — for Phone Mirror)*

Starting with Android 16, locking your phone automatically terminates active `MediaProjection` screen mirroring. **Keep awake and dim** keeps your phone awake at minimal physical screen brightness while your car display stays at full brightness:

1. In DashCast's **Phone Mirror** panel, tap **Allow** next to **Keep awake and dim**.
2. Tap **Open Android settings** on the preview sheet.
3. On Android's **Appear on top** *(or **Display over other apps**)* list, scroll to **DashCast** and toggle it **ON**.
4. Return to DashCast and make sure **Keep awake and dim** is switched **ON**.

| 1. Tap Allow → Open Android settings | 2. Toggle DashCast ON in Appear on top |
| :---: | :---: |
| <img src="screenshots/install-keep-awake-sheet.png" alt="Keep awake and dim explanation sheet" width="260" /> | <img src="screenshots/install-appear-on-top.png" alt="Android Appear on top showing DashCast" width="260" /> |

---

## Step 8: First Connection in Your Car

1. Park safely and plug your phone into your car (or connect via wireless Android Auto).
2. Open **DashCast** from your car's Android Auto launcher.
3. Confirm the **Drive Safely** notice on your car screen — DashCast keeps all browser and mirroring surfaces shut off until confirmed each session.
4. Pick your mode either on your phone or from the car toolbar:
   - **Car Browser:** Your phone stays completely free and can be locked. Use the car screen's **Search (🔍)** icon for Android Auto's native keyboard and voice search, or send links/manage pinned sites from your phone.
   - **Phone Mirror:** Tap **Start mirroring** on your phone and accept Android's screen-share dialog. Switch **Fit / Fill** anytime on your phone or car display.

| Car Browser (Phone Stays Free) | Phone Mirror (Cast Any App) |
| :---: | :---: |
| <img src="screenshots/home-browser.png" alt="DashCast Car Browser panel" width="260" /> | <img src="screenshots/home-mirror.png" alt="DashCast Phone Mirror panel" width="260" /> |

---

## Updating DashCast Later

When a new DashCast release comes out, **always install the update through KingInstaller** (just like Step 2) rather than tapping the APK in a file manager or using `adb install`. Updating through KingInstaller preserves your bookmarks, settings, permissions, **and** the installer metadata Android Auto checks.

---

## Troubleshooting & Debug Logs

| Symptom | Likely Cause | Fix |
| :--- | :--- | :--- |
| **DashCast missing from Customize launcher** | Installed via file manager / `adb install` instead of KingInstaller, or *Unknown sources* is off | Uninstall DashCast, reinstall via **KingInstaller** (Step 2), enable **Unknown sources** (Step 3), force-stop & clear cache of Android Auto |
| **Visible in Customize launcher, hidden on car** | Head unit hides Weather apps | Switch **Settings → Place in the car → Navigation**, force-stop Android Auto, and reconnect |
| **Black screen in Netflix / banking apps (Mirror)** | Hardware DRM (`FLAG_SECURE`) blocks screen capture on unrooted Android | Open the site in **Car Browser** instead of Phone Mirror |
| **Mirroring stops when phone locks** | Android ends `MediaProjection` on lock | Enable **Keep awake and dim** (Step 7) |
| **Car taps don't control phone in Mirror mode** | Accessibility service off or blocked | Enable **DashCast Touch Control** (Step 6) |
| **Steering wheel Next/Prev still skips videos in YouTube app** | Setting is on *Next / previous track*, or Notification access isn't granted | Switch to **Seek ±10 seconds** and grant **Notification access** (Step 5) |
| **Typing on the car screen (Car Browser)** | Car keyboard is invoked via the search icon | Tap the **Search (🔍)** icon on the car action strip, or use **"Search or enter a site"** on your phone |

### Capturing & Sharing Debug Logs

<p align="center">
  <img src="screenshots/debug-logs.png" alt="DashCast Debug Logs" width="260" />
</p>

DashCast records structured local **`.jsonl`** diagnostics (including EGL render stats, main-thread freeze watchdog stack traces, previous process exit reasons, and media-seek events — with zero storage permissions and automatic URL query stripping):

- Open **Settings → Debug logs** to **Share logs**, **Save copy** to Downloads, or **Clear logs**.
- Or pull directly over USB:
  ```bash
  adb pull /sdcard/Android/data/dev.dashcast.app/files/logs/
  ```
- See [`ARCHITECTURE.md`](ARCHITECTURE.md) for `jq` / `rg` filtering commands.

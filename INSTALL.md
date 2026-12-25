# Installing DashCast

> [!CAUTION]
> **Drive Safely — Use Responsibly**
>
> DashCast is an independent open-source project provided as-is and is not affiliated with Google or Android Auto. **Never watch video or interact with distracting content while driving.** This app is intended strictly for **passengers or parked use only**. You are solely responsible for your driving, your passengers' safety, and complying with all local traffic laws.

Nothing needs to be installed on your car — DashCast runs entirely on your Android 13+ phone (no root required) and projects to your head unit over wired or wireless Android Auto.

---

## Step 1: Download DashCast

Download the latest universal APK from the **[GitHub Releases page](https://github.com/amirhoseinsalimi/dashcast/releases)** onto your phone's **Downloads** folder.

*(Optional)* You can verify the APK's SHA-256 checksum against the `SHA256SUMS.txt` file attached to each release.

---

## Step 2: Install with KingInstaller (Required for Real Cars)

On Android 13–17, Android Auto hides sideloaded apps that were installed by tapping a file directly in a file manager or via raw `adb install`. To make DashCast visible in your car's launcher without root, install the APK using two open-source tools from GitHub:

1. Download and install **Shizuku** from **[github.com/RikkaApps/Shizuku/releases](https://github.com/RikkaApps/Shizuku/releases)**.
2. Download and install **KingInstaller (v2.6.x or newer)** from **[github.com/fcaronte/KingInstaller/releases](https://github.com/fcaronte/KingInstaller/releases)**.
3. *(If you previously installed a debug build of DashCast, uninstall it first so the release signing key and installer metadata start fresh.)*
4. Open **KingInstaller**, select your downloaded `dashcast-*.apk` file, and install using **Classic** mode *(or **Shizuku** mode if Classic isn't available on your device — start Shizuku via Wireless debugging or USB first)*.
   - **Note:** KingInstaller may show a *"Not Android Auto-compatible"* notice on the optimized release APK. That is a harmless false positive caused by Android's resource path shrinking — go ahead and complete the install.

---

## Step 3: Enable Android Auto Developer Settings (One-Time)

<p align="center">
  <img src="screenshots/setup-help.png" alt="DashCast Setup and Help Guide" width="260" />
</p>

1. Open **Android Auto** settings on your phone (*Settings → Connected devices → Android Auto*, or tap **Settings → Setup and help → Open Android Auto settings** inside DashCast).
2. Scroll to the bottom, tap **Version**, then tap **Version and permission info** **10 times** and tap **OK** to unlock Developer settings.
3. Tap the **⋮** menu in the top-right corner → **Developer settings**:
   - Set **Application mode** to **Developer**.
   - Check **Unknown sources**.
4. Force-stop **Android Auto** and clear its **Cache** (*Settings → Apps → Android Auto → Storage → Clear cache*).
5. Open **DashCast** once on your phone.
6. Verify it worked before going to your car: open **Android Auto settings → Customize launcher** and confirm **DashCast** appears in the list (and is checked).

> [!TIP]
> **If your car hides Weather apps:** DashCast uses Android Auto's **Weather** category by default so Google Maps, Waze, and split-screen stay intact. If your head unit does not list Weather apps, open **DashCast → Settings → Place in the car** and switch to **Navigation**, then force-stop Android Auto and reconnect your phone.

<p align="center">
  <img src="screenshots/settings.png" alt="DashCast Settings" width="260" />
</p>

---

## Step 4: Enable Car Touch Control *(Optional — for Phone Mirror)*

Phone Mirror works in view-only mode out of the box. If you also want taps and swipes on your car screen to control your phone:

1. In DashCast, switch to **Phone Mirror** and tap **Car touch control → Open Android settings**.
2. Open **Installed apps** (or **Downloaded apps**) → **DashCast Touch Control** and turn it on.
   - *Privacy:* DashCast's accessibility service is gesture-only — it never reads screen content and only runs while mirroring is active.

### If Android blocks the toggle or won't let you tap "Allow"
Two Android security guards can block the Accessibility toggle on sideloaded apps:

1. **Restricted setting popup ("For your security, this setting is currently unavailable"):**
   - Tap the blocked **DashCast Touch Control** switch **once** and dismiss the popup (Samsung One UI only reveals the next menu option after you attempt it once).
   - Open **Settings → Apps → DashCast** (App info) — or tap **Android blocked the setting?** inside DashCast.
   - Tap the **⋮** menu in the top-right corner and select **Allow restricted settings**.
   - Return to **Accessibility → Installed apps → DashCast Touch Control** and enable it.
2. **The "Allow" checkbox or button doesn't respond to taps:**
   - Android blocks clicks on Accessibility permission dialogs whenever **any screen overlay** is active (anti-tapjacking protection).
   - Temporarily stop active mirroring and turn off any floating overlays, chat bubbles, blue-light filters, or edge widgets, then tap **Allow** again.

---

## Step 5: Enable Keep Awake & Dim *(Optional — for Phone Mirror)*

Android ends screen mirroring whenever your phone locks. To keep the phone unlocked with minimal screen brightness while keeping the car screen bright:

1. In **Phone Mirror**, tap **Allow** next to **Keep awake and dim**.
2. Grant **Display over other apps** for **DashCast**, return to DashCast, and switch **Keep awake and dim** on.

---

## Troubleshooting & Debug Logs

<p align="center">
  <img src="screenshots/debug-logs.png" alt="DashCast Debug Logs" width="260" />
</p>

- **Black screen in Netflix / banking apps (Phone Mirror):** Hardware DRM (`FLAG_SECURE`) blocks screen capture on unrooted Android devices. Try opening the site in **Car Browser** instead.
- **Typing on the car screen (Car Browser):** Tap the **Search (🔍)** icon on the car screen's action strip to open Android Auto's native keyboard and voice search, or use **"Search or enter a site"** on your phone.
- **Need to trace a bug?** Open **Settings → Debug logs** to share or save your local `.jsonl` log file (zero storage permissions needed; URL query parameters are stripped automatically). See [`ARCHITECTURE.md`](ARCHITECTURE.md) for `jq` / `rg` filtering commands.

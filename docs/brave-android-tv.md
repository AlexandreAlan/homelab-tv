# Running Brave Browser on Android TV

Standard Android TV app stores hide desktop/mobile browsers like **Brave** (`com.brave.browser`), and even when sideloaded via ADB, Brave does not declare an `android.intent.category.LEANBACK_LAUNCHER` activity — so it does not show up as a normal tile on TV launchers.

## How it is set up in this homelab

1. **Sideload Brave APK** matching the TV's CPU ABI (e.g., `armeabi-v7a` on 32-bit Android TVs like the TCL 32L5A) via ADB:
   ```bash
   adb install brave-arm.apk
   ```
2. **Add a tiny Leanback wrapper APK** (an Android TV stub with `LEANBACK_LAUNCHER` + an official TV banner drawable that simply fires `getLaunchIntentForPackage("com.brave.browser")`).
   - This makes Brave appear right in the launcher grid with a clean 16:9 banner tile alongside streaming apps, the Grafana Web Kiosk, and the Alarm add-on.
3. **Why Brave on a Homelab TV?**
   - Built-in ad/tracker blocking without extra extensions on a 940 MB RAM device.
   - Handy for quickly checking local web UIs (Proxmox, pfSense, OpenStack Horizon, Grafana login sessions) directly from the TV when needed.

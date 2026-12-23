# Third-Party Notices & Attribution

`homelab-tv` was built with respect for the open-source projects that made it possible.

## 1. CleanYourTV (`Gathin23/cleanyourtv`)

- **Upstream repository:** https://github.com/Gathin23/cleanyourtv
- **Author:** Gathin
- **License:** MIT License (`Copyright (c) 2026 Gathin`)
- **What is derived from upstream:**
  - The core Android TV launcher shell in `launcher/` (`com.gathin.tvhome`)
  - The ADB-over-TCP Python utilities in `tools/` (`tv.py`, `b64push.py`, `disable.sh`, `restore.sh`, `recovery.py`, `requirements.txt`)

## 2. Outfit Typeface

- **File:** `launcher/app/src/main/res/font/outfit.ttf`
- **Author:** The Outfit Project Authors
- **License:** SIL Open Font License 1.1 (`launcher/FONT-LICENSE-OFL.txt`)

## 3. Original Work & Redesign in `homelab-tv`

Authored by Alexandre Alan (`AlexandreAlan`) on top of the MIT base above:

- **`addons/web-kiosk/` (`io.github.alexandrealan.webkiosk`):** Full-screen Android TV kiosk add-on with multi-dashboard rotation (Grafana/Zabbix/status boards), per-page CSS zoom, automatic JavaScript container scrolling, ADB config push, and unit tests (`KioskConfigTest.java`).
- **`launcher/` extensions (`RemoteApiService.java`, `AlarmActivity.java`, `AlarmScheduler.java`, `AlarmReceiver.java`, `AlarmBootReceiver.java`):** Built-in LAN HTTP Foreground Service (`:8766`) for instant wallpaper updates and persistent alarm scheduling that survives app idle/reboots.
- **`addons/tv-remote/`:** Native Android TV sidebar UI for Countdown Timer, Alarm (backed by `RemoteApiService`), and Stopwatch with D-pad + Volume-key stepper controls.
- **`tv-remote-pwa/`:** Mobile-first Progressive Web App to pick photos from a phone gallery, resize to 1080p JPEG client-side, push wallpapers to the TV over LAN, and configure the TV alarm.
- **`docs/`:** TCL 32L5A (C06 / 940 MB RAM) debloat documentation and Android TV browser/homelab setup guides.

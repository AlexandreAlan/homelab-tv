# 📺 homelab-tv

> **Turn a low-RAM Android TV (~940 MB RAM) into a fast, ad-free home screen + Grafana NOC Wallboard + Smart Alarm + Phone PWA Remote.**

🇺🇸 English | [🇧🇷 Leia em Português](README.pt-BR.md)

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Platform: Android TV](https://img.shields.io/badge/Platform-Android%20TV%2011+-green.svg)](#architecture)
[![Upstream: cleanyourtv](https://img.shields.io/badge/Based%20on-Gathin23%2Fcleanyourtv-orange.svg)](https://github.com/Gathin23/cleanyourtv)

---

## Why I Built This

My bedroom TV is a **TCL 32L5A (Android TV 11, ~940 MB RAM)**. Out of the box, the stock launcher was sluggish, cluttered with ads/recommendations, and starved for memory.

As an infrastructure & homelab enthusiast, I wanted two things from the same screen:
1. **A fast, minimal, ad-free TV experience** for Netflix, Prime Video, YouTube, Disney+, and Brave.
2. **A one-click NOC wallboard from bed** — opening my **Grafana** infrastructure dashboards full-screen (auto-rotating and auto-scrolling) to check server & service health before even getting up, plus a native **TV Alarm / Timer** and a **phone web app (PWA)** to swap wallpapers and set alarms over Wi-Fi.

### Credits & Transparency

This project is **not** built from scratch in a vacuum — it is a personal redesign and homelab extension **based on [`Gathin23/cleanyourtv`](https://github.com/Gathin23/cleanyourtv)** (MIT License, Copyright © 2026 Gathin).

I kept the original MIT license and copyright notices intact ([`LICENSE`](LICENSE), [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)) and built my own modules on top of it to fit a homelab workflow:
- **`addons/web-kiosk/`** — Full-screen Grafana/Zabbix NOC kiosk app with rotation, per-page CSS zoom, JS auto-scroll, and unit tests.
- **`launcher/` extensions** — Embedded LAN HTTP Foreground Service (`:8766`) + native persistent Alarm engine.
- **`addons/tv-remote/`** — Native Android TV Alarm / Countdown Timer / Stopwatch UI.
- **`tv-remote-pwa/`** — Zero-backend mobile PWA to push wallpapers from your phone gallery and control the TV alarm over LAN.

---

## Screenshots

| Clean Ad-Free Home Screen | Grafana NOC Wallboard (`web-kiosk`) |
| :---: | :---: |
| ![Clean Home Launcher](docs/images/home-launcher.png) | ![Grafana Web Kiosk](docs/images/grafana-kiosk.jpg) |

| Native TV Alarm (`tv-remote`) | Countdown Timer (`tv-remote`) |
| :---: | :---: |
| ![TV Alarm](docs/images/tv-alarm.png) | ![TV Timer](docs/images/tv-timer.png) |

---

## Architecture

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                       Android TV (940 MB RAM)                           │
│                                                                         │
│  ┌───────────────────────────────────┐   ┌───────────────────────────┐  │
│  │ Custom Launcher (com.gathin.tvhome)│   │ Web Kiosk Add-on          │  │
│  │ • Clean Dock + Ambient Glow       │   │ (web-kiosk)               │  │
│  │ • RemoteApiService (HTTP :8766)   │   │ • Multi-page rotation     │  │
│  │ • AlarmScheduler + BootReceiver   │   │ • Per-page CSS zoom       │  │
│  └──────────────▲────────────────────┘   │ • Smart JS auto-scroll    │  │
│                 │ HTTP (LAN / localhost) └─────────────▲─────────────┘  │
│                 │                                      │ HTTPS          │
│  ┌──────────────┴──────────────┐                       │                │
│  │ TV Remote Add-on            │                       │                │
│  │ (Alarm / Timer / Stopwatch) │                       │                │
│  └─────────────────────────────┘                       │                │
└─────────────────▲──────────────────────────────────────┼────────────────┘
                  │ Wi-Fi LAN (:8766)                    │
     ┌────────────┴────────────┐           ┌─────────────┴─────────────┐
     │ Phone Companion PWA     │           │ Homelab / Infra Stack     │
     │ (tv-remote-pwa)         │           │ Grafana • Zabbix • Status │
     │ • Gallery → 1080p JPEG  │           └───────────────────────────┘
     │ • Set / Cancel Alarm    │
     └─────────────────────────┘
```

---

## Key Features

### 1. Grafana / Zabbix Web Kiosk (`addons/web-kiosk`)
- **Zero browser chrome:** true full-screen immersive WebView for monitoring dashboards.
- **Multi-dashboard rotation:** cycles through any list of URLs (`rotate_seconds`), independent of Grafana playlists.
- **Per-page CSS zoom (`zoom: 40`–`200`):** scales full dashboard panels cleanly instead of breaking layouts with `textZoom`.
- **Smart auto-scroll (`scroll_seconds`):** injects lightweight JS to locate the page's actual scrollable container (even Grafana's inner `<div>`) and pages through rows automatically.
- **Remote friendly:** press `OK/Center` to jump to the next dashboard immediately; `Back` returns to Home.
- **Unit tested:** includes JUnit tests for config parsing and validation (`KioskConfigTest.java`).

### 2. Built-in LAN HTTP API (`RemoteApiService.java`, Port `8766`)
Runs as a lightweight Android Foreground Service inside the launcher so the OS never kills it in the background:

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/ping` | Health check (`ok`) |
| `POST` | `/wallpaper` | Accepts raw JPEG bytes, writes `wallpaper.jpg`, triggers live Home reload |
| `GET` | `/alarm` | Returns current alarm state (`{"enabled":true,"hour":7,"minute":0}`) |
| `POST` | `/alarm` | Schedules daily/next alarm (`{"hour":7,"minute":30}`) |
| `POST` | `/alarm/cancel` | Cancels scheduled alarm |

### 3. Phone Companion PWA (`tv-remote-pwa`)
- Pure HTML/CSS/JS — host on any local static server (Nginx, Caddy, Python `http.server`, or GitHub Pages).
- Picks any photo from your phone gallery, resizes it client-side to `1920x1080` JPEG (85% quality), and pushes it straight to `http://<TV_IP>:8766/wallpaper`.
- Lets you view, schedule, or cancel the TV alarm from bed.

### 4. Debloated for <1 GB RAM TVs
- Tested on a **TCL 32L5A (`C06`, Android TV 11, 940 MB RAM)** — leaves **~348 MB RAM free** at idle after disabling 12 reversible OEM/Google bloat packages.
- See [`docs/debloat-tcl-32l5a.md`](docs/debloat-tcl-32l5a.md) and [`docs/brave-android-tv.md`](docs/brave-android-tv.md).

---

## Quick Start

### Prerequisites
- Android TV with **Developer Options → Network / USB Debugging (ADB)** enabled
- Python 3 + Java JDK + Android SDK (`ANDROID_HOME` set)

### 1. Set up the ADB Python tools
```bash
python3 -m venv tools/venv
tools/venv/bin/pip install -r tools/requirements.txt
TV_HOST=192.168.1.100 tools/venv/bin/python tools/tv.py --probe
```

### 2. Build & Install the Custom Launcher
```bash
cd launcher
TV_HOST=192.168.1.100 ./build-and-install.sh
```

### 3. Configure & Install the Grafana Web Kiosk
```bash
cd addons/web-kiosk
cp config.example.json config.json
# Edit config.json with your Grafana / Zabbix / status board URLs
TV_HOST=192.168.1.100 ./install.sh config.json
```

Example `config.json`:
```json
{
    "pages": [
        {
            "url": "https://grafana.example.com/d/noc-overview?kiosk",
            "zoom": 50
        },
        {
            "url": "https://grafana.example.com/d/servers?kiosk",
            "zoom": 85,
            "scroll_seconds": 10
        }
    ],
    "rotate_seconds": 90
}
```

### 4. Install the TV Alarm / Timer Add-on
```bash
cd addons/tv-remote
TV_HOST=192.168.1.100 ./build-and-install.sh
```

### 5. Serve the Phone Companion PWA on your LAN
```bash
cd tv-remote-pwa
python3 -m http.server 8095
```
Open `http://<YOUR_SERVER_IP>:8095` on your phone, enter your TV's LAN IP, and enjoy!

---

## Repository Structure

```text
homelab-tv/
├── launcher/                  # Customized Android TV launcher (RemoteApiService + Alarm engine)
├── addons/
│   ├── web-kiosk/             # Full-screen Grafana / Zabbix dashboard kiosk (with unit tests)
│   └── tv-remote/             # Native TV Alarm, Timer & Stopwatch add-on
├── tv-remote-pwa/             # Phone PWA for wallpaper upload & alarm control over LAN
├── tools/                     # ADB-over-TCP & reversible debloat scripts (from cleanyourtv)
├── docs/
│   ├── debloat-tcl-32l5a.md   # Reversible debloat list for TCL 32L5A (940 MB RAM)
│   ├── brave-android-tv.md    # Running Brave Browser with a Leanback tile on Android TV
│   └── images/                # Screenshots
├── THIRD_PARTY_NOTICES.md     # Full upstream attribution
├── README.md                  # English documentation
├── README.pt-BR.md            # Portuguese documentation
└── LICENSE                    # MIT License
```

---

## Security Note

`RemoteApiService` listens on port `8766` with **no authentication** — it is intentionally designed for **trusted home LAN use only**. Never expose port `8766` or ADB port `5555` to the public internet.

---

## License & Attribution

Licensed under the **MIT License** — see [`LICENSE`](LICENSE) and [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).

Special thanks to **Gathin** for creating [`Gathin23/cleanyourtv`](https://github.com/Gathin23/cleanyourtv), which made reclaiming low-end Android TVs clean and reversible.

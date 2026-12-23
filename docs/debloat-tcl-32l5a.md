# Debloat Guide — TCL 32L5A (C06 / Android TV 11 / 940 MB RAM)

This guide documents the exact bloatware packages disabled on a **TCL 32L5A (`ro.product.device = C06`, Android 11 / API 30, 940 MB RAM)** to recover memory and eliminate ads/recommendations while keeping core TV functionality intact (HDMI inputs, Wi-Fi, audio, casting, and streaming apps).

> **Safety first:** Packages are disabled per-user (`pm disable-user --user 0`), **not** uninstalled from `/system`. Every single change is 100% reversible without a factory reset.

## Packages Disabled (12 total)

| Package | Category | Why disabled |
| :--- | :--- | :--- |
| `com.google.android.tvlauncher` | Stock Launcher | Replaced by our lightweight custom launcher (`com.gathin.tvhome`) |
| `com.google.android.tvrecommendations` | Ads / Recommendations | Background recommendation & ad feed engine |
| `com.google.android.katniss` | Google Assistant | Heavy background RAM consumer on <1 GB TVs |
| `com.google.android.play.games` | Preinstalled App | Unused gaming hub |
| `com.google.android.youtube.tvmusic` | Preinstalled App | Unused stub |
| `com.google.android.feedback` | Telemetry | Feedback reporter |
| `com.tcl.guard` | OEM Bloat | TCL Safety Guard / cleaner background daemon |
| `com.tcl.esticker` | OEM Bloat | Retail store demo e-sticker overlay |
| `com.tcl.t_solo` | OEM Bloat | TCL promo / launcher helper |
| `com.tcl.copydatatotv` | OEM Bloat | Setup migration wizard |
| `au.com.stan.and` | Regional Bloat | Preinstalled regional streaming app |
| `tv.wuaki.apptv` | Regional Bloat | Rakuten TV preinstalled app |

> **Important:** Always install and verify your replacement launcher **before** disabling `com.google.android.tvlauncher`.

## Result on 940 MB Hardware

- **Total RAM:** `~940 MB` (`MemTotal: 939,628 kB`)
- **Available RAM idle on Home:** `~348 MB` (smooth D-pad navigation, instant app launches, zero home screen ads)

## Commands

Disable a package:

```bash
TV_HOST=192.168.1.100 tools/venv/bin/python tools/tv.py "pm disable-user --user 0 <package>"
```

Re-enable any package (instant rollback):

```bash
TV_HOST=192.168.1.100 tools/venv/bin/python tools/tv.py "pm enable --user 0 <package>"
```

Restore the stock Google TV launcher as default Home:

```bash
TV_HOST=192.168.1.100 tools/venv/bin/python tools/tv.py "pm enable --user 0 com.google.android.tvlauncher"
TV_HOST=192.168.1.100 tools/venv/bin/python tools/tv.py "cmd package set-home-activity --user 0 com.google.android.tvlauncher/.MainActivity"
```

#!/usr/bin/env bash
# Build Web Kiosk and install it on the TV, with your config.json.
#   TV_HOST=<tv ip> addons/web-kiosk/install.sh <config.json>
set -euo pipefail
TV_HOST="${TV_HOST:?set TV_HOST to the TV IP address}"
CONFIG="${1:?usage: TV_HOST=<tv ip> $0 <config.json>}"
[ -f "$CONFIG" ] || { echo "ERROR: $CONFIG not found" >&2; exit 1; }
cd "$(dirname "$0")"
TOOLS="$(cd ../../tools && pwd)"
PY=$TOOLS/venv/bin/python
[ -x "$PY" ] || PY=$TOOLS/venv/Scripts/python.exe
export MSYS_NO_PATHCONV=1
PKG=io.github.alexandrealan.webkiosk
# Script paths stay relative: with MSYS_NO_PATHCONV, Git Bash would hand Windows Python a /c/... path.
tv() { "$PY" -I ../../tools/tv.py "$@"; }

[ -f local.properties ] || { [ -n "${ANDROID_HOME:-}" ] && echo "sdk.dir=${ANDROID_HOME//\\//}" > local.properties; } || true
if [ -n "${JAVA_HOME:-}" ]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
./gradlew assembleRelease -q --console=plain

"$PY" -I ../../tools/b64push.py app/build/outputs/apk/release/app-release.apk /data/local/tmp/webkiosk.apk
OUT=$(tv 'pm install -r /data/local/tmp/webkiosk.apk; rm -f /data/local/tmp/webkiosk.apk')
echo "$OUT"
case "$OUT" in *Success*) ;; *) echo "ERROR: pm install failed" >&2; exit 1 ;; esac

"$PY" -I ../../tools/b64push.py "$CONFIG" /data/local/tmp/wk-config.json
STAGE=/data/local/tmp/wk-config.json
OUT=$(tv "d=/sdcard/Android/data/$PKG/files; if { mkdir -p \$d 2>/dev/null && cp $STAGE \$d/config.json 2>/dev/null; } || content write --uri content://$PKG.config/config.json < $STAGE; then echo config pushed; else echo config not written; fi; rm -f $STAGE")
echo "$OUT"
case "$OUT" in *"config pushed"*) ;; *) echo "ERROR: could not push config.json" >&2; exit 1 ;; esac

tv "am start -n $PKG/.MainActivity >/dev/null; echo opened"
echo "Installed. Web Kiosk is open on the TV; press Home and answer Show card for the card."

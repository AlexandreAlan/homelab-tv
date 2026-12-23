#!/usr/bin/env bash
# Build the Despertador addon and install it on the TV. It talks to RemoteApiService (the
# cleanyourtv launcher) over 127.0.0.1:8766, so the launcher must already have that service running.
#
# Usage: TV_HOST=192.168.1.50 addons/tv-remote/build-and-install.sh
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"
TOOLS="$HERE/../../tools"
: "${TV_HOST:?set TV_HOST to the TV IP address, e.g. TV_HOST=192.168.1.50 $0}"
PY="$TOOLS/venv/bin/python"
[ -x "$PY" ] || PY="$TOOLS/venv/Scripts/python.exe"
[ -x "$PY" ] || { echo "run: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt" >&2; exit 1; }
export MSYS_NO_PATHCONV=1
PKG=com.gathin.tvremote
tv() { "$PY" -I "$TOOLS/tv.py" "$@"; }

(cd "$HERE" && ./gradlew assembleRelease -q) || { echo "build failed (JDK 17 and Android SDK 34 needed; see launcher/README)" >&2; exit 1; }
"$PY" -I "$TOOLS/b64push.py" "$HERE/app/build/outputs/apk/release/app-release.apk" /data/local/tmp/tvremote.apk >/dev/null
tv "pm install -r /data/local/tmp/tvremote.apk; rm -f /data/local/tmp/tvremote.apk"
echo "Installed. O card 'Despertador' aparece na tela inicial do launcher."

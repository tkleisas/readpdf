#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APK="${1:-$ROOT/app/build/outputs/apk/release/app-release.apk}"
ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"

if [[ ! -f "$APK" ]]; then
  echo "Release APK not found: $APK" >&2
  echo "Run ./gradlew assembleRelease first." >&2
  exit 1
fi

ZIPALIGN="${ZIPALIGN:-}"
if [[ -z "$ZIPALIGN" ]]; then
  if command -v zipalign >/dev/null 2>&1; then
    ZIPALIGN="$(command -v zipalign)"
  else
    ZIPALIGN="$(find "$ANDROID_HOME/build-tools" -mindepth 2 -maxdepth 2 -name zipalign -type f 2>/dev/null | sort -V | tail -1)"
  fi
fi
if [[ -z "$ZIPALIGN" || ! -x "$ZIPALIGN" ]]; then
  echo "zipalign not found; set ZIPALIGN or ANDROID_HOME." >&2
  exit 1
fi
if ! command -v readelf >/dev/null 2>&1; then
  echo "readelf not found; install binutils." >&2
  exit 1
fi

echo "Checking 16 KB zip alignment..."
"$ZIPALIGN" -c -P 16 4 "$APK"

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

if ! unzip -q "$APK" 'lib/*' -d "$TMP"; then
  if unzip -l "$APK" | awk '{print $4}' | grep -q '^lib/'; then
    echo "Could not extract native libraries from $APK." >&2
    exit 1
  fi
  echo "No native libraries in this APK; nothing to align."
  exit 0
fi

if [[ ! -d "$TMP/lib" ]]; then
  echo "No native libraries in this APK; nothing to align."
  exit 0
fi

status=0
while IFS= read -r so; do
  method="$(unzip -lv "$APK" "${so#"$TMP"/}" | awk 'NR == 4 {print $2}')"
  if [[ "$method" != "Stored" ]]; then
    echo "Native library is compressed: ${so#"$TMP"/}" >&2
    status=1
  fi
  bad="$(readelf -lW "$so" | awk '/LOAD/ && $NF !~ /0x4000|0x8000|0x10000/ {print}')"
  if [[ -n "$bad" ]]; then
    echo "Unsupported LOAD alignment in ${so#"$TMP"/}:" >&2
    echo "$bad" >&2
    status=1
  else
    echo "OK: ${so#"$TMP"/}"
  fi
done < <(find "$TMP/lib" -name '*.so' | sort)

exit "$status"

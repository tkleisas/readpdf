#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APK="$ROOT/app/build/outputs/apk/release/app-release.apk"
ZIPALIGN="$HOME/Android/Sdk/build-tools/37.0.0/zipalign"

if [[ ! -f "$APK" ]]; then
  echo "Release APK not found. Run ./gradlew assembleRelease first." >&2
  exit 1
fi

echo "Checking 16 KB zip alignment..."
"$ZIPALIGN" -c -P 16 4 "$APK"

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
unzip -q "$APK" 'lib/*' -d "$TMP"

status=0
while IFS= read -r so; do
  bad="$(readelf -lW "$so" | awk '/LOAD/ && $NF !~ /0x4000|0x8000|0x10000/ {print}')"
  if [[ -n "$bad" ]]; then
    echo "Unsupported LOAD alignment in $so:" >&2
    echo "$bad" >&2
    status=1
  else
    echo "OK: ${so#"$TMP"/}"
  fi
done < <(find "$TMP/lib" -name '*.so' | sort)

exit "$status"

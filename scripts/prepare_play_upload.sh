#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

VERSION="$(sed -n 's/^[[:space:]]*versionName = "\([^"]*\)"/\1/p' app/build.gradle.kts | head -1)"
if [[ -z "$VERSION" ]]; then
  echo "Could not read versionName from app/build.gradle.kts" >&2
  exit 1
fi

AAB="app/build/outputs/bundle/release/app-release.aab"
MAPPING="app/build/outputs/mapping/release/mapping.txt"
OUT="playstore/upload"

if [[ ! -f "$AAB" ]]; then
  echo "Missing release AAB: $AAB" >&2
  echo "Run ./gradlew bundleRelease first." >&2
  exit 1
fi
if [[ ! -f "$MAPPING" ]]; then
  echo "Missing R8 mapping: $MAPPING" >&2
  echo "Run ./gradlew assembleRelease bundleRelease first." >&2
  exit 1
fi

mkdir -p "$OUT"
cp "$AAB" "$OUT/readpdf-v${VERSION}-release.aab"
cp "$MAPPING" "$OUT/readpdf-v${VERSION}-mapping.txt"
(
  cd "$OUT"
  sha256sum "readpdf-v${VERSION}-release.aab" "readpdf-v${VERSION}-mapping.txt" > SHA256SUMS
)

echo "Play upload files:"
ls -lh "$OUT/readpdf-v${VERSION}-release.aab" "$OUT/readpdf-v${VERSION}-mapping.txt"
cat "$OUT/SHA256SUMS"

#!/usr/bin/env python3
"""Compose Play Store screenshots from captured device frames.

Raw captures are produced with the screenshot build variant
(com.tkleisas.readpdf.screenshots). Pass the capture directory as the first
argument; it defaults to /tmp/opencode/finalraw.
This script crops the Android status and gesture bars, then publishes the
store assets and the smaller website previews.
"""

import sys
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
RAW = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("/tmp/opencode/finalraw")
PLAY = ROOT / "playstore" / "screenshots"
DOCS = ROOT / "docs" / "assets" / "screens"

# Crops remove the system status bar and gesture navigation bar.
SETS = {
    "phone": {
        "src_size": (1080, 1920),
        "crop": (0, 90, 1080, 1860),
        "files": [
            ("p-library.png", "01-library.png"),
            ("p-reader.png", "02-reader.png"),
            ("p-paged.png", "03-page-by-page.png"),
            ("p-search.png", "04-search.png"),
            ("p-contents.png", "05-contents.png"),
            ("p-night2.png", "06-night-mode.png"),
            ("p-select.png", "07-select-text.png"),
        ],
    },
    "tablet-7": {
        "src_size": (1200, 1920),
        "crop": (0, 64, 1200, 1860),
        "files": [
            ("t7-library.png", "01-library.png"),
            ("t7-reader.png", "02-reader.png"),
            ("t7-search.png", "03-search.png"),
            ("t7-contents.png", "04-contents.png"),
        ],
    },
    "tablet-10": {
        "src_size": (1600, 2560),
        "crop": (0, 64, 1600, 2500),
        "files": [
            ("t10-library.png", "01-library.png"),
            ("t10-continuous2.png", "02-reader.png"),
            ("t10-search.png", "03-search.png"),
            ("t10-contents2.png", "04-contents.png"),
            ("t10-night2.png", "05-night-mode.png"),
            ("t10-select2.png", "06-select-text.png"),
        ],
    },
}


def main() -> None:
    DOCS.mkdir(parents=True, exist_ok=True)
    for set_name, spec in SETS.items():
        out_dir = PLAY / set_name
        out_dir.mkdir(parents=True, exist_ok=True)
        for src_name, dest_name in spec["files"]:
            src = RAW / src_name
            if not src.exists():
                raise SystemExit(f"missing raw screenshot: {src}")
            im = Image.open(src).convert("RGB")
            if im.size != spec["src_size"]:
                raise SystemExit(f"{src.name}: expected {spec['src_size']}, got {im.size}")
            im = im.crop(spec["crop"])
            im.save(out_dir / dest_name, optimize=True)
            print(f"{out_dir.relative_to(ROOT)}/{dest_name} {im.width}x{im.height}")

    # Website previews: reuse the store captures, scaled down.
    site_sources = {
        "tablet-reader.png": PLAY / "tablet-10" / "02-reader.png",
        "tablet-search.png": PLAY / "tablet-10" / "03-search.png",
        "phone-reader.png": PLAY / "phone" / "02-reader.png",
        "phone-search.png": PLAY / "phone" / "04-search.png",
    }
    for name, src in site_sources.items():
        im = Image.open(src).convert("RGB")
        width = 900 if name.startswith("tablet") else 540
        height = round(im.height * width / im.width)
        im.resize((width, height), Image.LANCZOS).save(DOCS / name, optimize=True)
        print(f"{(DOCS / name).relative_to(ROOT)} {width}x{height}")


if __name__ == "__main__":
    main()

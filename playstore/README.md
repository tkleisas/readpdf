# ReadPDF Play Store assets

Everything needed for the Google Play listing lives in this directory. None of
these files are compiled into the app.

| Path | Purpose |
|---|---|
| `icon/readpdf-icon-512.png` | Play Console app icon, exactly 512 × 512 |
| `icon/readpdf-icon-1024.png` | High-resolution icon master |
| `feature-graphic/readpdf-feature-graphic-1024x500.png` | Store feature graphic |
| `screenshots/phone/` | Phone screenshots, 1080 × 1770 |
| `screenshots/tablet-7/` | 7-inch tablet screenshots, 1200 × 1796 |
| `screenshots/tablet-10/` | 10-inch tablet screenshots, 1600 × 2436 |
| `sample-pdfs/` | Fictional documents used for screenshot captures |
| `listing/en-US.md` | English (United States) listing copy |
| `listing/el-GR.md` | Greek (Greece) listing copy |
| `listing/whatsnew-en-US.txt` | English release notes for the current version |
| `listing/whatsnew-el-GR.txt` | Greek release notes for the current version |
| `PLAY_CONSOLE.md` | Console setup, data safety, content rating, upload plan |
| `AAB_CHECKLIST.md` | Release artifact and submission checklist |
| `privacy-policy.md` | Markdown source for the published privacy policy |

## Screenshot order

Phone:

1. Library
2. Continuous reader
3. Page-by-page reader
4. Search
5. Contents
6. Night mode
7. Text selection

7-inch tablet:

1. Library
2. Page-by-page reader with thumbnail rail
3. Search
4. Contents

10-inch tablet:

1. Library
2. Continuous reader with thumbnail rail
3. Search
4. Contents
5. Night mode
6. Text selection

The screenshots were captured from the `screenshot` build variant on an Android
16 tablet using the fictional PDFs in `sample-pdfs/`, then cropped to remove the
system status and gesture bars. The package used for captures is
`com.tkleisas.readpdf.screenshots`, so demo data is isolated from the release
app.

## Regenerate

```bash
python3 tools/generate_playstore_pdfs.py
python3 tools/generate_playstore_graphics.py
```

The PDF and graphic generators are deterministic. Screenshot capture requires a
connected Android device and the `screenshot` variant:

```bash
./gradlew :app:assembleScreenshot
adb install -r app/build/outputs/apk/screenshot/app-screenshot.apk
```

The demo documents are fictional. All names, text, and cover designs are original
and may be used freely with the store listing.

## Palette

| Role | Hex |
|---|---|
| Icon field | `#123C36` |
| Page | `#FFF7F2` |
| Fold | `#B8D8D0` |
| Ink | `#141B18` |
| Sand | `#E8D6B5` |
| Accent | `#C46545` |

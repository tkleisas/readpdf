# ReadPDF

[![License: GPL-3.0-only](https://img.shields.io/badge/license-GPL--3.0--only-blue.svg)](LICENSE)
[![Version](https://img.shields.io/badge/version-0.1.4-green.svg)](CHANGELOG.md)
[![CI](https://github.com/tkleisas/readpdf/actions/workflows/ci.yml/badge.svg)](https://github.com/tkleisas/readpdf/actions/workflows/ci.yml)

A focused, local-first PDF reader for Android phones and tablets.
Source: [github.com/tkleisas/readpdf](https://github.com/tkleisas/readpdf) ·
Website: [tkleisas.github.io/readpdf](https://tkleisas.github.io/readpdf/) ·
[Google Play](https://play.google.com/store/apps/details?id=com.tkleisas.readpdf)

- Kotlin + Jetpack Compose, Material 3
- Android 10+ (minSdk 29), targetSdk 36
- No accounts, ads, analytics, network permission, or third-party PDF engine
- Release APK under 3 MB before signing

## Features

- Open PDFs through the system picker or `ACTION_VIEW` / `ACTION_SEND`
- Recent documents with persisted URI permission and last-page resume
- Continuous vertical reading with pinch/double-tap zoom
- Page-by-page horizontal reading mode
- Optional tablet thumbnail rail with current-page sync
- Page jump, page indicator, and outline navigation
- Per-document bookmarks
- In-document search with match highlighting and next/previous navigation
- Single-page text selection with draggable handles and Copy / Select all
- External PDF hyperlinks
- Night page inversion, keep-screen-on
- Android print framework: full-quality copy for complete documents, 300 DPI raster output for page ranges and protected files, including Save as PDF
- English and Greek UI, with Android's per-app language picker on Android 13+
- Password-protected PDFs on supported platforms

## Platform capability gating

ReadPDF uses the platform `android.graphics.pdf.PdfRenderer`; it does not bundle a PDF engine.

| Android version | Rendering | Search / selection / links | Password PDFs |
|---|---|---|---|
| Android 10–11 | Legacy `PdfRenderer` | Not exposed by Android | Unsupported |
| Android 12–14 with PDF Mainline extension 13+ | `PdfRendererPreV` | Available | Available |
| Android 15+ | Modern `PdfRenderer` | Available | Available |

The UI checks capabilities and hides unsupported actions rather than failing. On legacy devices the reader still renders, zooms, prints, shows thumbnails, bookmarks, outline, and night mode.

## Architecture

```
:app
 ├─ :feature:library
 ├─ :feature:reader
 ├─ :core:data
 └─ :core:pdf
```

| Module | Responsibility |
|---|---|
| `:app` | Activity, intents, navigation state, theme, manual app graph |
| `:core:pdf` | Renderer adapters, thread-safe sessions, outline parser, print engine |
| `:core:data` | Recents, bookmarks, settings, metadata, URI permissions |
| `:feature:library` | Recent-document library and picker entry point |
| `:feature:reader` | Reader state machine, viewports, chrome, search, selection |

Key seams:

- `PdfDocumentSession` / `PdfSessionFactory` isolate the three platform renderer generations.
- All renderer access is serialized on one dedicated thread.
- Pure geometry (`PageViewportGeometry`, `ContinuousPageLayout`, `PagedPageLayout`, `PageRenderSizing`) has JVM tests.
- `ReaderSearchController`, `ReaderViewModel`, and data repositories are tested with hand-written fakes.
- `PdfPrintEngine` is separated from the platform `PrintDocumentAdapter` callback shell for testability.
- The outline parser is a focused PDF structure reader, not a general PDF library. It supports classic and stream xrefs, object streams, Flate/predictors, named destinations, UTF-16 titles, and nested outlines.
- No Hilt, Room, Coil, Retrofit, or mocking framework. Dependencies are constructor-injected through one small `AppGraph`.

## Build and test

The project uses Gradle 9.7, AGP 9.3.1, Kotlin 2.4.21, and Compose BOM 2026.12.00.

```bash
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest
./gradlew lintDebug
./gradlew assembleRelease bundleRelease
./scripts/check_16kb.sh
```

Release builds read the upload key from `~/.volna/keystore.properties`
(override with `READPDF_KEYSTORE_PROPERTIES`). The key and its passwords are
never committed. The release APK/AAB are R8-minified, resource-shrunk, and
verified for 16 KB page-size alignment.

## Store assets

Play Store artwork, screenshots, listing copy, and the submission checklist live
in [playstore/](playstore/). After a release build, create the named Play upload
AAB and mapping in `playstore/upload/` with:

```bash
./scripts/prepare_play_upload.sh
```

Regenerate the fictional demo documents and graphics with:

```bash
python3 tools/generate_playstore_pdfs.py
python3 tools/generate_playstore_graphics.py
```

Screenshots come from a separate `screenshot` build variant so demo data does not
touch the normal app:

```bash
./gradlew :app:assembleScreenshot
```

GitHub Actions runs unit tests, lint, the release build, and 16 KB alignment
checks on every push and pull request. Instrumentation tests run against the
connected device(s). The suite used during development covered:

- Real renderer rendering, search, text selection, and error mapping on Android 16
- Legacy renderer rendering on an API 29 emulator
- Print output round-tripping through `PdfRenderer`
- Outline parsing for classic, xref-stream, predicted, and object-stream PDFs
- Compose library and reader state UI tests
- Reader state machine, search, persistence, geometry, and page-range tests

## Localization

Default resources are English. Greek translations live in `values-el` in the app, library, reader, and PDF modules. `locales_config.xml` enables the Android 13+ per-app language picker. On older versions the app follows the system language.

## Deliberate limitations

- The platform PDF API does not expose document-outline bookmarks directly; ReadPDF reads the outline itself from unencrypted PDFs and fails gracefully on damaged or encrypted outlines.
- Internal link *annotations* are not surfaced by the platform API; internal navigation is available through the outline and bookmarks. External link annotations are supported.
- Text selection is single-page.
- Annotations, form editing, OCR, and cloud sync are intentionally out of scope.

## Versioning

Releases use Semantic Versioning and annotated Git tags such as `v0.1.0`.
The app `versionName` matches the tag, while `versionCode` increases monotonically.
See [docs/releasing.md](docs/releasing.md) and [CHANGELOG.md](CHANGELOG.md).

## Credits

- **Product manager:** Tasos Kleisas
- **AI software engineer:** OpenCode Agent · DeepSeek V4.1 Flash 1017

## License

ReadPDF is free software licensed under the
[GNU General Public License v3.0 only](LICENSE) (`GPL-3.0-only`).

Copyright (C) 2026 Tasos Kleisas.

## Privacy

PDFs are opened read-only through the Storage Access Framework. ReadPDF has no network permission and keeps recents, bookmarks, and settings in local DataStore storage. Android cloud backup and device-transfer extraction are disabled, so this local data is not copied off the device by the platform backup system.

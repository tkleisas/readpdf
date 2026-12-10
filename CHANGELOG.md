# Changelog

All notable changes to ReadPDF are documented here.
The project follows [Semantic Versioning](https://semver.org/) with Git tags of
the form `vMAJOR.MINOR.PATCH`.

## [0.1.4] - 2026-12-10

### Fixed

- Print writes now run on a dedicated executor, invoke exactly one terminal
  callback on the main thread, and no longer block the UI during large jobs.
- Search stops at a bounded match count, publishes results in page batches, and
  groups highlights by page once instead of filtering the full list for every
  rendered page. The search sheet reports when results are truncated.
- The 16 KB alignment check now treats an APK with no native libraries as
  compliant instead of failing during extraction.
- Coroutine cancellation is preserved in renderer opening, outline loading,
  search, printing, selection, and related suspend paths.
- PDF hyperlinks are limited to HTTP, HTTPS, and mailto schemes. Unsupported
  schemes and missing handlers now show feedback instead of failing silently.
- The continuous reader reports the page occupying most of the viewport rather
  than always using the first visible page.

### Added

- GitHub Actions CI for unit tests, lint, release compilation, and 16 KB
  alignment checks.
- Deterministic malformed-input corpus tests for the outline parser.
- Unit tests for bounded search, link policy, page visibility, and asynchronous
  print dispatch.

## [0.1.3] - 2026-12-10

### Changed

- Disabled Android cloud backup and device-transfer extraction for app data.
  Recents, bookmarks, reader preferences, and persisted document URIs no longer
  leave the device through the platform backup system.

## [0.1.2] - 2026-12-10

### Changed

- Release builds are signed with the project upload key read from
  `~/.volna/keystore.properties`; secrets remain outside the repository.
- Enabled R8 full mode with access/repackage optimization and non-legacy native
  library packaging.
- Added a `screenshot` build variant and the Play Store asset set: icon, feature
  graphic, phone/7-inch/10-inch screenshots, English and Greek listing copy,
  privacy policy, data-safety notes, and an upload checklist.
- Added 16 KB page-size verification and a public GitHub Pages site with the
  privacy policy.

### Fixed

- None; no user-facing reader changes.

## [0.1.1] - 2026-12-10

### Fixed

- Zoom now anchors around the pinch centroid or double-tap point instead of keeping
  the page's left edge fixed.
- Horizontal panning works after zooming, including two-finger panning during a
  pinch gesture.
- Paged-mode double-tap zoom anchors around the tapped point.

## [0.1.0] - 2026-12-10

Initial public release.

### Added

- Local PDF library with recent documents and persisted read permissions
- Continuous vertical and page-by-page reading modes
- Pinch and double-tap zoom with memory-aware page rendering
- Optional tablet thumbnail rail with current-page synchronization
- Last-page resume, per-document bookmarks, and outline navigation
- In-document search with highlighting and exact-match navigation
- Single-page text selection with draggable handles, Copy, and Select all
- External PDF hyperlinks
- Night page inversion and keep-screen-on
- Password-protected PDF support on capable Android versions
- Android printing, including page ranges, Save as PDF, and protected files
- English and Greek localization with per-app language selection on Android 13+
- Focused in-house PDF outline parser for classic and modern PDF structures
- GPL-3.0-only licensing and About screen with version and credits

[0.1.4]: https://github.com/tkleisas/readpdf/releases/tag/v0.1.4
[0.1.3]: https://github.com/tkleisas/readpdf/releases/tag/v0.1.3
[0.1.2]: https://github.com/tkleisas/readpdf/releases/tag/v0.1.2
[0.1.1]: https://github.com/tkleisas/readpdf/releases/tag/v0.1.1
[0.1.0]: https://github.com/tkleisas/readpdf/releases/tag/v0.1.0

# Architecture notes

## Reader data flow

```
MainActivity / intents
        │
        ▼
MainViewModel (SavedStateHandle route)
        │
        ▼
ReaderRoute
  ├─ ReaderViewModel: open/close session, progress, password, bookmarks, settings, print request
  ├─ ReaderSearchController: query debounce, page-by-page results, result navigation
  ├─ ReaderOutlineState: off-main structured outline read
  └─ ReaderViewportState: page identity/jump bridge between continuous and paged viewports
```

`ReaderViewModel` owns only the document lifecycle and persisted reading state. Search is a separate controller. The PDF structure parser and printing engine have no Compose dependencies.

## Rendering

- `PlatformPdfSessionFactory` protects all renderer calls with a single-thread dispatcher.
- Page bitmaps are sized by `PageRenderSizing` using a memory-class-derived budget (`RenderBudgetPolicy`).
- Zoomed pages re-render after a short debounce; the previous bitmap stays visible in the meantime.
- Continuous mode combines a `LazyColumn` with a horizontal scroll container at zoom > 1.
- Paged mode centers a fit-page layout and clamps pan so page edges cannot leave gaps.
- Search and selection overlays are drawn in page space and use the same transforms as rendering.

## PDF structure parser

The outline reader is intentionally narrow:

- `PdfInput` provides random access over a byte array (tests) or a file channel (production).
- `PdfLexer` parses PDF values and strings.
- `PdfXrefReader` handles classic tables, xref streams, hybrid `/XRefStm`, `/Prev`, Flate + PNG/TIFF predictors.
- `PdfObjectResolver` handles indirect objects and compressed object streams.
- `PdfOutlineParser` maps page references/named destinations and walks `/Outlines`.

Every stage has hard limits for object counts, recursion, titles, and decoded stream size. Encrypted or malformed documents return `Unavailable` rather than surfacing a parser exception.

## Printing

`PdfPrintEngine`:

1. Normalizes requested page ranges.
2. Streams the original PDF for a complete, unencrypted document.
3. Rasterizes at 300 DPI when pages are selected or a password is required.
4. Writes a valid PDF and reports back the source ranges written.

`PdfPrintDocumentAdapter` only translates framework callbacks to engine results.

## Test strategy

- Pure JVM: geometry, viewport state, page rendering sizes, recents/bookmarks/settings codecs and repositories, reader state machine, search controller, page-range normalization, outline parsing.
- Instrumented: platform renderer, text selection, search, print engine, Compose library/reader UI.
- Two devices were used throughout: a physical Android 16 tablet and an Android 10 (API 29) emulator.

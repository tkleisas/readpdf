# Releasing ReadPDF

## Versioning scheme

ReadPDF uses [Semantic Versioning](https://semver.org/):

- `MAJOR` — incompatible user-facing changes or a new product generation
- `MINOR` — backward-compatible features
- `PATCH` — backward-compatible bug fixes
- Pre-releases use suffixes such as `v0.2.0-alpha01`

Git tags are annotated and use a leading `v`, for example `v0.1.0`.
The Android `versionName` matches the tag without the `v`. `versionCode` is a
separate, monotonically increasing integer used by Android and Google Play.

| Release | versionName | versionCode | Git tag |
|---|---|---|---|
| First release | `0.1.0` | `1` | `v0.1.0` |
| Zoom/pan fix | `0.1.1` | `2` | `v0.1.1` |
| Play Store preparation | `0.1.2` | `3` | `v0.1.2` |
| Backup/privacy hardening | `0.1.3` | `4` | `v0.1.3` |
| Performance and robustness fixes | `0.1.4` | `5` | `v0.1.4` |

## Signing

Release builds read the upload key from `~/.volna/keystore.properties` by
default. Set `READPDF_KEYSTORE_PROPERTIES` to point at another properties file
when needed. Relative `storeFile` values are resolved against the properties
file, so the key can live outside the repository.

The properties file supplies `storeFile`, `storePassword`, `keyAlias`, and
`keyPassword`. Never commit it, the `.p12`/`.jks` key, or the passwords. If the
file is missing, the release build is unsigned rather than silently using a
different key.

## Release checklist

1. Update `versionName` and `versionCode` in `app/build.gradle.kts`.
2. Update `CHANGELOG.md` with the release date and changes.
3. Run the full verification suite:
   ```bash
   ./gradlew testDebugUnitTest lintDebug connectedDebugAndroidTest \
       assembleRelease bundleRelease
   ./scripts/check_16kb.sh
   ```
4. Commit the release changes.
5. Create an annotated tag:
   ```bash
   git tag -a v0.1.2 -m "ReadPDF v0.1.2"
   ```
6. Push the branch and tag:
   ```bash
   git push origin main
   git push origin v0.1.2
   ```
7. Create a GitHub release from the tag and copy the matching changelog section.
   Attach the signed release APK. The AAB is uploaded to Google Play, not
   attached to the public release.
8. Run `./scripts/prepare_play_upload.sh`, then upload
   `playstore/upload/readpdf-v<version>-release.aab` and the matching mapping
   file directly to Play Console production. Complete the data-safety and
   content-rating forms and follow
   [playstore/PLAY_CONSOLE.md](../playstore/PLAY_CONSOLE.md).

The About screen reads the version from `BuildConfig`, so it always reflects the
build that is installed.

## Store and website assets

- Play Store package: `playstore/` (icon, feature graphic, screenshots, listing
  copy, privacy policy, console notes).
- Public site and privacy policy: `docs/`, published through GitHub Pages from
  `main` / `/docs`.
- The privacy policy URL used in Play Console is
  `https://tkleisas.github.io/readpdf/privacy.html`.
- Screenshot captures use the `screenshot` variant
  (`./gradlew :app:assembleScreenshot`) and the demo PDFs in
  `playstore/sample-pdfs/`.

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

## Release checklist

1. Update `versionName` and `versionCode` in `app/build.gradle.kts`.
2. Update `CHANGELOG.md` with the release date and changes.
3. Run the full verification suite:
   ```bash
   ./gradlew testDebugUnitTest lintDebug connectedDebugAndroidTest assembleRelease
   ```
4. Commit the release changes.
5. Create an annotated tag:
   ```bash
   git tag -a v0.1.0 -m "ReadPDF v0.1.0"
   ```
6. Push the branch and tag:
   ```bash
   git push origin main
   git push origin v0.1.0
   ```
7. Create a GitHub release from the tag and copy the matching changelog section.
8. Optionally attach the signed release APK. Release signing keys are never
   committed to the repository.

The About screen reads the version from `BuildConfig`, so it always reflects the
build that is installed.

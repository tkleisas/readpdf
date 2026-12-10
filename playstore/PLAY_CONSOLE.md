# Play Console submission notes

## Release identity

- Package: `com.tkleisas.readpdf`
- Version name: `0.1.4`
- Version code: `5`
- Min SDK: 29 (Android 10)
- Target SDK: 36
- Build artifact: `app/build/outputs/bundle/release/app-release.aab`
- Ready-to-upload AAB: `playstore/upload/readpdf-v0.1.4-release.aab`
- Ready-to-upload R8 mapping: `playstore/upload/readpdf-v0.1.4-mapping.txt`
- Signed with the local upload key from `~/.volna/keystore.properties`; never commit or upload the key itself.

## Store listing

- Default language: English (United States)
- Additional language: Greek (`el-GR`)
- Category: Productivity (alternative: Books & Reference)
- App type: Application, free
- Contains ads: No
- In-app purchases: No
- App access: No login or restricted access
- Website: https://tkleisas.github.io/readpdf/
- Privacy policy: https://tkleisas.github.io/readpdf/privacy.html
- Support: https://github.com/tkleisas/readpdf/issues
- Contact email: use the developer email configured in Play Console (not stored in this repo)
- Icon: `icon/readpdf-icon-512.png` (512 × 512)
- Feature graphic: `feature-graphic/readpdf-feature-graphic-1024x500.png` (1024 × 500)
- Phone screenshots: `screenshots/phone/` (1080 × 1770)
- 7-inch tablet screenshots: `screenshots/tablet-7/` (1200 × 1796)
- 10-inch tablet screenshots: `screenshots/tablet-10/` (1600 × 2436)
- Screenshots use the English UI. The Greek listing may reuse them or add Greek captures later.
- Release notes: `listing/whatsnew-en-US.txt` and `listing/whatsnew-el-GR.txt`.

## Data safety answers

- Does the app collect or share any required user data? **No.**
- Data collection: **None.**
- Data sharing: **None.**
- Analytics: **None.**
- Advertising: **None.**
- Account creation: **No.**
- Data deletion: users can clear recents/bookmarks/settings from the app or remove all app data via Android settings; no server-side data exists.
- Encryption in transit: not applicable because no data is transmitted.
- Is the app designed for children? No.
- Families policy: not applicable.

ReadPDF stores document URIs/display names, last page, bookmarks, and reader preferences locally on the device. It has no `INTERNET` permission. Android cloud backup and device-transfer extraction are disabled, so this data is not copied off-device by the platform backup system.

## Content rating

Questionnaire guidance:

- Violence, sexuality, language, controlled substances, gambling: No
- User-generated content sharing: No
- Social features: No
- Ads: No
- In-app purchases: No
- Location sharing: No
- The app is a general-purpose document reader; not child-directed.

Expected rating: Everyone / PEGI 3 / USK 0.

## Permissions and manifest

- No `INTERNET`
- No broad storage permission; uses the Storage Access Framework
- No location, contacts, camera, microphone, or advertising ID access
- Only the AndroidX internal permission `com.tkleisas.readpdf.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`

## 16 KB page size compliance

Verified for the release APK and for a universal APK generated from the release
AAB with bundletool 1.18.3:

- All native libraries are stored uncompressed and 16 KB zip-aligned.
- Every ELF `LOAD` segment uses `2**14` (16 KB) or larger alignment.
- Libraries present: `libandroidx.graphics.path.so`, `libdatastore_shared_counter.so`.
- Verification script: `scripts/check_16kb.sh` (APK).

## Release checks

```bash
./gradlew testDebugUnitTest lintDebug assembleRelease bundleRelease
./scripts/check_16kb.sh
./scripts/prepare_play_upload.sh
```

The release AAB and APK are R8-minified and resource-shrunk. Install the signed release APK on a device and verify recents, search, outline, selection, printing, and password flows before uploading.

## Account status and track

ReadPDF is being published from an established Google Play developer account.
Direct production rollout is planned. The closed-testing gate for new personal
accounts (12 testers for 14 days) does not apply to this account.

If Play Console unexpectedly blocks production access, use a closed test track
first; otherwise keep the rollout staged so a bad build can be halted quickly.

## Production upload plan

1. Confirm Play App Signing and keep the upload key safe.
2. Create the app in Play Console with package `com.tkleisas.readpdf` if it does not exist.
3. Run `./scripts/prepare_play_upload.sh` after the final release build.
4. Upload `playstore/upload/readpdf-v0.1.4-release.aab` directly to Production.
5. Upload `playstore/upload/readpdf-v0.1.4-mapping.txt` as the deobfuscation file.
6. Complete Data safety, content rating, target audience, ads, and app access forms.
7. Upload the icon, feature graphic, and phone/7-inch/10-inch screenshots.
8. Review the release summary and start with a staged rollout (for example 20%).
9. Monitor Android vitals, crash reports, and user feedback; increase the rollout when stable.

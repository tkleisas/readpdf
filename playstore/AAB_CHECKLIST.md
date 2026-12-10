# Release artifact checklist

- [x] `versionCode` increased monotonically (`4`)
- [x] `versionName` matches the release tag (`0.1.3` / `v0.1.3`)
- [x] R8 minification and resource shrinking enabled
- [x] R8 mapping generated at `app/build/outputs/mapping/release/mapping.txt`
- [x] Release signed with upload key from `~/.volna/keystore.properties`
- [x] 16 KB zip alignment verified
- [x] 16 KB ELF `LOAD` alignment verified for all ABIs
- [x] No `INTERNET` permission
- [x] Android cloud backup and transfer extraction disabled
- [x] Privacy policy published
- [x] Store icon, feature graphic, phone, 7-inch, and 10-inch screenshots generated
- [ ] Play Console account and upload key registered (Console action)
- [ ] Upload AAB directly to production (Console action)
- [ ] Upload the R8 mapping file for crash deobfuscation (Console action)
- [ ] Complete Play Console data-safety and content-rating forms (Console action)
- [ ] Review Android vitals/crash reports during staged rollout (Console action)

## Artifact paths

- APK: `app/build/outputs/apk/release/app-release.apk`
- Build AAB: `app/build/outputs/bundle/release/app-release.aab`
- Play upload AAB: `playstore/upload/readpdf-v0.1.3-release.aab`
- Play upload mapping: `playstore/upload/readpdf-v0.1.3-mapping.txt`
- Checksums: `playstore/SHA256SUMS` for the build outputs and
  `playstore/upload/SHA256SUMS` for the named upload files.

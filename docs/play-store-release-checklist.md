# Google Play production checklist

Checked against the repository on 2026-07-20. Keep secrets, customer receipts, printer PINs, and full Bluetooth addresses out of this file and Git.

## Codex / repository work

- [x] Build with the current AGP/Kotlin/Gradle toolchain after dependency resolution is available.
- [x] Run JVM tests and build the debug APK.
- [x] Build an unsigned release AAB for structural verification.
- [x] Fix the `PropertyEscape` lint error in the machine-specific AAPT2 path.
- [x] Add optional upload-key signing through environment variables; no key or password is committed.
- [ ] Run `test lint assembleDebug bundleRelease` after every release configuration change.
- [ ] Verify the final AAB signature and record its SHA-256 before upload.
- [ ] Upgrade and device-test `targetSdk` 36 before the Google Play deadline on 2026-08-31.

## Release signing

Create or select the Google Play upload key outside the repository, then set these variables only in the release shell or protected CI secret store:

```powershell
$env:LANFLOW_UPLOAD_STORE_FILE='C:\secure\lanflow-upload.jks'
$env:LANFLOW_UPLOAD_STORE_PASSWORD='<secret>'
$env:LANFLOW_UPLOAD_KEY_ALIAS='lanflow-upload'
$env:LANFLOW_UPLOAD_KEY_PASSWORD='<secret>'
```

Build and verify:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat clean test lint bundleRelease --no-daemon
& "$env:JAVA_HOME\bin\jarsigner.exe" -verify -verbose -certs app\build\outputs\bundle\release\app-release.aab
Get-FileHash app\build\outputs\bundle\release\app-release.aab -Algorithm SHA256
```

Expected: Gradle succeeds, `jarsigner` does not report `jar is unsigned`, and the recorded hash matches the uploaded file.

## Owner: device and XP-N160II acceptance

- [ ] Confirm Chrome discovers both 58 × 200 mm and 80 × 200 mm media.
- [ ] Print a sanitized mixed Thai/English/numeric receipt and confirm no missing or clipped glyphs/table borders.
- [ ] Print the longest supported receipt and a multipage receipt.
- [ ] Repeat the same receipt at least 10 times without missing rows/pages or stale previews.
- [ ] Submit a second job while one is active and confirm it is rejected without replacing the active preview.
- [ ] Cancel during preview and during Bluetooth write; confirm no automatic replay.
- [ ] Kill the process while BLOCKED and confirm safe preview recovery.
- [ ] Kill the process while STARTED and confirm the unknown partial output is failed without replay.
- [ ] Test denied Bluetooth/notification permission, disabled Bluetooth, and removed bond.
- [ ] Test disconnect/reconnect, paper-out, and a mid-write failure; confirm resources close and a fresh user print can succeed.
- [ ] Record device model/Android version, app version, printer model/address suffix, media, sanitized fixture ID, iterations, and observed result.

## Owner: Play Console and public material

- [ ] Create/select the Play Console app and enroll in Play App Signing.
- [ ] Supply the upload key through the environment variables above and keep its backup outside Git.
- [ ] Replace every placeholder in `docs/privacy-policy.md`, publish it at a public HTTPS URL, and enter the URL in Play Console.
- [ ] Complete Data safety; repository evidence currently indicates local-only processing and no developer collection/sharing, but the owner must verify the declaration against the distributed build.
- [ ] Complete Ads, App access, Target audience, Content rating, and any required developer-verification declarations.
- [ ] Prepare app icon, feature graphic, phone screenshots, short description, full description, support email, and release notes.
- [ ] If the developer account is a personal account created after 2023-11-13, complete the required closed test before requesting production access.
- [ ] Upload first to Internal testing, inspect Play pre-launch/device compatibility reports, then promote only after all device gates above pass.

## Release decision

Production is a no-go while any of these remain: unsigned AAB, failing lint/tests, unpublished privacy policy or incomplete Play declarations, or incomplete physical/failure-path acceptance.

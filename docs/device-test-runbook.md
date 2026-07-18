# Android and XP-N160II Device Test Runbook

Use only synthetic receipts without customer data. Record the Android version, Connector build,
printer model, media profile, and only the final suffix of the Bluetooth address.

## 1. Build and install

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat test lint assembleDebug assembleDebugAndroidTest --no-daemon

$adb='C:\Users\Do\AppData\Local\Android\Sdk\platform-tools\adb.exe'
& $adb install -r app\build\outputs\apk\debug\app-debug.apk
& $adb install -r app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
```

## 2. Offline instrumentation checks

```powershell
& $adb shell am instrument -w `
  com.lanflow.printconnector.test/com.lanflow.printconnector.LanFlowInstrumentationRunner
```

Expected output includes `PDF renderer and DataStore device checks passed`. The PDF is a synthetic
test-only cache file and is deleted in `finally`; production still never creates an app-owned PDF.

## 3. Print Spooler lifecycle matrix

1. Enable **LanFlow Thermal 58/80mm** in Android print settings.
2. From Chrome, print a sanitized HTML receipt and verify both 58 × 200 mm and 80 × 200 mm media.
3. Confirm `QUEUED → STARTED → BLOCKED`, notification tap, first-page preview, then
   `BLOCKED → STARTED → COMPLETED`.
4. Submit a second job while the first is blocked; it must fail without replacing the preview.
5. Cancel from preview, during Bluetooth connect, and during a long raster write. Each cancellation
   must close promptly and leave no active preview/job.
6. Kill only the app process while BLOCKED; reconnect must restore preview. Repeat while STARTED;
   reconnect must fail the unknown-partial-output job without replaying it.

Useful sanitized diagnostics:

```powershell
& $adb logcat -s LanFlowPrint:I
& $adb shell dumpsys print
```

The app log contains only a hashed job token, state/phase, page index, byte count, and terminal result.
Do not capture PDF bytes, receipt text, full Bluetooth addresses, or pairing PINs.

## 4. Paper and rendering matrix

- Short receipt: cut occurs after content plus the configured 32-dot bottom guard and feed setting,
  not at the full 200 mm page boundary.
- Exact-page fixture: content near the final row is not cropped.
- Blank and multipage fixtures: each page remains ordered and bounded to 256-row raster bands.
- Mixed Thai/English/numeric fixture: glyphs are raster-correct without printer code pages.
- Longest fixture and repeated prints: no missing rows, duplicated pages, OOM, or retained preview.

## 5. Bluetooth and XP-N160II failure matrix

- Bluetooth permission denied and Bluetooth disabled.
- Saved printer removed from bonded devices; no silent fallback is allowed.
- Printer powered off during connect and during a band write; socket close must abort the operation.
- Disconnect/reconnect, paper-out, and mid-write failure.
- Calibrate threshold, printable dots, bottom guard, band height, chunk size, delay, feed, and cut.

Byte-write success is not physical-paper success. Do not mark hardware acceptance complete until the
paper output has been observed and the sanitized evidence has been recorded.

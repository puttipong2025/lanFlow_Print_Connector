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

Expected output includes `Non-seekable PDF pipe, renderer, and DataStore checks passed`. The check
writes a synthetic PDF through `ParcelFileDescriptor.createPipe()`, normalizes it into bounded RAM,
then verifies that `PdfRenderer` can open the seekable proxy descriptor. No PDF file is created.

## 3. Print Spooler lifecycle matrix

Before testing Chrome, open the app settings card and tap **พิมพ์ทดสอบสั้น ๆ**. The output contains plain ASCII (`LANFLOW SPP TEST`, `TEXT OK`), a bordered/striped `GS v 0` raster, and `END`.

- Text and raster visible: Bluetooth SPP and the selected raster mode work; investigate PDF preview, threshold, and rendered ink if Chrome output is blank.
- Text visible but raster missing: select `ปกติ m=48 (compatibility)` and retry. Do not use double-width/height modes as a permanent receipt fix because they can clip full-width pages.
- Only feed/cut with a blank sheet: verify the thermal side of the paper, print-head self-test, and ESC/POS emulation. The connection alone is proven, but neither text nor raster printing is proven.
- The selected mode is stored as non-secret local DataStore configuration and is used by both diagnostic and Chrome auto-print paths.

1. Enable **LanFlow Thermal 58/80mm** in Android print settings.
2. From Chrome, print a sanitized HTML receipt and verify both 58 × 200 mm and 80 × 200 mm media.
3. Confirm `QUEUED → STARTED → BLOCKED`, first-page preparation, then automatic
   `BLOCKED → STARTED → COMPLETED` without tapping a second Bluetooth print button. Notification/preview remains available for observation and cancellation.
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
- Proportional-fit fixture: a PDF whose visible content occupies about 70% of the page is enlarged on both axes up to 1.4× and centered within roughly four dots of each print-head edge; already-full-width content is not shrunk. Confirm separately on 58 mm and 80 mm paper that glyphs are larger without looking stretched, the receipt may be proportionally longer, and no table border or final row is clipped.
- Android Print Spooler still previews the source PDF before Connector rendering. Use the Compose preview or physical paper to validate Connector horizontal fitting; change the sender's print CSS when the system-dialog preview itself must be near-edge.
- Longest fixture and repeated prints: no missing rows, duplicated pages, OOM, or retained preview.

## 5. Bluetooth and XP-N160II failure matrix

- Bluetooth permission denied and Bluetooth disabled.
- Saved printer removed from bonded devices; no silent fallback is allowed.
- Printer powered off during connect and during a band write; socket close must abort the operation.
- Disconnect/reconnect, paper-out, and mid-write failure.
- Calibrate threshold, printable dots, bottom guard, band height, chunk size, delay, feed, and cut.

Byte-write success is not physical-paper success. Do not mark hardware acceptance complete until the
paper output has been observed and the sanitized evidence has been recorded.

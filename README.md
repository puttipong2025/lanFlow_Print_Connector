# LanFlow Print Connector

Native Android virtual printer for Chrome receipts:

`window.print() → Android Print Spooler PDF → Compose preview → one-bit ESC/POS → Bluetooth Classic SPP`

The app registers `LanFlowPrintService`, advertises 58 × 200 mm and 80 × 200 mm media at 203 DPI, and accepts one active job at a time. It does not copy the system-spooled PDF into app storage or fetch receipt data from a server.

## Runtime flow

1. Enable **LanFlow Thermal 58/80mm** in Android print settings.
2. Pair the physical thermal printer in Android Bluetooth settings, then select that bonded device in the app.
3. In Chrome, call `window.print()` and choose the LanFlow printer and media size.
4. The service transitions `QUEUED → STARTED → BLOCKED`, renders the first PDF page through a duplicated descriptor, and posts a preview notification.
5. When the user confirms, it transitions `BLOCKED → STARTED`, sends `ESC @`, trims unused white rows, and streams each page in bounded raster bands over one RFCOMM socket before calling `complete()`.

All terminal paths close descriptors/renderers/socket streams. Non-UI page bitmaps are recycled immediately; the displayed preview is released through StateFlow/Compose ownership and GC so a delayed recycle cannot invalidate a live frame. The Compose UI never owns `PrintJob` or `ParcelFileDescriptor` objects.

Recovery is deliberately conservative: queued/blocked work can return to preview, while a recovered `STARTED` job is failed instead of replayed because some pages may already have reached the physical printer.

## Safety limits

- one in-memory print job; additional jobs fail clearly
- at most 64 PDF pages
- at most 20,000 rendered dots and 12 million ARGB pixels per page
- 384 printable dots for 58 mm and 576 dots for 80 mm
- unknown media IDs fail explicitly instead of silently selecting 80 mm
- default 32-dot bottom guard and 256-row raster bands; hardware calibration still required
- saved bonded printer only; bounded RFCOMM chunks/delay and socket-close cancellation

## Verification

```powershell
.\gradlew.bat test
.\gradlew.bat lint
.\gradlew.bat assembleDebug
.\gradlew.bat assembleDebugAndroidTest
```

See [`docs/device-test-runbook.md`](docs/device-test-runbook.md) for the offline device checks and the Print Spooler/XP-N160II acceptance matrix. Physical verification is still required.

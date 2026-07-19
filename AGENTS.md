# AGENTS.md

## Project

LanFlow Print Connector is a native Android/Kotlin virtual printer. Chrome `window.print()` sends a system-spooled PDF to `LanFlowPrintService`; the app previews it, rasterizes it page by page, and streams one-bit ESC/POS to an Xprinter XP-N160II over Bluetooth Classic RFCOMM/SPP.

## Required context

Before changing code, read:

- `C:\Users\Do\Documents\lanFlow_Print_Connector_vault\40_Brain\LanFlow Print Connector Core Brain.md`
- `C:\Users\Do\Documents\lanFlow_Print_Connector_vault\50_Wiki\LanFlow Print Connector\Architecture.md`
- `C:\Users\Do\Documents\lanFlow_Print_Connector_vault\50_Wiki\LanFlow Print Connector\Virtual Printer Pipeline.md`
- `C:\Users\Do\Documents\lanFlow_Print_Connector_vault\50_Wiki\LanFlow Print Connector\Testing Strategy.md` before changing transport or rendering

## Source map

- Print-service manifest boundary: `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/printservice.xml`
- Print service/discovery: `app/src/main/java/com/lanflow/printconnector/LanFlowPrintService.kt`
- In-memory job/descriptor owner: `app/src/main/java/com/lanflow/printconnector/InMemoryPrintSpooler.kt`
- Non-seekable spool stream normalization: `InMemoryPdfDocument.kt`, `BoundedPdfReader.kt`
- Pure PrintJob admission/recovery/terminal policy: `app/src/main/java/com/lanflow/printconnector/PrintJobStatePolicy.kt`
- PDF/content-fit/ESC-POS: `PdfPageRenderer.kt`, `HorizontalContentFitPolicy.kt`, `BitmapEscPosEncoder.kt`, `EscPosRasterEncoder.kt`
- Compose preview: `MainActivity.kt`
- Bluetooth SPP: `SppPrinterTransport.kt`
- Blocking-resource cancellation: `CancellableResourceOwner.kt`
- Tests: `app/src/test/`
- Offline device checks: `app/src/androidTest/`, `docs/device-test-runbook.md`
- Architecture decision: `docs/adr/0001-android-printservice-virtual-printer.md`

## Repository rules

- Android Print Spooler owns PDF creation; this app must not fetch receipt data or create an app-owned PDF copy.
- Keep only one active in-memory job. Reject additional jobs instead of holding multiple descriptors/bitmaps.
- Keep `PrintJob`/`PrintDocument` calls on the main thread. Compose receives only UI state and bitmaps.
- Fully consume and close the possibly non-seekable spooler descriptor into bounded RAM, then expose fresh seekable proxy descriptors for preview and actual printing.
- Render and encode one PDF page at a time, then recycle its bitmap before opening the next page.
- Detect embedded horizontal PDF margins with the bounded analysis render; apply the resulting scale proportionally to X/Y, cap it at 1.4×, and retain a four-dot guard instead of emitting an oversized raster.
- Render receipt text as application-owned one-bit raster; do not depend on printer Thai code pages.
- Keep renderer/encoder independent from transport. Use one RFCOMM socket per document with bounded writes/delays.
- Trim only trailing white raster with a bounded bottom guard, send `ESC @` once, and stream bounded vertical raster bands.
- Store only non-secret device-local settings in DataStore. Never store PDF/receipt data, credentials, sessions, or pairing PINs.
- Resolve only the saved bonded printer. Never silently select another device.
- Every success/cancel/failure path must close the renderer, descriptor, socket/stream and remove preview bitmap state.
- Keep PDF RAM bounded to 16 MB, zero it on terminal cleanup, and never create an app-owned PDF file.
- Cancel must close the active Bluetooth socket; never recycle a bitmap while Compose may still reference it.
- Never silently replay a recovered `STARTED` job; its physical output is unknown, so fail it and require a fresh user-initiated print.
- Keep print results local and ephemeral; do not add callbacks, outboxes, or print-result APIs.

## Verification

- Unit tests: `.\gradlew.bat test`
- Android lint: `.\gradlew.bat lint`
- Debug APK: `.\gradlew.bat assembleDebug`
- Hardware changes also require XP-N160II mixed Thai/English/numeric, longest-receipt, repeated-print, permission, disconnect, reconnect, and mid-write-failure evidence.

## Memory write-back

After a verified decision, contract change, difficult bug fix, or runbook change, use `$codex-project-memory-write-lanflow-print-connector`. Update the canonical Core Brain and the relevant atomic note; do not write raw payloads, secrets, transient logs, or unverified claims.

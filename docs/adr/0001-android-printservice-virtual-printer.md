# ADR-0001: Android PrintService Virtual Printer

- Status: Accepted
- Date: 2026-07-16

## Context

LanFlow will replace the Web Share JSON handoff with Android's standard print framework:

`Chrome window.print() → Android Print Spooler PDF → LanFlow PrintService → preview → ESC/POS → Bluetooth Classic SPP`

The application must not fetch business data, persist receipt payloads, or create a print-result API. The system-spooled PDF is the print authority.

## Decisions already accepted

1. Register a system-bound `PrintService` protected by `android.permission.BIND_PRINT_SERVICE` and advertise one virtual printer through `PrinterDiscoverySession`.
2. Read the spooled PDF from `PrintJob.getDocument().getData()` on the main thread.
3. Keep the PDF descriptor in a process-local spool coordinator. Compose receives immutable UI state and preview bitmaps, not the live `PrintJob` or owning descriptor.
4. Do not copy the PDF to an application file. Duplicate the descriptor for preview; `PdfRenderer` owns and closes only the duplicate.
5. Use the state transition required by Android:
   - receive: `QUEUED → STARTED → BLOCKED`
   - user confirms: `BLOCKED → STARTED`
   - final page written: `STARTED → COMPLETED`
   - cancellation/failure: terminal `CANCELED` or `FAILED`
6. Render page by page. For each page: open page, allocate bounded bitmap, render, trim only trailing white rows with a configurable guard, convert to one-bit ESC/POS raster bands, write each band in bounded SPP chunks, close page, and recycle the page bitmap.
7. Keep one separate first-page preview bitmap alive only while the preview UI references it. Clear UI/active references and let GC reclaim it; never recycle it on a timing delay while Compose may still draw it.
8. Use one RFCOMM socket for the full document and the Serial Port Profile UUID `00001101-0000-1000-8000-00805F9B34FB`.
9. Close the preview duplicate, print descriptor, open page, `PdfRenderer`, socket, and stream on every success/cancel/failure path.
10. Send `ESC @` once at document start, default to 256-row `GS v 0` bands, and reject unknown media IDs rather than silently selecting a width.
11. Cancellation owns a close path to the active `BluetoothSocket`; closing it aborts blocked connect/write operations.

## Android API constraints

- `PrintJob`, `PrintDocument`, and `PrintService` state APIs must run on the main application thread.
- `PrintJob.block()` is valid for a started job, not a queued job.
- `PdfRenderer` requires a seekable descriptor, renders one open page at a time, and takes ownership of its descriptor.
- Background activity launches are restricted; an automatic Compose Activity launch is not assumed.

## Component boundaries

| Component | Responsibility |
| --- | --- |
| `LanFlowPrintService` | Virtual printer discovery, PrintJob state transitions, cancellation entry point |
| `InMemoryPrintSpooler` | Process-local descriptor/job ownership, serialized commands, StateFlow |
| `PrintJobStatePolicy` | Pure admission, recovery, and terminal-state decisions |
| `PdfPageRenderer` | First-page preview and bounded page bitmap rendering |
| `BitmapEscPosEncoder` | Trailing-white detection, bounded bands, thresholded one-bit rows |
| `SppPrinterTransport` | One socket/document, bounded chunks/delays, socket-close cancellation |
| `MainActivity` / Compose | Preview, media profile, print/cancel actions, error display |

## Locked operating limits

- Advertise 58 × 200 mm and 80 × 200 mm media at 203 DPI. Long receipts paginate in Chrome because Android has no continuous roll-media size.
- Allow one active in-memory job. A second job is failed with a clear message.
- Open Compose preview from a notification tap; never force a background Activity launch.
- Recover queued/blocked work from `getActivePrintJobs()` when the PrintService reconnects after process death. Never auto-replay a recovered `STARTED` job because physical output may already be partial; fail it and require a fresh user-initiated print.
- Initial safety limits: 64 pages, 20,000 rendered dots per page, and 12 million ARGB pixels per page.
- Initial raster defaults: threshold 180, 32-dot bottom guard, and 256-row bands; final values require XP-N160II calibration.

## Sources

- https://developer.android.com/reference/android/printservice/PrintService
- https://developer.android.com/reference/android/printservice/PrintJob
- https://developer.android.com/reference/android/printservice/PrintDocument
- https://developer.android.com/reference/android/graphics/pdf/PdfRenderer
- https://developer.android.com/guide/components/activities/secure-bal

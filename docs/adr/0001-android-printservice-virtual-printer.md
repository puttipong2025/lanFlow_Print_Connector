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
3. Treat `PrintDocument.data` as a readable stream, not as a seekable file. Fully consume and close it once into a bounded process-local RAM buffer because Chrome/Print Spooler may provide a pipe.
4. Do not copy the PDF to an application file. Expose the RAM buffer through `StorageManager.openProxyFileDescriptor()`, which provides a seekable descriptor from API 26; open a fresh proxy descriptor for preview and actual printing.
5. Use the state transition required by Android:
   - receive: `QUEUED → STARTED → BLOCKED`
   - preview ready with a configured printer: automatic `BLOCKED → STARTED`; no second in-app confirmation
   - final page written: `STARTED → COMPLETED`
   - cancellation/failure: terminal `CANCELED` or `FAILED`
6. Render page by page. First render a 96-dot-wide analysis bitmap to locate the outermost visible horizontal content. Scale the PDF media width to 384 dots for 58 mm or 576 dots for 80 mm and, when the PDF embeds large side margins, apply a centered proportional X/Y fit capped at 1.4× with a four-dot horizontal edge guard. Increase the final bitmap height by the same factor so enlarged text and the page bottom are not clipped. Blank or already-full-width pages retain the normal media transform. A null `PdfRenderer` matrix is forbidden because it leaves PDF points unscaled. Then allocate one bounded final bitmap, render, trim only trailing white rows with a configurable guard, convert to one-bit ESC/POS raster bands, write each band in bounded SPP chunks, close page, and recycle the page bitmap.
7. Keep one separate first-page preview bitmap alive only while the preview UI references it. Clear UI/active references and let GC reclaim it; never recycle it on a timing delay while Compose may still draw it.
8. Use one RFCOMM socket for the full document and the Serial Port Profile UUID `00001101-0000-1000-8000-00805F9B34FB`.
9. Close the incoming spool stream, preview/print proxy descriptors, open page, `PdfRenderer`, socket, and stream on every success/cancel/failure path. Zero the RAM PDF buffer during terminal cleanup.
10. Send `ESC @` once at document start, default to 256-row `GS v 0` bands, and reject unknown media IDs rather than silently selecting a width. Store the selected `GS v 0` mode as non-secret device-local configuration and provide a short ASCII+raster diagnostic that does not replace the production raster path.
11. Cancellation owns a close path to the active `BluetoothSocket`; closing it aborts blocked connect/write operations.

## Android API constraints

- `PrintJob`, `PrintDocument`, and `PrintService` state APIs must run on the main application thread.
- `PrintJob.block()` is valid for a started job, not a queued job.
- `PdfRenderer` requires a seekable descriptor, renders one open page at a time, and takes ownership of its descriptor.
- `PrintDocument.getData()` requires the client to fully read and close its descriptor but does not promise seekability. A direct `PdfRenderer(PrintDocument.data)` call is invalid for pipe-backed jobs.
- Background activity launches are restricted; an automatic Compose Activity launch is not assumed.

## Component boundaries

| Component | Responsibility |
| --- | --- |
| `LanFlowPrintService` | Virtual printer discovery, PrintJob state transitions, cancellation entry point |
| `InMemoryPrintSpooler` | Process-local descriptor/job ownership, serialized commands, StateFlow |
| `InMemoryPdfDocument` | Bounded pipe ingestion, RAM ownership, seekable proxy descriptors, zero-on-close |
| `PrintJobStatePolicy` | Pure admission, recovery, and terminal-state decisions |
| `HorizontalContentFitPolicy` | Pure ink-bound detection and bounded near-edge horizontal transform |
| `PdfPageRenderer` | First-page preview and bounded page bitmap rendering |
| `BitmapEscPosEncoder` | Trailing-white detection, bounded bands, thresholded one-bit rows |
| `SppPrinterTransport` | One socket/document, bounded chunks/delays, socket-close cancellation |
| `MainActivity` / Compose | Observable preview, printer/GS v 0 settings, short diagnostic, cancel action, error display |

## Locked operating limits

- Advertise 58 × 200 mm and 80 × 200 mm media at 203 DPI. Long receipts paginate in Chrome because Android has no continuous roll-media size.
- Allow one active in-memory job. A second job is failed with a clear message.
- Keep Compose preview available from a notification tap for observation/cancellation, but auto-print a newly prepared job when a saved printer exists; never force a background Activity launch.
- Recover queued/blocked work from `getActivePrintJobs()` when the PrintService reconnects after process death. Never auto-replay a recovered `STARTED` job because physical output may already be partial; fail it and require a fresh user-initiated print.
- Initial safety limits: 64 pages, 20,000 rendered dots per page, and 12 million ARGB pixels per page.
- PDF source bytes are limited to 16 MB in RAM. Oversized and empty streams fail before preview.
- Initial raster defaults: threshold 180, 32-dot bottom guard, and 256-row bands; final values require XP-N160II calibration.
- Content fitting defaults: analysis threshold 245, four-dot left/right guard, and maximum 1.4× proportional X/Y scale. It can lengthen the physical receipt but does not alter the source PDF retained in Android Print Spooler.

## Sources

- https://developer.android.com/reference/android/printservice/PrintService
- https://developer.android.com/reference/android/printservice/PrintJob
- https://developer.android.com/reference/android/printservice/PrintDocument
- https://developer.android.com/reference/android/graphics/pdf/PdfRenderer
- https://developer.android.com/guide/components/activities/secure-bal

# Virtual Printer Glossary

## Print Spooler

Android system component that receives `window.print()` output, presents printer/media choices, creates the final PDF, and tracks the job state.

## Virtual Printer

The printer advertised by `LanFlowPrintService`. It is a logical destination; the physical XP-N160II connection happens later through Bluetooth SPP.

## Print Job

System-owned lifecycle object exposed to the print service. Its state is changed only on the main thread.

## Print Document

The system-spooled document associated with a print job. `getData()` returns a readable `ParcelFileDescriptor` that the client must close.

## Owning Descriptor

The process-local descriptor retained by `InMemoryPrintSpooler` until the job reaches a terminal state. It is not handed to Compose.

## Preview Descriptor

A duplicated descriptor used by a short-lived `PdfRenderer` to render the first-page preview. Closing it must not close the owning descriptor.

## PDF Page Bitmap

An ARGB bitmap sized to the target printer width while preserving page aspect ratio. Printing uses one page bitmap at a time.

## Printable Width

Horizontal thermal-head dots used for raster output. Initial candidates are 384 dots for 58 mm and 576 dots for 80 mm at approximately 203 DPI; hardware calibration remains authoritative.

## ESC/POS `GS v 0`

Raster command containing width in bytes, height in dots, and one-bit rows. Pixel bit 7 is the left-most pixel of each byte.

## SPP

Bluetooth Classic Serial Port Profile carried over RFCOMM with UUID `00001101-0000-1000-8000-00805F9B34FB`.

## Terminal State

`COMPLETED`, `CANCELED`, or `FAILED`. Reaching a terminal state triggers closure of all descriptors/renderers/streams and removal of receipt data from process memory.


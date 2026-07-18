# Android Connector memory checklist

Read only sections relevant to the verified change.

## Offline handoff and contract

- Record `PrintJobV1` schema version, MIME type, maximum size, required fields, numeric bounds, canonicalization, and checksum behavior.
- Preserve the self-contained snapshot boundary; no API fetch is required before printing.
- Verify `ACTION_SEND`, content URI access, exact MIME filtering, user gesture, and Chrome Android `navigator.canShare({ files })` assumptions.
- Never include sessions, credentials, executable HTML, or raw customer/receipt fixtures in memory.

## Android boundary

- Record min/target/compile SDK, package ID, entry activities, runtime permissions, and relevant lifecycle behavior.
- On Android 12+, require `BLUETOOTH_CONNECT` for bonded-device access and RFCOMM connection.
- Keep paired-printer address/name and non-secret tuning in Preferences DataStore only.
- Document clear failures for missing permission, disabled Bluetooth, removed bond, unavailable stream, invalid job, and connection/write errors.

## Rendering and ESC/POS

- Keep receipt layout independent of transport.
- Render Thai/English/numeric text using a bundled font into bounded one-bit raster bands.
- Record printable dots, margins, font sizes, line spacing, threshold, feed, and cut behavior.
- Do not treat native printer fonts/code pages as receipt-body authority.

## Bluetooth Classic SPP

- Resolve the saved address against bonded devices; never silently choose a replacement.
- Record the physical-printer evidence for SPP UUID/socket option.
- Serialize all writes, bound chunk size, record inter-chunk delay, and close the socket after each job.
- Distinguish bytes-written success from verified physical paper output.

## Verification evidence

- `gradlew.bat test` and relevant Android lint/build results.
- Valid/invalid JSON contract fixture results.
- Mixed Thai/English/numeric raster output.
- Longest supported Rubber Bill and repeated-print results.
- Permission denial, Bluetooth disabled, unpaired device, chooser cancellation, reconnect, paper-out, and mid-write failure.
- Exact device model, Android version, app version, SPP option, chunk settings, and date for hardware evidence.

If hardware or build verification is incomplete, keep the note `draft` and name the missing gate.


# LanFlow Virtual Printer — Privacy Policy Draft

Last updated: 2026-07-20

> Replace the contact and public URL placeholders before publishing. This draft must be reviewed by the app owner against the exact Play-distributed build.

## Summary

LanFlow Virtual Printer is an Android virtual printer that receives a PDF from the Android Print Spooler, previews it, converts each page into a one-bit raster, and sends it to a user-selected bonded Bluetooth printer.

The current application does not include advertising, analytics, crash-reporting, account, cloud-sync, or business-data APIs. Printing is processed locally on the Android device.

## Data processed on the device

- The PDF supplied by Android Print Spooler is held temporarily in bounded memory only while the print job is active.
- Page previews and raster data are generated locally and are released when the job completes, is canceled, or fails.
- The app stores non-secret device settings, such as the selected bonded printer and print tuning, in Android Preferences DataStore.

The app does not intentionally persist receipt/PDF contents, customer data, pairing PINs, credentials, or sessions. It does not create an application-owned PDF file.

## Data collection and sharing

The current application does not transmit print content or stored settings to the developer or third parties. It does not sell or share personal data.

Bluetooth communication sends print raster bytes directly from the Android device to the printer selected by the user. Android and the printer operate under their respective device/vendor terms.

## Permissions

- Nearby devices/Bluetooth: discover the saved bonded printer and open the Bluetooth Classic print connection.
- Notifications: show print-preview/job status and allow the user to open the preview.

## Retention and deletion

Print content is ephemeral and removed from application memory during terminal job cleanup. Device-local settings remain until the user changes them, clears app storage, or uninstalls the app.

## Security

The app bounds in-memory PDF size, processes one active job and one page at a time, and closes print descriptors, renderers, streams, and Bluetooth sockets on completion, cancellation, or failure.

## Contact

App owner: LanFlow

Privacy contact: `<replace-with-support-email>`

Public policy URL: `<replace-with-public-https-url>`

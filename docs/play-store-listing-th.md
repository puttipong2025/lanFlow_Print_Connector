# Google Play listing draft — Thai

Review the claims against the final signed build before publishing.

## App identity

- App name: `LanFlow Virtual Printer`
- Package: `com.lanflow.printconnector`
- Suggested category: Tools
- Ads: No
- Account/login required: No

## Short description

พิมพ์ PDF จากระบบพิมพ์ Android ไปยังเครื่องพิมพ์ LanFlow ผ่าน Bluetooth

## Full description

LanFlow Virtual Printer เป็นตัวเชื่อมต่อการพิมพ์สำหรับอุปกรณ์ Android และเครื่องพิมพ์ความร้อนที่ตั้งค่าไว้กับระบบ LanFlow

เมื่อเลือก “LanFlow Thermal 58/80mm” จากหน้าต่างพิมพ์ของ Android แอปจะรับเอกสาร PDF จาก Android Print Spooler แสดงตัวอย่าง และแปลงแต่ละหน้าเป็นภาพขาวดำสำหรับส่งไปยังเครื่องพิมพ์ Bluetooth ที่ผู้ใช้เลือกไว้

คุณสมบัติหลัก:

- ใช้งานผ่านระบบพิมพ์มาตรฐานของ Android
- รองรับโปรไฟล์กระดาษ 58 มม. และ 80 มม.
- แสดงตัวอย่างก่อนและระหว่างการประมวลผลงานพิมพ์
- รองรับข้อความภาษาไทย อังกฤษ และตัวเลขผ่านการพิมพ์แบบภาพ raster
- จดจำเฉพาะเครื่องพิมพ์ Bluetooth ที่จับคู่และผู้ใช้เลือกไว้
- ประมวลผลเอกสารภายในอุปกรณ์โดยไม่สร้างสำเนา PDF ถาวรของแอป

แอปนี้ออกแบบมาเพื่อใช้งานร่วมกับระบบและเครื่องพิมพ์ที่รองรับของ LanFlow การทำงานจริงขึ้นอยู่กับรุ่นเครื่องพิมพ์ การจับคู่ Bluetooth การตั้งค่ากระดาษ และสิทธิ์ของอุปกรณ์ Android

## First release notes

LanFlow Virtual Printer รุ่นแรก:

- เพิ่ม Android PrintService สำหรับงานพิมพ์จาก Chrome และแอปที่รองรับ
- เพิ่มตัวอย่าง PDF และการพิมพ์ raster ผ่าน Bluetooth Classic
- รองรับโปรไฟล์ 58/80 มม. และการเลือกเครื่องพิมพ์ที่จับคู่ไว้
- เพิ่มการยกเลิกงาน การจำกัดทรัพยากร และการจัดการ recovery อย่างปลอดภัย

## Suggested Play Console answers — owner must confirm

- App access: All functionality is available without an account; physical printing requires a supported bonded printer.
- Ads: No ads.
- Data safety: Repository evidence indicates no developer collection or sharing; PDF/settings are processed locally. Reconfirm against the final distributed artifact.
- Target audience: Business utility, not designed for children. Select exact age groups according to the owner's distribution/legal decision.
- Content rating: Complete the IARC questionnaire as a utility app with no user-generated, violent, sexual, gambling, or controlled-substance content.

## Screenshot plan

1. Home screen showing Bluetooth/permission readiness without exposing a full device address.
2. Bonded-printer selection screen with any device identifiers sanitized.
3. Android print dialog showing LanFlow 58/80 mm media.
4. Compose receipt preview using synthetic data only.
5. Printing/progress state and cancel control.

Never use real receipts, customer names, phone numbers, order IDs, credentials, full Bluetooth addresses, or pairing PINs in store media.

# Delhi Paratha Mini Print — Android Studio source (v0.1 test build)

A first Android source project aimed at the Bluetooth mini thermal printer shown in the user's screenshot (`SC03h-DFBE`, iPrint-style SC03h family).

## What this first version is for
- Scan for an SC03h BLE printer and connect.
- Select an image manually from Android files/gallery.
- Convert the image to 384-dot-wide monochrome rows and send a basic SC03h-style print stream.

## Important status
This is **source code, not a compiled/installable APK**. It has not been compiled in this environment or tested against the physical printer. The SC03h protocol implementation is based on a public protocol guide and should be treated as a hardware test prototype. Before restaurant use, test a short low-height image and validate the print quality, packet pacing, BLE notification subscription, and exact model/protocol compatibility. Current image conversion uses a simple threshold rather than photo dithering.

## Build
1. Install Android Studio (recent stable version).
2. Open this folder as a project.
3. Allow Gradle sync (Android Gradle Plugin 8.7.3 / Kotlin 2.0.21; JDK 17+ recommended).
4. Connect your Android phone by USB, enable developer options/USB debugging, and press Run.
5. On the phone, allow Bluetooth permissions. Power on the printer and tap **Find / Connect Printer**.
6. Select a small photo and test print.

## Next phase
After a successful real-printer test, add photo-booth/cloud queue integration (Cloudflare Worker/WebSocket or polling), secure pairing/authorization, automatic job retrieval, duplicate prevention, and background service behavior. WhatsApp-triggered auto-print requires an approved WhatsApp integration and should not be assumed to work by itself.

# EatSoon

An offline-first, Apple/iPhone-styled kitchen inventory and expiry reminder app built natively for Android.

## Key Features

- **Color-Coded Expiry Buckets:** Automatic month-level grouping (`Expired`, `This Month`, `Next Month`, `Safe / Later`) with an Apple Reminders–inspired design.
- **One-Tap Consumed & Swipe to Archive:** Decrements quantity by `1` on multi-packs (or `Consume All`), includes a 5-second Undo pill, and keeps a lightweight **History** list for quick re-adding.
- **Quick Entry:** `Save & Add Another` flow with normalized local product autocomplete sorted by frequency, optional storage tags (`Fridge`, `Pantry`, `Freezer`), and a `- / +` quantity counter.
- **Dual-Mode Expiry Date Input:** Switch inline between fast numeric `MM/YY` keyboard entry and a Cupertino-style `Month / Year` scroll wheel picker (last-used mode remembered).
- **On-Device Camera OCR:** CameraX + bundled Google ML Kit text recognition to scan `EXP` / `BB` dates directly off packets offline.
- **Smart Digest Notifications:** Single bundled weekly digest (default **Sunday 10:00 AM**) plus optional mid-week same-month escalation (default **Wednesday 10:00 AM**), both customizable in Settings.
- **Local JSON Backup:** Export and import (`Merge` or `Replace`) via Android Storage Access Framework — zero cloud accounts, zero `INTERNET` permission.

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, custom iOS-inspired design tokens, bundled `Inter` font
- **Data:** Room (SQLite), Jetpack DataStore (Preferences), `kotlinx.serialization`
- **Camera & OCR:** CameraX + bundled Google ML Kit Text Recognition
- **Scheduling:** WorkManager + `NotificationCompat`
- **SDK:** `minSdk 26` · `targetSdk 35`

## Specification

See [docs/SPEC.md](docs/SPEC.md) for the complete product & technical specification, data model, OCR parsing rules, notification logic, and visual design system.

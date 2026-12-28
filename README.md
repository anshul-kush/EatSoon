# PantryPing

A simple, clean, Apple-inspired Android app that tracks your kitchen pantry (and other household supplies) and sends calm, bundled reminders before things expire.

Everything lives locally on your phone — **no account, no login, no cloud sync.**

---

## The Problem It Solves

In most kitchens, we never really know what's about to expire until we open a cupboard, check packets one by one, or find something already past its date. Food gets wasted, duplicates get bought, and money slips away quietly.

**PantryPing** fixes that with zero effort:
- Log items once (in seconds after a grocery trip) — even ones that only print `MFG + 36 months`.
- See what needs attention at a glance (**Expired**, **This Month**, **Next Month**, **Safe**).
- Get calm, bundled alerts before things expire (daily at **8:00 AM** for anything due within **2 weeks**, plus weekly digests) so you use what you already bought instead of throwing it out.
- Track optional prices and unique item keys so you know which packet to finish first — and what it cost.

---

## Features at a Glance

### 1. Color-Coded Expiry Dashboard
Items are automatically sorted into four clear buckets based on their expiry month:
- **Expired (Red)** — past the expiry month; review or discard.
- **This Month (Orange)** — expires this month; cook or use soon.
- **Next Month (Yellow)** — matches your weekly reminder list.
- **Safe (Green)** — two or more months away.

Switch between the Apple Reminders–style **2×2 Grid** or a compact **Segmented Bar** in **Settings → Dashboard Header**.

---

### 2. Fast Adding & Editing
- **Save & Add Another** — log 10–15 grocery items back-to-back without closing the form.
- **Smart Autocomplete** — remembers product names you've added before (normalized so `Soybean` and `soybean` don't duplicate) and sorts your most-used items first.
- **Multiple Batches** — add two packets of the same product with different expiry dates or keys.
- **Quantity Stepper & Optional Price** — compact `− / +` counter for identical packs, plus an optional price field (formatted with your device's currency symbol, shown in Pantry & History).
- **Optional Notes** — jot down hints like *"Opened"*, brand, or pack size.

---

### 3. Unique Editable Item Keys
- Every item automatically gets a short, readable key (e.g., `#SOY-01`, `#SOY-02`, `#OAT-01`) so two packets of the same product are always easy to tell apart.
- Edit any key to store a **batch number**, **shop code**, or custom reference (duplicates are blocked automatically).
- Search right from the Pantry dashboard by **product name**, **`#key`**, or **note**.

---

### 4. Flexible Date Entry (No Mental Math)
- **Expiry Date (`DD/MM/YY` or Picker)** — toggle inline between fast numeric keyboard entry (`301226` → `30/12/26`) and a Cupertino-style **Day / Month / Year** scroll wheel, with quick pills (**`Today`**, **`Tomorrow`**, **`+7 days`**, **`+14 days`**). Remembers whichever input mode you used last.
- **MFG + Shelf Life** — for items like razor blades, cosmetics, or medicine that only list a manufacturing date (e.g. `01/27`) and *"Best before 36 months"*, pick a preset (`6m`, `12m`, `18m`, `24m`, `36m`, `60m`) or type custom months. PantryPing calculates `01/01/30` automatically.
- **Optional Camera Date Scan (OCR)** — off by default for a minimal form. Enable **Settings → Camera Date Scanner** to scan `EXP` / `BB` stamps on-device using Google ML Kit (prioritizes expiry dates over `MFG` / `PKD`).

---

### 5. One-Tap Consume, Swipe Confirmation & History
- **Tap the circle checkbox** for instant one-tap consume (`-1` if quantity > 1; archives when it hits `0`).
- **Swipe an item** to trigger a **Mark as Consumed? (Yes / No)** confirmation dialog — no accidental archives.
- **5-second Undo pill** pops up after consuming so you can recover immediately.
- **Consume All & Archive** is available inside the Edit sheet for multi-packs.
- **History Tab** keeps consumed items so you can tap **Add Again** after your next grocery trip.

---

### 6. Custom Storage Sections
- Starts with **Fridge**, **Pantry**, and **Freezer**.
- Add your own sections under **Settings → Storage Sections** — e.g., **Toiletries**, **Medicine**, or **Cleaning** — or reset to defaults anytime.
- Deleting a section hides its filter pill and safely sets existing items (and autocomplete defaults) to **`None`**.

---

### 7. Calm, Bundled Reminders
- **Daily 2-Week Alert** — one morning summary notification (default **8:00 AM**) whenever any active item expires within the next **14 days** (silent when empty).
- **Weekly Digest** — one summary notification (default **Sunday at 10:00 AM**) listing items expiring next month.
- **Same-Month Escalation** — optional second weekly reminder (default **Wednesday at 10:00 AM**) for items expiring this month until you mark them consumed.
- Customize days and times in **Settings**, or turn any toggle off. Automatically reschedules after phone restarts or timezone changes.

---

### 8. Local Appearance, Backup & In-App Updates
- **Light, Dark & System Mode** — follows your phone's theme by default, or force **Light** / true-black **Dark** mode in **Settings → Appearance**.
- **JSON Backup & Restore** — export a portable `.json` backup file (`pantryping_backup_YYYY-MM-DD.json`) to save on Google Drive, local storage, or send to a new phone. Import in **Merge** or **Replace** mode.
- **In-App Updates from GitHub** — tap **Settings → Check for Updates** to download the latest APK release and install in-place while preserving all saved items, keys, and settings.

---

## Install on Android

1. Download the latest **`PantryPing-v*.apk`** from [Releases](https://github.com/anshul-kush/EatSoon/releases/latest).
2. Open the downloaded APK on your Android phone (Android 8.0 / API 26 or newer).
3. If prompted, allow installs from your browser/file manager. *(If Google Play Protect flags the debug-signed sideload APK, tap **More details → Install anyway**.)*
4. For future updates, just open **Settings → Check for Updates** inside the app.

---

## Privacy

- Zero accounts, zero ads, zero analytics, zero cloud storage.
- Pantry data, history, and settings stay strictly on your device.
- Camera OCR runs **100% on-device** using bundled Google ML Kit (and is disabled by default).
- Network access is only used when you manually tap **Check for Updates**.

---

## Built With

- **Kotlin** & **Jetpack Compose** (custom Apple / iOS–inspired design system)
- **Room (SQLite)** with safe versioned migrations
- **Jetpack DataStore** (preferences & custom storage sections)
- **WorkManager** (weekly digest & mid-week escalation reminders)
- **CameraX** & bundled **Google ML Kit Text Recognition**
- **`kotlinx.serialization`** & Android Storage Access Framework (JSON backup)

For technical design details, see [docs/SPEC.md](docs/SPEC.md).

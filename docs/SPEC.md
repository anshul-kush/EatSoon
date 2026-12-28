# EatSoon — Product & Technical Specification

> **App Name:** EatSoon (`com.eatsoon.app`)  
> **Repository:** https://github.com/anshul-kush/EatSoon.git  
> **Status:** v1.1 — Decisions & Design System Locked (ready for scaffolding & implementation)  
> **Platform:** Native Android (`Kotlin` · `Jetpack Compose` · `Room` · `ML Kit` · `WorkManager`)  
> **Design Language:** Apple / iPhone (iOS Human Interface Guidelines aesthetic, custom-built in Jetpack Compose)  
> **Approach:** Offline-first, zero-account, privacy-respecting local pantry tracker built for fast grocery logging and calm, actionable expiry reminders.

---

## 1. Core Principles

1. **Speed after groceries:** Adding 10–15 items back-to-back should take under 60–90 seconds.
2. **Zero-spam reminders:** One bundled digest notification instead of per-item alert noise.
3. **Always up to date:** Archiving a cooked item is a single tap or swipe so finished food never triggers stale reminders.
4. **Offline-first & portable:** All data lives locally on-device with no sign-up required, backed by human-readable JSON export/import.
5. **Month-level precision:** Pantry expiry tracking operates at `YYYY-MM` granularity, eliminating tedious day-of-month entry and simplifying sorting and rollover logic.

---

## 2. Core Feature Specifications

### 2.1 Color-Coded Dashboard Tabs

Active (non-archived) items are automatically grouped into four tabs using month-index math relative to the device's current local year and month.

| Tab | Color | Condition (`delta = item_index - current_index`) | Icon / Accessibility Cue | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| **Expired** | Red | `delta < 0` | Alert triangle + badge count | Immediate attention: discard or inspect |
| **This Month** | Orange | `delta == 0` | Flame / clock + badge count | Escalated priority; cook soon |
| **Next Month** | Yellow | `delta == 1` | Calendar + badge count | Matches the weekly reminder digest |
| **Safe / Later** | Green | `delta >= 2` | Check shield + badge count | Good for now; sorted soonest-first |

**Additional Dashboard Rules:**
- **Default Landing Tab:** Open to **This Month** when it has items (with a subtle alert pill at the top if **Expired** items exist), otherwise **Next Month**, then **Safe / Later**.
- **Pinned Escalation:** When a month begins (e.g., Jan 2027 → Feb 2027), `02/27` items automatically move into **This Month** and appear right at the top of the app summary strip / default view until marked consumed.
- **Sorting inside each tab:** Soonest expiry first (`expiry_year ASC, expiry_month ASC`), then item name (`A–Z`).
- **Storage Filter Chips (Compact):** Optional horizontal filter row (`All`, `Fridge`, `Pantry`, `Freezer`) above the list to quickly scan a single location without clutter.
- **Empty States:** Clear, friendly message per tab (e.g., *"Nothing expiring this month — you're all set."*).
- **Accessibility:** Never rely on color alone; pair each tab and card badge with an icon, text label, and item count badge.

---

### 2.2 One-Tap "Consumed" & Swipe to Archive

Each inventory card represents one active batch (a product + expiry month + optional storage location + quantity).

- **Primary Actions:**
  - **Swipe Right (or One-Tap Check Button):** Mark consumed / archive immediately.
  - **Swipe Left (Optional):** Secondary actions — `Edit`, `Discard / Wasted` (if you want optional waste tracking later), or `Delete`.
- **Quantity Handling (`quantity > 1`) — Confirmed:**
  - Tapping/swiping **"Consumed (-1)"** decrements quantity if `quantity > 1`, and archives the row once it reaches `0`.
  - Provide a **`"Consume All"`** action in the card overflow menu and edit sheet to archive the entire batch in one tap.
- **Undo Safety Net:** Show a 5-second Snackbar (*"Soybeans marked consumed · UNDO"*) to recover accidental taps/swipes instantly (restoring previous quantity or unarchiving).
- **Effect on Notifications:** Archived items are immediately excluded from all dashboard counts and future reminder digests.
- **History / Re-add — Confirmed:** Archived items remain in the database with `status = 'consumed'` and `archived_at` timestamp, surfaced in a lightweight **History** screen with a one-tap **"Add Again"** button (pre-fills the Add sheet with the product name & last storage tag, focusing directly on the Expiry Date field).

---

### 2.3 Quick Add / Edit Flow ("Save & Add Another")

Designed as a streamlined modal/sheet or dedicated screen for rapid post-grocery entry.

- **Fields:**
  1. **Product Name** *(Required)* — triggers autocomplete from local catalog.
  2. **Expiry Date** *(Required)* — dual-mode input (Keyboard `MM/YY` or Visual Picker `Month/Year`) + **Scan Date** camera icon button.
  3. **Storage Tag** *(Optional)* — single-tap chips: `Fridge`, `Pantry`, `Freezer` (or unselected / `None`).
  4. **Quantity** *(Optional, default `1`)* — compact `-` / `+` stepper for identical packs sharing the same expiry month.
  5. **Notes** *(Optional, collapsed or subtle single line)* — e.g., *"Opened"*, *"Half pack"*, brand name.
- **Action Buttons:**
  - **`Save`** — inserts entry, closes form, shows brief confirmation toast.
  - **`Save & Add Another`** — validates & inserts entry, clears Product Name + Expiry Date + Notes, resets Quantity to `1`, optionally **retains last-used Storage Tag** (handy when putting away 6 freezer items in a row), and auto-focuses the Product Name field.
- **Duplicate Batch Support:** Saving `Soybeans` with `05/27` while `Soybeans` (`02/27`) is already active creates a **separate row**. Both remain independently trackable and archivable. *(Optional enhancement: if the exact same product + expiry month + storage tag already exists, offer a gentle prompt to bump its quantity instead of creating an identical duplicate.)*

---

### 2.4 Local Product Catalog & Smart Autocomplete

Prevents duplicate names caused by casing, spacing, or minor variations.

- **Normalization Key (`normalized_name`):**
  ```text
  trim -> lowercase -> collapse internal whitespace -> strip leading/trailing punctuation
  ```
  - Example: `"  Soyabean "`, `"soyabean"`, `"SOYABEAN"` all map to `normalized_name = "soyabean"`.
  - Display name preserves the user's preferred casing (`display_name = "Soyabean"` or latest edited casing).
  - *Optional synonym/fuzzy assist (v1.1):* Light edit-distance or singular/plural match warning (e.g., flag `"Soybean"` when `"Soybeans"` already exists) without blocking the user.
- **Autocomplete Behavior:**
  - Triggers after **1–2 characters** (recommend showing suggestions at 1 character once the catalog has entries, or 2 characters if catalog is very large).
  - Matches both **prefix** (`"soy"` → `Soybeans`) and **substring** (`"bean"` → `Soybeans`, `Black Beans`), ranking prefix matches higher.
  - **Sort order:** `prefix_match DESC, usage_count DESC, last_used_at DESC, display_name ASC`.
  - Tapping a suggestion fills the Product Name (and optionally pre-selects its last-used Storage Tag if the user hasn't picked one yet).
- **Catalog Maintenance:**
  - Every `Save` increments `usage_count` and updates `last_used_at` in `products`.
  - Users can rename or delete unused catalog suggestions from Settings → Manage Product Catalog.

---

### 2.5 Dual-Mode Expiry Date Input

| Mode | Display Example | Interaction | Validation |
| :--- | :--- | :--- | :--- |
| **Option A: Fast Keyboard** | `01/28` | Numeric keypad only; auto-inserts `/` after 2 digits (`0128` → `01/28`). Backspace cleanly deletes past the slash. | `MM` strictly `01–12`; `YY` parsed as `2000 + YY`. Live inline error for invalid month (e.g., `13`) or malformed input. |
| **Option B: Visual Picker** | `January/28` | Two-column scroll wheel or dropdown: Month (`January–December`) and Year (dynamic: `current_year` to `current_year + 10`, e.g., `2026–2036`, or allowing past year if explicitly logging expired stock). | Always yields a valid month and year. |

- **Toggle Control:** Compact icon button **inside the trailing edge of the date field** (e.g., keyboard icon / calendar-dial icon) switches modes immediately, preserving any already-entered valid date across modes.
- **Persistence:** Remember the user's last-used input mode in local preferences (`settings.expiry_input_mode`).
- **Internal Storage Normalization:**
  - Regardless of UI mode, store strictly as:
    - `expiry_year` (`INTEGER`, e.g., `2028`)
    - `expiry_month` (`INTEGER`, `1–12`, e.g., `1`)
  - Optionally expose/serialize `YYYY-MM` (e.g., `"2028-01"`) in JSON exports and sorting views.
- **Past-Date Safeguard:** If the entered date is earlier than the current month, allow saving (some users catalog already-expired items to clear out) with a subtle inline amber hint: *"This date is in the past — will appear under Expired."*

---

### 2.6 Camera Date Scan (On-Device OCR)

Uses **Google ML Kit Text Recognition** (fully on-device, zero network calls, zero cost).

- **Flow:**
  1. User taps the **Scan** icon next to the Expiry Date field (or directly from the Add screen).
  2. Live camera preview opens with a compact horizontal targeting reticle (guiding the user to frame the `EXP 02/27` stamp).
  3. Include a **Flash/Torch toggle** (crucial for shiny foil pouches and dimly lit pantries).
  4. On-device OCR runs on live frames (throttled, e.g., every 300–500 ms) or on a tapped snapshot.
  5. Candidate parser extracts and scores date matches.
  6. **Confirmation state:** Display detected candidates as tappable chips (e.g., **`02/27 (EXP)`**, `08/26 (MFG)`). Selecting one populates the Expiry Date field immediately and returns to the form. **Never auto-save** without user review.
- **Parsing Rules (Priority-Ranked):**
  - Look for keywords near the date:
    - **Boost score:** `EXP`, `EXP.`, `EXPIRY`, `BB`, `BBE`, `BEST BEFORE`, `USE BY`, `UB`, `E:`
    - **Penalize / deprioritize:** `MFG`, `MFD`, `PKD`, `PACKED`, `PROD`, `PRD`, `DOM` (avoids accidentally capturing manufacturing date!)
  - Supported date formats:
    - Numeric `MM/YY`, `MM-YY`, `MM.YY`, `MM YY` (e.g., `02/27`)
    - Numeric `MM/YYYY`, `MM-YYYY` (e.g., `02/2027`)
    - Day + Month + Year `DD/MM/YY(YY)` (discard day, store `MM/YYYY` — careful with `MM/DD` ambiguity when both ≤ 12; prefer `DD/MM` based on device locale or let user confirm)
    - Year-first `YYYY/MM`, `YYYY-MM`, `YYYY-MM-DD` (e.g., `2027-02`)
    - Named month `FEB 27`, `FEB 2027`, `FEBRUARY 2027`, `02 FEB 2027`
  - Sanity bounds: Filter out invalid months (`< 1` or `> 12`) and implausible years (e.g., `< current_year - 2` or `> current_year + 15`).
- **Fallback:** Always keep a single-tap *"Type manually"* exit if lighting or smudged ink prevents reading.

---

### 2.7 Expiry Analysis & Weekly Digest Reminder Engine

#### Date Math (Zero Rollover Bugs)

Convert every year/month pair to a linear month index:

```text
month_index(year, month) = year * 12 + (month - 1)
delta = month_index(item.expiry_year, item.expiry_month) - month_index(today.year, today.month)
```

| `delta` | Dashboard Bucket | Notification Trigger |
| :---: | :--- | :--- |
| `< 0` | Expired (Red) | Optional summary line if unarchived expired items exist |
| `0` | Expiring This Month (Orange) | **Same-Month Escalation** (up to 2x/week until consumed) |
| `1` | Expiring Next Month (Yellow) | **Weekly Digest** (1x/week during preceding month) |
| `>= 2` | Safe / Later (Green) | Silent |

**Rollover Verification:**
- Today = `Dec 2026` (`24323`):
  - Item `01/27` (`24324`) → `delta = 1` → **Next Month** (automatically handles Dec → Jan rollover!).
  - Item `02/27` (`24325`) → `delta = 2` → **Safe / Later**.
- Today = `Jan 2027` (`24324`):
  - Item `02/27` (`24325`) → `delta = 1` → **Next Month** → triggers on all 4 weekly Sunday check-ins in Jan 2027.
- Today = `Feb 2027` (`24325`):
  - Item `02/27` (`24325`) → `delta = 0` → **This Month** → escalates to top of dashboard & triggers Same-Month reminders until marked consumed.

#### Scheduling & Digest Format

- **Default Schedule — Confirmed:**
  - **Weekly Digest:** Every **Sunday at 10:00 AM** local time (day & time customizable in Settings). Includes **Next Month** (`delta == 1`), plus **This Month** (`delta == 0`) combined into the same notification if escalation is enabled.
  - **Same-Month Escalation (ON by default, toggleable):** Every **Wednesday at 10:00 AM** local time (day & time customizable in Settings) for **This Month** (`delta == 0`) items only.
  - Never fires duplicate alerts on the same morning; if a user sets both days to the same day, they merge automatically into one combined digest.
- **Zero-Item Rule:** If no active items match the trigger condition, do not fire any notification.
- **Digest Copy Format:**
  - Single bucket (Next Month):
    - Title: `3 items expire in Feb '27`
    - Body: `Soybeans, Oats, Pasta` *(cap list at ~5 names, then `+ 2 more`)*
  - Combined Sunday digest (This Month + Next Month):
    - Title: `Pantry check: 1 this month · 3 next month`
    - Body: `This month: Milk · Next month: Soybeans, Oats, Pasta`
  - Mid-week escalation (This Month only):
    - Title: `1 item expires this month (Feb '27)`
    - Body: `Soybeans — mark consumed once used`
- **Tap Action:** Opens app directly to the **This Month** tab (if any `delta == 0` items exist) or **Next Month** tab.
- **Android Reliability Implementation:**
  - Schedule via **`WorkManager`** (`OneTimeWorkRequest` chained to the exact next occurrence of Sunday / Wednesday at the user's configured local time, recalculated inside the worker after each run to prevent clock/DST drift).
  - Reschedule cleanly on `ACTION_BOOT_COMPLETED`, `ACTION_TIMEZONE_CHANGED`, `ACTION_TIME_CHANGED`, `ACTION_MY_PACKAGE_REPLACED`, and whenever notification settings change.
  - Handle Android 13+ `POST_NOTIFICATIONS` runtime permission gracefully (show a short pre-prompt explaining why reminders matter; the rest of the app works fully if denied).

---

### 2.8 Local Backup / Export & Import (JSON)

- **Export:**
  - Serializes full database (products catalog, active + archived inventory items, user settings) into a versioned JSON file, e.g., `eatsoon_backup_2026-12-28.json`.
  - Opens the native OS **Share Sheet / Save to Files** so users can save to Drive, iCloud, local storage, or send to a new phone.
- **Import:**
  - Opens native OS file picker (`.json`).
  - Validates `schema_version` and required fields before mutating any existing data (atomic transaction: either whole import succeeds or database stays untouched).
  - Prompts user with **two modes**:
    1. **Merge** *(Recommended default)* — keeps existing items, skips exact duplicate IDs, merges product catalog by `normalized_name` (keeping higher `usage_count`), refreshes notifications.
    2. **Replace** — confirms with a warning dialog, wipes local data, restores exact snapshot, refreshes notifications.
- **Example JSON Format:**
  ```json
  {
    "schema_version": 1,
    "exported_at": "2026-12-28T09:00:00Z",
    "app_version": "1.0.0",
    "settings": {
      "expiry_input_mode": "keyboard",
      "weekly_digest_day": 7,
      "weekly_digest_hour": 10,
      "weekly_digest_minute": 0,
      "same_month_escalation_enabled": true,
      "escalation_second_day": 3
    },
    "products": [
      {
        "id": "p_01",
        "display_name": "Soybeans",
        "normalized_name": "soybeans",
        "usage_count": 4,
        "default_storage": "pantry",
        "last_used_at": "2026-12-28T08:45:00Z"
      }
    ],
    "items": [
      {
        "id": "i_01",
        "product_id": "p_01",
        "expiry_year": 2027,
        "expiry_month": 2,
        "quantity": 1,
        "storage_tag": "pantry",
        "notes": "",
        "status": "active",
        "created_at": "2026-12-28T08:45:00Z",
        "archived_at": null
      }
    ]
  }
  ```

---

## 3. Visual Design System — Apple / iPhone Aesthetic (on Android)

The app runs exclusively on Android, but the UI is crafted to feel unmistakably **iOS / Apple-like** (inspired by **Apple Reminders, Apple Health, and iOS Settings**) rather than default Material You.

> **Important:** Disable Android Dynamic Color (wallpaper theming) and heavy Material ink ripples so the app maintains a crisp, consistent Apple palette and tactile feel. Keep native Android `enableEdgeToEdge()` insets and system Back gesture support so navigation still feels effortless on Android hardware.

### 3.1 Color Palette (iOS System Tokens)

| Token | Light Mode | Dark Mode | Usage |
| :--- | :--- | :--- | :--- |
| **Grouped Canvas** | `#F2F2F7` | `#000000` | Main background behind inset-grouped cards |
| **Elevated Card** | `#FFFFFF` | `#1C1C1E` | List cards, grouped settings sections, modal sheets |
| **Input / Pill Fill** | `#767680` @ 12% | `#767680` @ 24% | Segmented control tracks, search bar, chips |
| **Hairline Divider** | `#3C3C43` @ 16% | `#545458` @ 45% | `0.5.dp` inset separators inside grouped cards |
| **Primary Label** | `#000000` | `#FFFFFF` | Titles, product names |
| **Secondary Label** | `#3C3C43` @ 60% | `#EBEBF5` @ 60% | Metadata, storage labels, section headers |
| **Interactive Tint** | `#007AFF` | `#0A84FF` | Buttons, active links, focused fields |
| **Expired (Red)** | `#FF3B30` | `#FF453A` | Expired tab, badge, warning pill |
| **This Month (Orange)** | `#FF9500` | `#FF9F0A` | This Month tab, escalation indicator |
| **Next Month (Yellow)** | `#FFCC00` *(text `#8A6800`)* | `#FFD60A` | Next Month tab, soft tinted pill |
| **Safe / Later (Green)** | `#34C759` | `#30D158` | Safe tab, completed circle, switches |

- Status badges use **soft tinted capsules** (~12–15% alpha background with full-saturation icon/label; darkened `#8A6800` text for Yellow in light mode to maintain WCAG readability).

### 3.2 Typography & Layout Hierarchy

- **Font Family:** Bundle **Inter** locally (clean SF Pro aesthetic on Android without licensing issues) or fall back to crisp system sans.
- **Large Collapsing Title:** `34.sp` Bold (`-0.4.sp` letter spacing) at the top of `Pantry`, `History`, and `Settings`, smoothly collapsing into a centered `17.sp` Semibold header on scroll.
- **Tabular Numerals (`fontFeatureSettings = "tnum"`):** Enabled on all expiry dates (`02/27`), quantities, and badge counts so lists align cleanly.
- **Inset-Grouped Cards:** Flat surfaces (zero Material drop shadow) with `16.dp`–`20.dp` rounded corners, `16.dp` horizontal screen margin, and `0.5.dp` inset dividers aligned to the text start edge (past leading icons/checkboxes).
- **Translucent Frosted Bars:** Apply `Modifier.blur` / `RenderEffect` glass blur on Android 12+ (clean translucent alpha fallback on Android 8–11) behind the scrolled top header and bottom tab bar.

### 3.3 Signature iOS-Style Components (Custom Jetpack Compose)

| Component | Apple-Like Design |
| :--- | :--- |
| **4-Tab Expiry Switcher** | Compact iOS-style **Summary Grid (2×2)** à la *Apple Reminders* (Red `Expired`, Orange `This Month`, Yellow `Next Month`, Green `Safe` tiles with rounded icon circles + right-aligned bold counts) **or** a sleek **Segmented Control** pill bar with soft active capsule + count dots — keeps all 4 buckets scannable at a glance without cramped Material tabs. |
| **Storage Filter** | Compact horizontal pill chips (`All`, `Fridge`, `Pantry`, `Freezer`) inside a sleek capsule track |
| **Item Card / Row** | Inset-grouped white/charcoal row with a **leading `24.dp` circular ring checkbox** (tapping animates fill + checks off `-1` / archives), Product Name, subtle Storage tag + Qty pill (`×2`), and right-aligned `MM/YY` tinted capsule |
| **Swipe Actions** | Crisp trailing/leading full-height colored actions (`Consumed` green, `Edit` blue, `Delete` red) with rounded reveal and haptic click at threshold |
| **Bottom Navigation** | Translucent floating/docked 3-item tab bar (`Pantry`, `History`, `Settings`) + crisp circular `+` Add button |
| **Add / Edit Sheet** | Modal sheet with `26.dp` top corners, centered `36×5.dp` grabber pill, header bar with `Cancel` (left), title (center), bold `Save` (right), grouped input rows, and a full-width soft-tinted pill button for **`Save & Add Another`** |
| **Visual Expiry Picker (Option B)** | **Cupertino-style two-column scroll wheel** (`January–December` and `2026–2036`) with top/bottom fade masks, centered `#767680` 12% selection band, and tick haptics per row |
| **Toggle Switches** | Custom `51×31.dp` iOS-style capsule switch (green `#34C759` when ON, crisp white sliding thumb with hairline shadow) |
| **Undo Banner** | Compact floating frosted pill banner positioned above the tab bar (5-second auto-dismiss, tap `Undo`) instead of a dark flat Material Snackbar |

### 3.4 Motion & Haptics

- **Spring Physics:** Use damped springs (`spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)`) for sheet presentations, segmented pill slides, checkbox completions, and item removal collapses.
- **Press Feedback:** Replace default Material ink ripples with subtle iOS press-scale/highlight (`0.97f` scale or soft `#000000` 5% row highlight).
- **Haptics:** Trigger light native haptics on checkbox mark-consumed, picker wheel scroll ticks, swipe-action threshold, segmented tab switches, and OCR date lock-on.

---

## 4. Native Android Tech Stack & Architecture

| Layer | Choice | Purpose |
| :--- | :--- | :--- |
| **Language & UI** | Kotlin + Jetpack Compose (custom iOS design tokens + M3 primitives where helpful) | Declarative UI, custom Cupertino wheel picker, spring animations, Light/Dark themes |
| **Typography** | Bundled `Inter` variable/static fonts (no internet download) | Authentic SF Pro-like look fully offline |
| **Architecture** | MVVM + Unidirectional Data Flow (`StateFlow`) | Clean separation between UI, domain date/OCR logic, and Room DB |
| **Local Database** | Room (SQLite) | Reactive `Flow` queries, indexed lookups, transactional backup imports |
| **Preferences** | Jetpack DataStore (Preferences) | Last-used expiry input mode, notification schedule, last backup date |
| **OCR & Camera** | CameraX + ML Kit Text Recognition (bundled) | Fully offline on-device scanning with zero Play Services download wait |
| **Background Alerts** | WorkManager + `NotificationCompat` | Battery-friendly weekly & mid-week digests with reboot/timezone rescheduling |
| **JSON Backup** | `kotlinx.serialization` + Android SAF | `ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT` (zero broad storage permissions) |
| **Min / Target SDK** | `minSdk = 26` (Android 8.0) · `targetSdk = 35` | Uses `java.time.YearMonth` natively without desugaring & modern notification channels |

### Proposed Package Structure

```text
app/src/main/java/com/eatsoon/app/
├── data/
│   ├── local/          # AppDatabase, ProductDao, InventoryDao, Entities
│   ├── preferences/    # SettingsDataStore
│   ├── backup/         # BackupModels, BackupManager (export / validate / merge / replace)
│   └── repository/     # InventoryRepository
├── domain/
│   ├── expiry/         # ExpiryCalculator (month_index math & bucket classification)
│   ├── normalize/      # ProductNameNormalizer
│   └── ocr/            # ExpiryDateParser (regex + EXP/MFG keyword scoring)
├── notifications/      # ExpiryDigestWorker, NotificationHelper, ScheduleManager, SystemEventReceiver
├── ui/
│   ├── dashboard/      # Color-coded 4-tab Dashboard, Storage chips, swipeable item cards
│   ├── entry/          # Add/Edit bottom sheet/screen, Save & Add Another, DualDateInput, Autocomplete
│   ├── scanner/        # CameraX preview + reticle + torch + candidate chips
│   ├── history/        # Archived/Consumed list with one-tap "Add Again"
│   ├── settings/       # Notification schedule, Catalog manager, JSON Export/Import
│   └── theme/          # Apple/iOS-inspired color tokens, Inter typography, frosted surface helpers, custom switches/pickers
└── MainActivity.kt
```

### Android Manifest Permissions (Minimal)
- `CAMERA` — requested only when the user taps the Scan Date icon
- `POST_NOTIFICATIONS` — Android 13+, requested with rationale for weekly reminders
- `RECEIVE_BOOT_COMPLETED` — reschedules WorkManager digests after reboot
- *(No `INTERNET`, no `READ/WRITE_EXTERNAL_STORAGE` — 100% offline using SAF!)*

---

## 5. Data Model & Flows

```mermaid
erDiagram
    PRODUCTS ||--o{ INVENTORY_ITEMS : "has batches"
    PRODUCTS {
        text id PK
        text display_name
        text normalized_name UK
        int usage_count
        text default_storage "nullable: fridge|pantry|freezer"
        text last_used_at "ISO-8601 UTC"
    }
    INVENTORY_ITEMS {
        text id PK
        text product_id FK
        int expiry_year
        int expiry_month "1-12"
        int quantity "default 1"
        text storage_tag "nullable: fridge|pantry|freezer"
        text notes "nullable"
        text status "active|consumed|discarded"
        text created_at "ISO-8601 UTC"
        text archived_at "nullable ISO-8601 UTC"
    }
    SETTINGS {
        text key PK
        text value
    }
```

**Recommended Indexes:**
- `idx_products_normalized` on `products(normalized_name)`
- `idx_items_active_expiry` on `inventory_items(status, expiry_year, expiry_month)`

### Expiry & Notification Decision Flow

```mermaid
flowchart TD
    A[Background Check / App Open] --> B[Fetch active items]
    B --> C["Compute delta = (item_y*12 + item_m - 1) - (now_y*12 + now_m - 1)"]
    C --> D{delta?}
    D -->|"< 0"| E[Expired Tab - Red]
    D -->|"== 0"| F[This Month Tab - Orange]
    D -->|"== 1"| G[Next Month Tab - Yellow]
    D -->|">= 2"| H[Safe / Later Tab - Green]
    F --> I{"Same-Month Escalation ON?"}
    G --> J[Include in Weekly Digest]
    I -->|Yes| K[Include in Mid-Week & Sunday Digest]
    J --> L{Any items to notify?}
    K --> L
    L -->|Yes| M[Post Single Bundled Notification]
    L -->|No| N[Stay Silent]
```

---

## 6. Non-Functional Requirements

- **Privacy:** Camera frames for ML Kit OCR are processed solely in memory on-device and never saved or uploaded. Zero telemetry or cloud accounts required.
- **Performance:** Dashboard load < 150 ms for 1,000+ active/archived items; autocomplete filtering < 50 ms per keystroke.
- **Theme & Accessibility:** Support Light & Dark mode, dynamic font scaling, minimum 48×48 dp touch targets for one-tap archive and `- / +` counters, and icon/label pairing for color-coded tabs (color-blind safe).
- **Backup Reminder (Optional polish):** Subtle banner in Settings if > 30 days since last JSON export (dismissible, never nagging).

---

## 7. Recommended Phased Roadmap

### Phase 1 — Core MVP (v1.0)
- Room SQLite database (`products`, `inventory_items`) + DataStore settings
- Color-coded 4-tab Dashboard + Storage filter chips + pinned This Month default view
- Add/Edit flow with `Save & Add Another`, optional Quantity `- / +` & Storage Tag
- Local Product Catalog with normalized autocomplete (frequency-sorted)
- Dual-Mode Expiry Date Input (`MM/YY` keyboard mask + `Month/Year` picker + remembered toggle)
- One-tap Consumed / Swipe-to-Archive (`-1` when `quantity > 1`, plus `Consume All`) with 5s Undo Snackbar
- Lightweight **History** view with one-tap **"Add Again"**
- WorkManager Weekly Digest (Sun 10 AM) + Same-Month Escalation (Wed 10 AM), both customizable in Settings
- JSON Export / Import via Android SAF (Merge & Replace)

### Phase 2 — On-Device OCR & Polish (v1.1)
- CameraX + bundled **Google ML Kit Text Recognition** scanner with torch toggle & keyword-ranked date extraction
- Search bar across all tabs & Product Catalog Manager in Settings (rename / merge / delete suggestions)

### Phase 3 — Nice-to-Have Extras (v2.0)
- Jetpack Glance home screen widget showing `This Month` & `Next Month` counts
- Subtle singular/plural duplicate warning during entry (`Soybean` vs `Soybeans`)
- Optional waste insight summary (Consumed vs Discarded counts)

---

## 8. Locked Decisions

| Decision | Choice |
| :--- | :--- |
| **App Name / ID** | **EatSoon** (`com.eatsoon.app`) |
| **Platform & Stack** | Native Android (Kotlin + Jetpack Compose + Room + DataStore + ML Kit + WorkManager) |
| **Visual Design** | Apple / iPhone (iOS HIG) aesthetic — grouped `#F2F2F7`/`#000000` surfaces, Reminders-style summary tiles, frosted bars, Cupertino scroll wheel picker, circular checkboxes, iOS switches, spring physics, bundled `Inter` font |
| **Consumed Action (`quantity > 1`)** | Decrement by `1` until `0`, plus `"Consume All"` option in card menu / edit sheet |
| **Default Notifications** | Sunday 10:00 AM (combined digest) + Wednesday 10:00 AM (same-month escalation), both customizable |
| **Archived History** | Keep consumed items in a lightweight History view for quick `"Add Again"` re-entry |
| **Privacy / Offline** | Zero `INTERNET` permission; CameraX + bundled ML Kit runs 100% on-device; SAF for JSON backup |

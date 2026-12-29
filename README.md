# HisaabApp — Mobile Accounting, Customer Khata & Encrypted Team Chat

**Current Version:** `v2.5.41` (`versionCode: 157`)  
**Platform:** Android (Kotlin, Jetpack Compose, Material 3)  
**Languages:** Urdu (RTL) & English (LTR) with Light & Dark Mode

**HisaabApp** is a production-grade offline-first mobile accounting, customer ledger (*Customer Khata*), daily cash register, journal, cloud sync, Google Drive backup, and End-to-End Encrypted (E2EE) team chat application built for daily business operations.

---

## Key Features

### 1. Business Dashboard
- **Net Khata Position:** Live summary of Receivable, Payable, Net Balance, and Today's Cash with clear semantic color coding.
- **Quick Actions:** One-tap navigation to Khata, Journal, Register, and 30+ Days Overdue accounts.
- **Today's Snapshot:** Daily Register orders & totals, Today's Journal credit/cash overview, Customer Accounts breakdown, and 30+ Days Overdue alerts.
- **7-Day Cashflow Chart:** Interactive Jama vs. Banam visual comparison with Journal and Khata filters.
- **Top Customers & Recent Activity:** Chronological timeline across Khata, Journal, and Register modules.

### 2. Customer Khata (Ledger Management)
- **Customer Accounts:** Create, edit, search (by name, code, or mobile number), and filter accounts (`All`, `Receivable`, `Payable`, `30+ Days Overdue`).
- **Transaction Ledger (Jama / Banam):** Full debit/credit transaction history with running balances and `Cr` / `Dr` indicators.
- **Built-in Calculator Keyboard:** Fast numeric entry with `+`, `-`, `×`, `÷`, `%` percentage calculation, and decimal/integer handling.
- **Adjustable Text Size:** In-app text size controls for both the Customer Ledger screen and the All-Khatas List Report.
- **Recycle Bin & Safe Deletion:** Soft-delete for both individual Khata entries and entire Customer Accounts with atomic SQLite transactions and full restore support.

### 3. Daily Register & Journal
- **Party-Based Register:** Track daily orders, rates, fees, and branch/party entries with safe party deletion (moves orphaned entries to an *Unassigned* view so no record is ever lost).
- **Date Locking:** Lock historical dates to prevent accidental edits.
- **Daily Journal & Cash Count:** Record daily debit/credit journal entries, cash counts (debounced per date), and running cash balances.
- **Strict Financial Validation & Precision:** Supports Urdu, Arabic, and English digits, rejects malformed inputs with clear Urdu/English error messages, and uses `BigDecimal` arithmetic for financial accuracy.

### 4. Reports, Printing & Sharing (PDF / JPG)
- **Customer Statement & All-Khatas List Report:** Professional Urdu RTL & English LTR printable reports with `Kul Banam`, `Kul Jama`, and `Baqaya` summary rows.
- **Multi-Page Safe JPG & PDF Export:** Automatically splits tall reports on row boundaries to prevent half-cut images, empty trailing pages, or out-of-memory crashes.
- **Urdu Amount in Words:** Full Pakistani numbering system conversion (*Lakh*, *Hazar*, *Sau*).
- **Configurable Number Formatting:** Switch between Pakistani (`1,00,000`) and American (`100,000`) comma formats in Settings.

### 5. Offline-First SQLite, Cloud Sync & Google Drive Backup
- **Offline SQLite (`DB_VERSION = 9`):** Fast WAL-mode local database with transactional non-destructive migrations, performance indexes for large ledgers (10k–100k+ records), and synced recycle-bin tombstones.
- **Multi-Device Cloud Sync:** 3-way merge across devices with conflict/orphan protection, gzip payload compression with automatic plain-text fallback, and server-verified revision checks.
- **Per-User Google Drive Auto-Backup:** Each logged-in user connects their own Google account independently; supports auto-backup on app close, versioned retention, exponential retry backoff, and safe restore preview with checksum verification.
- **JSON & CSV Import/Export:** Full local backup export/import with integrity validation and restore safety warnings.

### 6. End-to-End Encrypted (E2EE) Team Chat
- **True E2EE (`E2EE1:`):** User-to-user messaging secured with ECDH (`secp256r1`) + HKDF-SHA256 + AES-256-GCM, TOFU peer public-key pinning with key-change warnings, and 60-digit Safety Number verification; private keys never leave the device.
- **Real-Time WebSocket (Pusher Channels):** Instant message delivery, live typing indicator (`typing...`), online/offline green/gray status dots, last-seen timestamps, and 3-state WhatsApp ticks (1 gray Sent, 2 gray Delivered, 2 blue Seen).
- **Photo & Voice Note Messaging (Zero Permanent Cloud Media):**
  - Send compressed E2EE photos with full-screen preview and one-tap **Save to Gallery** (`Pictures/HisaabChat`).
  - WhatsApp-style **Voice Recording**: **Soft tap** for hands-free recording or **Long-press & hold** (slide left to cancel, release to send).
  - Media files are saved locally in SQLite (`chat_media`) and automatically deleted from the server relay immediately upon recipient delivery (7-day TTL fallback).
- **Message Deletion:** Long-press any text, photo, or voice message to **Delete for me** or (for sent messages) **Delete for everyone** with real-time sync.
- **Background & Closed-App Notifications:** Instant data-only high-priority **Firebase Cloud Messaging (FCM)** push notifications + **WorkManager** periodic fallback.
- **Custom Sound Tones & Silent Mode:** Unique built-in tones for notifications, incoming chat messages, voice start, and voice send — with a **Chat & Notification Tones** mute toggle in Settings.

### 7. Security & Multi-User Administration
- **Encrypted Credential Storage:** Session Bearer tokens, admin flags, and App Lock PINs are encrypted with **AndroidKeyStore** (`SecureCredentialStore`).
- **Expiring Sliding Sessions:** Per-user Bearer tokens with sliding 24h refresh, 7-day hard cap, graceful handling of transient server blips, and offline read-only mode when re-login is needed.
- **App Lock PIN:** Optional 4–8 digit PIN lock that re-locks on background return (preserving rotation and file-picker/sign-in flows) with persistent escalating lockout delays after failed attempts.
- **Safe Logout:** Syncs to Cloud and backs up to Google Drive before clearing local data; cleans local chat state and cached media files on sign-out.
- **Admin Controls & User Inspection:** Server-enforced Admin role for managing users, updating credentials, and inspecting user Khata/Journal/Register reports.
- **User Profile:** View profile details, update username/password, and upload a custom profile photo synced across chat and admin views.

---

## Tech Stack
- **Language & UI:** Kotlin, Jetpack Compose, Material 3
- **Local Storage:** Android SQLite (`SQLiteOpenHelper`, WAL mode), AndroidKeyStore AES-GCM
- **Networking & Realtime:** `HttpURLConnection`, OkHttp WebSocket (Pusher Channels protocol v7)
- **Notifications & Background:** Firebase Cloud Messaging (FCM), AndroidX WorkManager
- **Cloud Backup:** Google Sign-In & Google Drive REST API
- **Backend:** Node.js + Express + MongoDB (Vercel Serverless)

---

## Build & Test

1. Configure `local.properties` with your Android SDK path and backend URL:
   ```properties
   sdk.dir=C\:\\Users\\<User>\\AppData\\Local\\Android\\Sdk
   hisaab.serverUrl=https\://your-backend-url.vercel.app
   ```
2. Place your Firebase `google-services.json` in `app/google-services.json`.
3. Run unit tests and build the debug APK:
   ```powershell
   .\gradlew.bat testDebugUnitTest assembleDebug
   ```

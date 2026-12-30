<div align="center">

# Tenura

**Rent, beautifully kept**

A calm, private rent book for owners who let out flats and houses in India.

![Version](https://img.shields.io/badge/version-4.5.0-0E4A57?style=flat-square)
![Android](https://img.shields.io/badge/Android-8.0%2B-1F7A50?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-9A5B12?style=flat-square&logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-0E5363?style=flat-square)
![Offline first](https://img.shields.io/badge/data-on%20your%20phone-E9AE62?style=flat-square)

**[What's new](#whats-new-in-450) · [Features](#features) · [Build](#build-and-run) · [Google Drive setup](#set-up-google-drive-one-time) · [Changelog](CHANGELOG.md) · [Test cases](TEST_CASES.md)**

</div>

---

Buildings and standalone houses (1RK to 4BHK), rentals and leases, monthly bills, payments, receipts, WhatsApp
reminders, documents, expenses, tax figures and backups. Everything is stored on the phone. Backups go to the
owner's own Google Drive or a file they keep; nothing is sent anywhere else.

<table>
<tr>
<td width="50%" valign="top">

**Collect rent with less chasing**
Bills appear by themselves each month. One tap sends a WhatsApp reminder with the amount, month, house number and
UPI ID. **Got paid** records a payment and makes a numbered receipt.

</td>
<td width="50%" valign="top">

**Know where every rupee stands**
Paid, part paid, due soon and overdue at a glance. Month-by-month statements, income and expenses per property,
and a tax helper for income from house property.

</td>
</tr>
<tr>
<td valign="top">

**Papers in one place**
Agreements, ID proofs, photos and police verification for every tenant, with a checklist of what's missing.
Move-out settles the deposit or lease amount with a signed PDF.

</td>
<td valign="top">

**Safe by default**
Verified nightly Google Drive backup, a backup file you keep yourself, app lock and screenshot blocking. A new
phone restores everything in one tap, like WhatsApp.

</td>
</tr>
</table>

---

## Contents

| Area | Jump to |
|---|---|
| **Using the app** | [What's new](#whats-new-in-450) · [Features](#features) · [New, empty and active owners](#how-the-app-behaves-for-new-empty-and-active-owners) · [Backup and restore](#backup-and-restore) |
| **Building it** | [Build and run](#build-and-run) · [Signed release](#build-a-signed-release) · [Google Drive setup](#set-up-google-drive-one-time) · [Tests](#tests) |
| **Under the hood** | [Project structure](#project-structure) · [Business rules](#business-rules) · [Data and privacy](#data-and-privacy) · [Customising](#customising) · [Roadmap](#roadmap) |
| **History** | [CHANGELOG.md](CHANGELOG.md): every release, newest first |

---

## What's new in 4.5.0

> [!NOTE]
> **4.5.0 · Version code 57**
>
> First Google Play release: targets Android 16, privacy policy in About, and fixes from the UI/UX test. [Release notes](CHANGELOG.md#450)
>
> **4.4.1 · Version code 56**
>
> App lock prompts on reopen, screenshot protection requires authentication to change, and the street-scene updates keep status icons readable. [Release notes](CHANGELOG.md#441)

<details>
<summary><strong>What's new in 4.4.0</strong></summary>

### What's new in 4.4.0

**Version 4.4.0** · Version code 55

- **On time, even when the app isn't opened.** Bills and rent notifications now go out around **9 AM** and the nightly backup runs around **2 AM** using alarms Android allows while the phone sleeps, set again after a restart or update. Each job still runs only once a day.
- **"Let Tenura run on time"** appears in Settings › Backup while Android is saving battery by holding Tenura back, with a button to App info (Battery › Unrestricted).
- **Tap to pay in WhatsApp reminders:** once a tiny free page is hosted ([paylink/README.md](paylink/README.md)), reminders carry an https link that opens the tenant's UPI app with the amount and note filled in.
- **App lock and Block screenshots** need your fingerprint, face or screen lock to turn on or off.
- The lock screen shows just **Tenura**.

### Earlier highlights

| Version | Highlights |
|---|---|
| **4.3.0 – 4.3.1** | One Backup section (status line, Google Drive card, Backup file card); UPI ID crash fixed. |
| **4.2.3** | Crash report prompt, full-width reminder previews, inline ⓘ on Home and Money, lighter Filters icon, smoother bird flight. |
| **4.2.1 – 4.2.2** | Clear reasons when Google Drive won't connect, with this build's package name and SHA-1 to register. |
| **4.2.0** | Roomier payment filters: count badge, removable chips, date presets and a live "Show N payments" button. |
| **4.1.0** | Notices when Google withdraws Drive access and asks to reconnect with one tap. |
| **4.0.0** | Renamed to **Tenura** (app ID `com.tenura.app`). |

</details>

---

## Features

### Rent and payments

| Area | What it does |
| --- | --- |
| **Home** | "Today" card (total owed to you, then overdue · due this week · agreements ending, each opening a filtered list), collection trend, units at a glance, needs-attention list with ✓ Got paid and Remind, swipe actions. |
| **Monthly bills** | Created automatically each month (when the app opens and daily at about 9 AM), never duplicated. Optional automatic rent increase (5%, 8% or 10% a year), late fees, meter bills (electricity and water) and other charges. |
| **Payments** | Full, part or advance payments. UPI, cash, bank or cheque with a reference. Dues are cleared oldest first. A payment can be reversed but never deleted. |
| **Status** | Paid · Due soon · Part paid · Overdue (days late) · Vacant, shown on Home, Units and Tenants. |
| **Statement** | Grouped by month, with billed vs received, the month's status and the closing balance. Filters for bills or payments. Shareable as a passbook-style PDF. |
| **Receipts** | Auto-numbered (`RCPT/2026/0001`, restarting each year), amount in words (Indian style), A5 PDF with a PAID, RECEIVED (balance still due, with the amount) or REVERSED stamp. |
| **PDF preview** | Every PDF (receipt, statement, reports, settlement) opens full screen first, with **Share**, **Save to phone** and **Print**. |
| **Reminders** | One-tap WhatsApp reminder with the amount, month and your UPI ID. Gentle or firm wording, or automatic (firm after 15 days late). **Remind all** steps through everyone overdue. Daily overdue notification and agreement-ending alerts at 30, 7, 1 and 0 days. |
| **UPI QR** | Pay-by-QR for the balance, the monthly rent or any amount. **Send to tenant** shares it as an image. |
| **Money** | Expenses per property, net income, month-by-month chart, profit per property, where the money went and income from house property for tax (planning aid only). |
| **Reports** | Monthly collection, dues list, income & expenses, payments register and expenses register, as PDF or Excel (CSV). |

### Properties and people

| Area | What it does |
| --- | --- |
| **Properties & units** | Buildings and standalone houses. A floor-plan generator (floors × units per floor gives 101…403) or one-by-one entry with suggested numbers. Edit and delete are protected when a unit is let. |
| **Rental or lease** | *Rental*: monthly rent plus a refundable security deposit, usually on an 11-month agreement. *Lease* ("bhogya"): one large amount up front, refunded at the end, with only maintenance and parking billed monthly. Every screen and PDF uses the right words. |
| **Tenant records** | Name, phones, email, ID proof, PAN, work or college, permanent address and emergency contact (pick from contacts). Also rent, maintenance, deposit or lease amount, due day, agreement end, parking charge and vehicles. Everything is editable from the brass **Edit** button on the tenant page. |
| **Documents** | Agreement, ID proof, photograph and police verification (required), plus PAN, address proof and employment or student proof (recommended). Take a photo, pick a photo or attach a PDF. A checklist shows what's missing. |
| **Parking** | A monthly parking charge billed as its own line, and any number of two- or four-wheelers with formatted numbers (`KA 01 AB 1234`) and slots. Tenants can be found by vehicle number. |
| **Move-out** | Deposit or lease-amount settlement with deductions, dues recovered and the refund worked out live. Produces a signed settlement PDF. |

### Setup and privacy

| Area | What it does |
| --- | --- |
| **Smart suggestions** | Learned on the phone from your own records: usual payment mode, paste the UTR from a bank SMS, rent hints from similar units, vendor memory and "due again" monthly bills. Nothing fills a field without a tap. |
| **Backup** | One Settings section: a status line, a Google Drive card (verified nightly backup, Reconnect when Google asks again) and a Backup file card (save now, save every night, restore). Restore on a new phone in one tap. See [Backup and restore](#backup-and-restore). |
| **Settings** | Receipt-profile meter, search, Backup section, value badges on rows, a live receipt preview while editing business details, UPI ending chips with QR preview and a ₹1 check, late-fee example timeline, and a save bar that warns before unsaved changes are lost. |
| **Security** | Optional fingerprint, face or screen-lock on opening. **Block screenshots** (off by default) stops screenshots and screen recording and blanks the app's preview in Recent apps. |
| **Appearance** | Light (the starting choice), Dark or follow the phone's setting, and display size of 90% (the starting choice), 100% or 85%. Home's skyline follows the real time of day. Animations stop when the phone's "Remove animations" is on. |
| **Sample data** | **Explore with sample data** fills an empty app with fictional records across two financial years, including tenant papers, payment corrections, meter bills, and move-out settlements. Sample records can be erased without touching your own properties. |

---

## How the app behaves for new, empty and active owners

Every main screen was checked in three situations.

| Screen | Fresh install (nothing yet) | Started, but some parts empty | Active owner |
|---|---|---|---|
| **Welcome** | Four welcome slides, then Home. Can be replayed from Settings. | n/a | n/a |
| **Home** | **"Moving from another phone?"** restore card at the top (Google Drive), then "Add your first property" and **Explore with sample data**. | **Getting started** checklist (property, tenant, phone for receipts, UPI ID, Drive backup) until all are done or hidden. "No tenants yet" when units exist but none are let. | Collection summary, 6-month trend, needs-attention list with **Remind all**, agreement alerts and a backup warning if backups have stopped for 3 days. |
| **Units** | "Add a property" | "No units in *Property* yet" with **Add units** (new in 3.5). | Unit grid with status colours, filters and occupancy. |
| **Tenants** | "No tenants yet" with **Add tenant** | A search or filter with no match says so ("No tenant matches …"). | Two-line rows with dues and lateness, filters (Overdue, Due soon, Papers missing) and search by name, phone, unit or vehicle number. |
| **Record payment** | The **+ Record payment** button is hidden until at least one tenant lives in a unit. If the screen is opened anyway, it shows "No tenants yet" with **Add tenant**. | Tenant list opens straight away. | Usual payment mode, quick amounts, paste reference from SMS and balance preview. |
| **Money** | Explains that rent and expenses will appear month by month (new in 3.5). "Add a property" under *By property*. | "No expenses yet" with **Add expense**. | Net income, chart, per-property profit, categories and the tax helper. |
| **Tenant page** | n/a | Empty statement and document checklist with clear next steps. | Month-grouped statement, documents, lease details and actions. |
| **Settings › Backup** | "No backup yet" with **Connect Google Drive** and **Save a backup file**. | "First backup is on its way", "Nightly backup is off" or "Last backup didn't finish". | "Your records are backed up · last backup today, 2:05 AM · checked on Google Drive", plus **Backups (3)**. |

---

## Backup and restore

### What the status line means

| Status line | Meaning |
|---|---|
| 🟢 **Your records are backed up** | The latest backup was uploaded and Google Drive reported the same size and MD5 checksum as the phone's copy (or the nightly file was saved). Byte for byte, it's there. |
| 🟡 **No backup yet** / **Nightly backup is off** / **First backup is on its way** | Nothing is protecting new records yet, or nightly backup hasn't run. |
| 🟡 **Last backup was N days ago** | Nightly backup is on but hasn't succeeded for more than 3 days. |
| 🔴 **Google Drive backup is paused** | Google wants the owner to confirm access again. Tap **Reconnect**; the missed backup runs straight away. |
| 🔴 **Last backup didn't finish** | With the reason, for example "No internet" or "Google Drive is full". A notification is shown too. |

> [!NOTE]
> If checksums ever differ, the app deletes the bad copy and reports a failure instead of saying it's backed up.

### How Google Drive backup works

| Topic | How it works |
|---|---|
| **Where** | A private, hidden *app data* folder in the owner's Google Drive. Only Tenura can open it, and Tenura can't see any other Drive files (scope `drive.appdata`). |
| **What** | One ZIP with the database, every document and a manifest (app version, database version, phone model, tenants, documents). |
| **When** | Every night around 2 AM when the phone is online and idle, and whenever you tap **Back up now**. Failed runs retry up to 3 times. |
| **How many** | The newest **3** are kept. Older ones are deleted only after a new upload is verified. |
| **On time** | A 2 AM alarm (allowed while the phone dozes) starts the backup even if Tenura hasn't been opened; WorkManager's daily job is the fallback. If Android's battery setting for Tenura is *Optimized* or *Restricted*, some phones still delay it: Settings › Backup shows **Let Tenura run on time** until App info › Battery is **Unrestricted**. |
| **Reconnect** | While the Google Cloud app is in *Testing*, Google withdraws access after about 7 days. Tenura checks quietly when opened and shows a one-tap **Reconnect** card; publishing the Cloud app to *Production* stops this. |

**Seeing backups:** in the app, **Settings › Backup › Backups (N)** lists each backup's date, size and tenants with
**Restore**. In Google Drive, **Settings › Manage apps › Tenura** shows how much hidden app data is stored.

### Restoring on a new phone

1. Install Tenura and open it. Home shows **"Moving from another phone?"**
2. If Android's own backup remembered the Google account, Tenura names it and looks for the latest backup. Otherwise tap **Find my backup** and pick the account.
3. **Backup found** shows its date, size, tenants and phone. Tap **Restore this backup** and confirm.
4. Tenura downloads it, checks its checksum against Drive's, restores everything and restarts.

**Try another Google account** helps when nothing is found. Backups made by a newer version are skipped until the
app is updated. Backup files from before the rename to Tenura (`shivashree.db` inside, or `shivashree-backup-…` on
Drive) still restore.

### Backup files

**Settings › Backup › Save a backup file** keeps a copy wherever you like: a computer, pen drive, email or another
cloud. **Save a file every night** does the same automatically (nightly backup goes to one place: Google Drive *or*
a file). **Restore from a file** brings one back; every ZIP entry is checked so nothing can be written outside the app.

---

## Build and run

1. Open the `Tenura` folder in **Android Studio Ladybug (2024.2) or newer** (**File › Open**). Use **JDK 17+** as the Gradle JDK.
2. Let Gradle sync (the first sync downloads Gradle and the libraries).
3. Pick a device or emulator with **Android 8.0 / API 26+** and press **Run ▶**. For Drive backup, use a phone or a **Google Play** emulator image and finish the [Google Drive setup](#set-up-google-drive-one-time).

```bash
./gradlew assembleDebug                 # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest             # JVM unit tests
./gradlew connectedDebugAndroidTest     # device tests (emulator or phone connected)
./gradlew signingReport                 # SHA-1 fingerprints for the Google Cloud setup
```

<sub>Pinned: AGP 8.9.1 · Kotlin 2.0.21 · Compose BOM 2024.12.01 · Room 2.6.1 · Navigation 2.8.5 · play-services-auth 21.2.0 · compileSdk/targetSdk 36. Studio's upgrade suggestions are optional.</sub>

### Build a signed release

Releases are signed with a PKCS#12 key. Create a Tenura key once (keep both files private and backed up: without
them you can never update the app):

```bash
dir="$HOME/Library/Application Support/Tenura/Release signing"
mkdir -p "$dir" && chmod 700 "$dir"
openssl rand -base64 24 > "$dir/store-password" && chmod 600 "$dir/store-password"
keytool -genkeypair -v -storetype PKCS12 -keystore "$dir/release.p12" -alias tenura-release \
  -keyalg RSA -keysize 4096 -validity 10000 -storepass "$(cat "$dir/store-password")" \
  -dname "CN=Tenura, O=Tenura, L=Bengaluru, C=IN"
```

Then build:

```bash
export ANDROID_HOME="$HOME/Library/Android/sdk"
export TENURA_RELEASE_KEYSTORE="$dir/release.p12"
export TENURA_RELEASE_PASSWORD_FILE="$dir/store-password"
./gradlew clean assembleRelease
"$(ls -d "$ANDROID_HOME"/build-tools/* | tail -1)/apksigner" verify --print-certs app/build/outputs/apk/release/app-release.apk
```

> [!TIP]
> **Using the older Shiva Shree key?** Point the two variables at `~/Library/Application Support/Shiva Shree Homes/Release signing/` and add `export TENURA_RELEASE_KEY_ALIAS=shivashree-release`.

Without the signing variables Gradle makes an unsigned APK. Register the release key's SHA-1 in Google Cloud before
testing Drive sign-in; debug builds use a different key.

---

## Set up Google Drive (one time)

Google matches the app by its **package name and signing certificate (SHA-1)**; there's no API key, client secret,
`google-services.json` or Firebase. Do this once, in one Google Cloud project, signed in with the account that will own the app.

| Step | Where in [Google Cloud console](https://console.cloud.google.com/) | What to do |
|:-:|---|---|
| **1** | Project picker › **New project** | Name it **Tenura** and keep it selected. |
| **2** | APIs & Services › **Library** | Enable **Google Drive API**. |
| **3** | **Google Auth Platform** (or OAuth consent screen) › Get started | App name **Tenura**, support email, Audience **External**, contact email. |
| **4** | Google Auth Platform › **Data Access** | Add the scope `https://www.googleapis.com/auth/drive.appdata` (non-sensitive). |
| **5** | Google Auth Platform › **Clients** › Create client › **Android** | Package `com.tenura.app` + the SHA-1 of the key that signed the APK. Add a second client for the debug key if you run from Android Studio. |
| **6** | Google Auth Platform › **Audience** | *Testing:* add each Gmail under **Test users** (up to 100; access lapses every ~7 days). *Production:* **Publish app** so anyone can sign in without weekly reconnecting. |

Then on the phone: **Settings › Backup › Connect Google Drive**. Changes can take 5–10 minutes to apply.

**Find the SHA-1:** Tenura shows the installed build's package and SHA-1 (with **Copy details**) whenever Google
rejects the setup. Or run `./gradlew signingReport` (debug), `keytool -list -v -storetype PKCS12 -keystore release.p12 -alias tenura-release` (release), or `apksigner verify --print-certs` on the APK.
Apps from Google Play also need the **App signing key** SHA-1 from Play Console › Setup › App signing.

| What you see | Fix |
|---|---|
| "Google didn't accept this app's sign-in setup" (code 10) | Package or SHA-1 doesn't match an Android client. Register the SHA-1 the app shows. |
| "Google couldn't finish the sign-in" (code 8) | Usually incomplete setup (consent screen, scope, test user, client) or an outdated Google Play services. Read Google's own words in the message. |
| "Access blocked … has not completed the Google verification process" | That Gmail isn't a test user. Add it, or publish the app. |
| 403: "Google Drive API has not been used in project…" | Enable the Drive API in the same project (step 2). |
| Reconnect card about a week after connecting | Still in Testing. Publish the app (step 6). |

Logcat tag `TenuraDrive` shows exactly what Google returned.

---

## Tests

| Suite | Where | Tests | Run with |
|---|---|:-:|---|
| Domain rules (pure Kotlin) | `app/src/test/.../domain` | **259** | `./gradlew testDebugUnitTest` |
| Screen state, palette, sky and scenes | `app/src/test/.../ui` | **28** | `./gradlew testDebugUnitTest` |
| Repository, Room and migrations | `app/src/androidTest/.../data` | **60** | `./gradlew connectedDebugAndroidTest` |
| Compose UI (screens, navigation, statements and PDFs, backup, payments, settings, accessibility, Undo, Welcome) | `app/src/androidTest/.../ui` | **115** | `./gradlew connectedDebugAndroidTest` |

Drive network calls need a real Google account, so they're covered by the manual checks in
[TEST_CASES.md](TEST_CASES.md), which also lists every test case and a pre-release QA checklist.

**Crash reports:** if Tenura ever closes unexpectedly, it offers **Share report** the next time it opens (phone,
Android and app version, and the error), so testers without Android Studio can send it.

**Baseline profile:** the hand-written `baseline-prof.txt` covers the app's own code. For a measured one, add a
*Baseline Profile Generator* module (File › New › New Module), record Home → tenant → Record payment → Money, run
`generateBaselineProfile` and replace the file.

---

## Project structure

```
app/src/main/java/com/tenura/app/
├── domain/        Pure Kotlin business rules (no Android), fully unit tested
│   ├── Money, AmountInWords          ₹ formatting (Indian grouping), parsing, amount in words
│   ├── BillingEngine, Tenancy        monthly charges; rental vs lease
│   ├── LedgerCalculator, StatementView   balances, oldest-first allocation, month-grouped statement
│   ├── StatusCalculator, LeaseAlerts Paid / Due soon / Part paid / Overdue / Vacant; agreement alerts
│   ├── Receipts, BulkReminders       receipt numbers, reminder messages and runs
│   ├── Escalation, ExtraCharges      rent increases, meter bills, late fees, other charges
│   ├── Settlement                    deposit / lease-amount settlement
│   ├── Expenses, Reports             expenses, income statement, collection, dues, CSV
│   ├── Documents, Upi, Validation    document checklist, UPI links, form checks
│   ├── SmartSuggest                  on-device suggestions
│   ├── BackupFormat                  backup ZIP layout, safe restore, backup age
│   ├── DriveBackupPolicy             Drive file names, checksum verification, restore choice, keep newest 3
│   ├── BackupSummary, DriveReconnect the Backup status line; when to ask to reconnect Drive
│   ├── WhatsAppText                  *bold* / _italic_ / ```mono``` messages and their in-app preview
│   ├── SetupChecklist                "Getting started" steps
│   ├── BrandMark                     logo geometry (launcher icon, UI, PDFs)
│   └── Portfolio                     builds what the screens show
├── CrashReports.kt   keeps the last crash so testers can share it
├── data/          Room entities and DAOs, RentRepository, BackupManager (ZIP), DocumentStore, preferences
│   └── drive/     DriveApi (Drive REST v3), DriveAuth (Google authorization), DriveBackupService, DriveLinkPrefs
├── work/          DailyRentWorker (bills and notifications), AutoBackupWorker (nightly verified Drive backup), Notifier
├── receipt/       ReceiptPdf (A5), ReportPdf (A4), BrandPdf, ReportFiles, PdfPreview, PaymentRequest (QR image), Sharing
└── ui/            Compose screens and ViewModels, theme (Teal & Brass), navigation
    ├── backup/    DriveBackupViewModel, restore card, Reconnect prompt
    └── settings/  Settings, sheets and the Backup section
```

- Money is always whole **paise in a `Long`**, never floating point. Dates are epoch days and months are `yyyymm` ints.
- The database schema (version 6) is exported to `app/schemas/`. Migrations up to `5→6` keep all data when upgrading.
  Never use destructive migration, because the database holds financial records.

---

## Business rules

- One charge per tenancy per month: rent (rentals) plus maintenance and parking, for the full month with no proration.
  Leases are billed only maintenance and parking, and never a ₹0 bill.
- Billing continues after the agreement end date while the tenant still lives there, and stops after the move-out month.
- A due day of 29–31 is moved to the month's last day when the month is shorter.
- Payments clear the oldest dues first; anything extra becomes advance.
- "Overdue" starts the day after the due date. "Part paid" means partly paid and not yet due.
- Receipt numbers are made in the same database transaction as the payment, so they never repeat or skip.
- Changing rent or renewing affects future months only; bills already made keep their amounts.
- Late fees apply only to monthly rent, once per month, and never to months before the rule was turned on.
- Reports are cash-basis (by payment date). Deposits and lease amounts are not income; amounts recovered from them at move-out are.

---

## Data and privacy

- All records stay on the phone in the app's private storage.
- Your email and owner PAN are optional. They stay on the phone and appear only on the receipts and statements you share.
- Backups go only to **your own** Google Drive, in a folder only this app can open. The app can't see any other Drive files.
- Smart suggestions are worked out on the phone; nothing is sent anywhere.
- The clipboard is read only when you tap **Paste from SMS**. Contacts are opened only through Android's picker,
  so the app needs no contacts permission.
- Permissions: notifications (reminders and backup status), biometric (optional app lock) and internet (Google
  Drive backup and property map). Document photos use the phone's camera app, so no camera permission is needed.

---

## Customising

| What | Where |
|---|---|
| Business name, address, PIN, phone, email, owner PAN, UPI ID, receipt prefix, late fee, meter rates | In the app: **Settings** |
| Font (*Plus Jakarta Sans*, SIL Open Font License) | `res/font/` and `AppFont` in `ui/theme/Theme.kt` |
| Colours | `LightPalette` / `DarkPalette` in `ui/theme/Theme.kt`; `PaletteContrastTest` fails if text gets hard to read |
| Logo | `domain/BrandMark.kt`; `BrandMarkTest` fails until `res/drawable` vectors match |
| App name and tagline | `res/values/strings.xml` (`app_name` "Tenura", `app_full_name` "Tenura – Rent, beautifully kept") |

---

## Roadmap

Caretaker logins and roles (needs cloud sync), a tenant app with online payments, fully automatic reminders through
the WhatsApp Business API, and Hindi and Kannada.

Reminders aren't sent fully automatically today because WhatsApp only allows that through the paid WhatsApp
Business API, which needs a verified business number and approved templates. **Remind all** keeps it to one tap per tenant.

---

<div align="center">
<sub><strong>Tenura</strong> · Rent, beautifully kept · Made with care for home owners in India</sub>
</div>

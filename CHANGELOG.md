# Changelog

**Tenura release history**

Every Tenura release, newest first. The [README](README.md) covers what the app does and how to build it.

**Jump to** · [4.5.0](#450) · [4.4.1](#441) · [4.4.0](#440) · [Earlier releases](#earlier-releases)

## At a glance

| Version | Highlights |
|---|---|
| **[4.5.0](#450)** | First Google Play release: Android 16, privacy policy in About, and fixes from the UI/UX test. |
| **[4.4.1](#441)** | App lock on reopen, authenticated screenshot protection, and street header fixes. |
| **[4.4.0](#440)** | 9 AM / 2 AM on-time alarms, battery notice, tap-to-pay links in reminders, fingerprint to change security settings, "Tenura" on the lock screen. |
| **4.3.1** | Fixed a crash when editing the UPI ID. |
| **4.3.0** | One Backup section: status line, Google Drive card, Backup file card, Backups sheet. |
| **4.2.3** | Crash report prompt, full-width reminder previews, inline ⓘ on Home and Money, lighter Filters icon, smoother bird flight. |
| **4.2.2** | Drive connect code 8: shows Google's own error text plus this build's package and SHA-1. |
| **4.2.1** | Google Drive connect: explains failures and shows this build's package and SHA-1 to register. |
| **4.2.0** | Payments & receipts: Filters button with count badge, removable filter chips, sectioned filter sheet with property chips, status tabs, date presets and a live "Show N payments" button. |
| **4.1.0** | Detects withdrawn Google Drive permission on open and nightly; one-tap Reconnect prompt, notification and Settings state; catches up the missed backup. |

<details>
<summary><strong>Release highlights from 1.x through 4.0.0</strong></summary>

| Version | Highlights |
| --- | --- |
| **4.0.0** | Renamed to Tenura (app ID com.tenura.app), blank business name and RCPT prefix on fresh installs, new sample property names, older backups still restore. |
| **3.19.0** | WhatsApp-styled reminders and share captions (labelled month, house no. and amount; UPI ID once, no raw link), address sharing without a pin, no rangoli on Tenants, full letterhead in the Settings hero. |
| **3.18.0** | Edge-to-edge hero skies, time-of-day sky on every teal header, full-width road, no rangoli on the tenant page, dark-theme heroes, a property address card, and Ph:/Email:/Pin: labels on receipts. |
| **3.17.0** | One finish for secondary buttons, text links, message bars, the discard dialog, form errors and filters across every screen and pop-up. |
| **3.16.0** | One street, six views: Home, Money, Units, Tenants, Settings and the tenant page share one 300 dp hero, one time-of-day sky and one illustrated street, each with its own subject, plus calm motion that stops when "Remove animations" is on. |
| **3.15.6** | Aligned hero headings and shared minimum heights by page type. |
| **3.15.5** | Shared edge-to-edge sky on Units, Tenants and Settings. |
| **3.15.4** | Shared edge-to-edge sky on Home and Money. |
| **3.15.3** | Collection Skyline on Money and a broader sample portfolio with viewable tenant papers. |
| **3.15.2** | Multiline property addresses, optional map pins and shareable directions. |
| **3.15.1** | Continuous sky on Home and clearer PDF letterheads and spacing. |
| **3.15.0** | More unit types, multiline receipt addresses, a clearer Backup section, improved tenant artwork and branded QR reminders. |
| **3.14.6** | All five main tabs use edge-to-edge heroes with a clear status bar. |
| **3.14.5** | The Home and Money sky extends behind the status bar with readable icons. |
| **3.14.4** | Uploaded papers appear first, reminders default to Gentle, and hero artwork and spacing are refined. |
| **3.14.3** | Tenant documents are grouped by type, and preview actions fit in two rows. |
| **3.14.2** | Business profile and search lead Settings, and Backup sits directly above Security. |
| **3.14.1** | Backup setup shows the Drive and file options together in Settings. |
| **3.14** | Searchable payments and receipts, duplicate transfer warnings, clearer collection and income totals, tenant actions by balance and agreement, and local recovery from Home. |
| **3.13** | Signed release candidate. Safer local and Drive restore, receipt numbering through clock changes, transaction-safe Mark paid, and fixes for Welcome and Undo. |
| **3.12** | Animated welcome slides: a short story on each slide, parallax while swiping, the title rising word by word, a progress dot, and a burst of light on Get started. |
| **3.11.1** | Hero scenes checked on 360 dp and 412 dp phones. Tenant page: the house shrinks to fit beside the name, so white text never sits on the light wall; window and nameplate no longer touch. Tenants: the doorways have real wooden doors (open, ajar and nearly shut) on a stone step; the pills wrap instead of running into them. Units: the building stands on the ground with an arched entrance and never runs off the card; the "collected" line wraps instead of running under it. Settings: the kolam is a faint rosette instead of sitting behind the Edit button and the name. Money: the income line stays between the year switcher and the tiles, and is a smooth curve instead of steps. Home: the apartment towers have lobby doors, lit after dusk. |
| **3.11** | Baseline profile for a faster first launch, predictive back on pages and pop-up sheets, Undo bar instead of "Are you sure?" for deletes and reversals, Mark paid / Undo from overdue notifications. |
| **3.10.9** | About page: tapping the logo now plays a "seal glint" — the seal presses in and springs back, a band of light sweeps the brass, gold rings ripple out and star glints twinkle on the ring — instead of falling petals. |
| **3.10.8** | About page trimmed: removed "Your homes in numbers" and "Your data stays yours"; it now shows the animated logo, version and credits. |
| **3.10.7** | Light theme and 90% display size are the starting look (anyone who never picked one gets them). New **Block screenshots** switch under Security. "Connect Google Drive" button now spans the card so its label is never cut off; all main buttons wrap to two lines instead of clipping. |
| **3.10.6** | Smoother row → tenant page transition: one shared 420 ms curve for every moving part, screens only cross-fade during it, the tenant page appears on the very first frame (no loading placeholder), photo and name glide and cross-fade, rounded corners while moving. |
| **3.10.5** | Units floor plan shows two units side by side on phones (three on tablets), with equal-height tiles. |
| **3.10.4** | Pop-up sheets are now drawn inside the app's own window instead of a separate dialog window, so their bottom buttons always sit above the navigation bar (gesture or 3-button) and the keyboard. |
| **3.10.3** | "Record payment" button only on Home, shrinking to a round button while scrolling; Units and Tenants lists are never covered (use Got paid / swipe right there). |
| **3.10.2** | Long pop-up lists (e.g. "Who paid?" in Record payment) scroll again: every sheet now has a fixed height limit. Device-test build fixes. |
| **3.10.1** | Fixed a crash on opening Home (and tenant pages) when the Today card or tenant tiles were shown: amounts that shrink to fit now support equal-height rows. |
| **3.10** | Tap-a-month Money chart, this year vs last per property, two-pane Tenants on tablets and foldables, haptics, shared-element tenant transitions. |
| **3.9** | Status shapes (✓ ! ◔ clock, dashed square), bolder overdue, TalkBack sentences for rows and charts, layouts that adapt at 200% font. |
| **3.8** | Animated amounts and progress ring, "All rent collected" celebration and "Payment saved" check, skeleton loading, line-drawing empty states. |
| **3.7** | Home "Today" card with filtered lists, one-tap Got paid and swipe actions, redesigned tenant page (photo, quick actions, four tiles), Units as a floor plan. |
| **3.6.1** | Pop-up sheets now always sit flush with the bottom of the screen (no gap above the navigation bar or after the keyboard closes); drag the handle down to close. |
| **3.6** | Redesigned Settings (receipt profile, search, backup card, value badges, theme pictures, separate risky section), new Business details / UPI / Late fee / Meter sheets, shared form kit with save bar and discard check, owner PAN and email on receipts. |
| **3.5** | Verified Google Drive backup (Drive API with checksum check), list of backups on Drive, WhatsApp-style restore on a new phone, Getting started checklist, empty states for Record payment, Units and Money; the Record payment button appears only once there is a tenant. |
| **3.4** | Month-grouped statement, cleaner tenants list with filters, redesigned PDFs with in-app preview (Share / Save / Print), "Hi" in reminders. |
| **3.3** | Rental vs lease, full tenant editing, more documents, parking and vehicles, working Reminders settings, real-time skyline, status-bar fixes. |
| **3.2** | UI/UX audit (fit-to-width amounts, segmented tabs, dark-theme controls) and on-device smart suggestions. |
| **3.1** | Twin-blocks logo, ring seal on receipts and About, "Tenura" under the icon. |
| **3.0** | Phase 3: automatic backup, documents, Remind all, WhatsApp choice. |
| **2.x** | Phase 2: expenses, reports, tax helper, deposit settlement, rent increases, meter bills, UPI QR, late fees. |
| **1.x** | MVP: properties, units, tenants, monthly bills, payments, receipts, reminders. |

</details>

---

## 4.5.0

The first Google Play release (version code 57). It targets Android 16, and About has a **Privacy policy**.

Fixes from the 30 December 2026 UI/UX test.

**Money and receipts**
- A first bill is never due before the move-in date, so a new tenant is no longer overdue or charged a late fee on day one. Bills already saved are corrected too; late fees already charged stay and can be waived.
- An advance is recorded for the next unpaid month, not one already paid. One-tap receipts name the month they settle.
- Reminders for several months name all of them. A part-payment receipt says RECEIVED and shows the balance still due.
- A second identical payment on the same day is questioned first, and an amount over the limit is explained.

**Forms**
- Back, Cancel and swiping down ask before throwing away typed changes. Sheets stay open and say why a save failed. Save scrolls to the first field that needs fixing.
- With the phone held sideways, the field being typed in stays visible above the keyboard.
- The first shared receipt asks whose name goes on it.
- A UPI ID with an ending Tenura doesn't know, such as `ram@ok`, shows a warning instead of "Looks right". It can still be saved.

**Reminders**
- Coming back from WhatsApp asks "Did you send it?". A tenant is marked "Reminded today" only after "Yes, sent", from Home, Tenants, the tenant page and Remind all.

**Reading and reaching**
- Home shows the total owed to you. "Got paid" and "Remind" have names, and are easier to spot on an overdue tenant.
- Better contrast on street headers, shorter headers in landscape, no cut-off labels at 200% text, 48 dp touch areas at every display size, and names on switches and buttons for TalkBack.
- Settings shows the last backup file you saved. An empty app leads with "Add property & units".

## 4.4.1

### Fixed

- App lock asks for authentication when Tenura reopens from the background. Unlocking returns to the previous screen.
- Block screenshots requires authentication to change. When no device credential is available, Settings asks the user to set one up and keeps the switch in its current state.
- The sky band keeps the status icons readable after a fast scroll on Tenants.
- Payments & receipts and Properties & units extend the animated street scene behind the status bar in both themes.

---

## 4.4.0

- **On time without opening the app.** Nightly backups and 9 AM rent notifications used to wait for Android's daily job, which an idle phone can hold for hours, so they often ran only when the app was opened. Tenura now also sets alarms Android allows during Doze: about **9 AM** (bills, overdue and agreement notifications) and about **2 AM** (backup). They're set again after a restart, an app update or a time-zone change. Each job still runs once a day: notifications aren't repeated, and a backup that already succeeded in the last 18 hours isn't redone. Opening the app no longer pushes tonight's backup back.
- **Let Tenura run on time:** while Android's battery setting is holding Tenura back (*Optimized* or *Restricted*), Settings › Backup explains it and opens App info, where Battery › **Unrestricted** lets everything run on time. Some phone brands (Xiaomi, Oppo, Vivo, Samsung's sleeping apps) are stricter still.
- **Tap to pay in reminders:** WhatsApp never makes `upi://` tappable, so reminders can now carry an https link to a tiny static page (`paylink/index.html`, free on GitHub Pages) that opens the tenant's UPI app with payee, amount and note filled in. Set `tenura.payLinkBase` in `gradle.properties` once it's hosted; until then reminders show the UPI ID as before.
- **Security:** turning App lock or Block screenshots on or off asks for your fingerprint, face or screen lock.
- **Lock screen:** shows just "Tenura".

---

## 4.3.1

**Fixed:** editing the UPI ID crashed the app. While characters were deleted, the live QR preview could redraw with a half-typed ID before the sheet noticed it was no longer valid. The preview now uses only the checked ID, and building a UPI link while drawing can no longer fail.

---

## 4.3.0

**Settings › Backup, redesigned.** "Backup" and "Backup files" are now one **Backup** section:
- **Status line** at the top answers "am I safe?": green "Your records are backed up · Last backup today, 2:05 AM · checked on Google Drive"; amber for no backup yet, nightly off, first backup pending or a backup older than 3 days; red when Google Drive is paused or the last backup didn't finish.
- **Google Drive card:** an On / Off / Paused / Not connected pill; first time, three short reasons and one **Connect Google Drive** button; once connected, the account with **Change**, the **Back up every night** switch, then **Back up now** and **Backups (N)** side by side. When paused, the main button is **Reconnect**.
- **Backup file card:** **Save a backup file**, a **Save a file every night** switch (you pick the file each time you turn it on) with the last saved time, and **Restore from a file**.
- Nightly backup goes to one place: turning on "every night" in one card switches it off in the other, and the cards and a message say so.
- **Backups on Google Drive** opens as a sheet: each backup's time, size and tenants, a Restore button with a confirm step, and a reminder that restoring replaces the phone's records.

---

## 4.2.3

- **Crash reports:** if Tenura ever closes unexpectedly, the next time it opens it offers **Share report** / **Copy report** (phone model, Android version, app version and the error), so testers without Android Studio can send it. Nothing leaves the phone unless shared.
- **Reminder previews** (Settings › Reminders, Remind all) fill the whole width, like a real chat bubble.
- **Home and Money:** the ⓘ (How totals work) now flows with the text, sitting right after the last word when the line wraps.
- **Payments & receipts:** a lighter, smaller tuning mark on the Filters button.
- **Birds:** the flock now flies in a loose V across the whole sky, entering and leaving beyond the edges with a soft fade; each bird has a real wing shape, its own gentle rise and fall, and a natural rhythm of a few wingbeats then a glide. Farther birds are smaller and paler.

---

## 4.2.1

**Clear reasons when Google Drive won't connect.** Before, choosing an account and getting nothing back only said "Google Drive wasn't connected".
- The app now reads Google's answer and says why: setup not registered (code 10), screen closed, no internet, or Google Play services trouble.
- For a setup problem it shows **this build's exact package name and signing SHA-1**, with **Copy details**, so you can paste them into Google Cloud › Clients › Android. Debug (Android Studio) and release builds have different SHA-1s.
- 4.2.2: for Google code 8 the message adds Google's own wording (for example "Developer console is not set up correctly") and also shows the package and SHA-1.
- The same reasons appear in the Reconnect prompt, and are logged under the tag `TenuraDrive` (Logcat).

---

## 4.2.0

**Payments & receipts: roomier filters.**
- Under the search box: the payment count in bold with "₹… received" beneath (reversed payments not counted), and a 44 dp **Filters** button with a tuning icon and a brass badge showing how many filters are on.
- Active filters appear as chips under it (property, status, dates); tap one to remove it, or **Clear all**.
- The filter sheet is laid out in sections. **Property:** chips to pick directly (no extra pop-up). **Status:** All / Recorded / Reversed tabs. **Date:** Any time, This month, Last month, Last 3 months, This financial year, or From/Through dates.
- The sheet's button shows the live result, "Show 12 payments". **Reset all filters** sits at the bottom when anything is on.

---

## 4.1.0

**Google Drive reconnect, found and fixed in one tap.** While the Google Cloud app is in *Testing*, Google withdraws Drive permission after about 7 days, which used to pause nightly backups silently until the owner dug into Settings.

- **Found early:** each time the app is opened (at most every 30 minutes), it quietly asks Google whether Tenura still has access. Google shows nothing for this check. The nightly backup also flags it if it finds permission gone.
- **One-tap prompt:** if access is gone, a "Reconnect Google Drive" card appears over whichever screen is open (never on the lock screen or Welcome tour). It shows when the last backup was and which account it uses. **Reconnect** opens Google's own confirmation; once allowed, the missed backup runs straight away ("Google Drive reconnected · backing up now"). **Later** hides it for 12 hours.
- **Notification:** a nightly run that can't back up now says "Google Drive backup paused · Tap to reconnect" and opens straight into the prompt.
- **Settings › Automatic backup** shows "Paused · reconnect Google Drive" with the last backup date, and the main button becomes **Reconnect and back up**.
- If access comes back on its own, the app resumes and catches up without asking.

---

## 4.0.0

**The app is now Tenura – Rent, beautifully kept.** It's no longer tied to one business: any owner can use it with their own name on receipts.

- **New name everywhere:** launcher label "Tenura", the lock screen, the Welcome tour, About ("Rent, beautifully kept."), PDF footers ("Made with Tenura"), backup files and sample papers.
- **New app ID:** `com.tenura.app` (the code package was renamed to match). Android treats Tenura as a new app, so it installs alongside an older build instead of updating it. To move records, export a backup file from the old app (Settings › Backup files) and restore it in Tenura. Backups made before the rename (`shivashree.db` inside, or `shivashree-backup-…` on Drive) are still recognised.
- **Google Drive sign-in:** the Android OAuth client is tied to the package name. Create a new Android OAuth client in Google Cloud for `com.tenura.app` with your signing certificate's SHA-1 before testing Drive backup.
- **Release signing:** the environment variables are now `TENURA_RELEASE_KEYSTORE` and `TENURA_RELEASE_PASSWORD_FILE`; the key alias defaults to `tenura-release`. To sign with an existing key under another alias, set `TENURA_RELEASE_KEY_ALIAS`.
- **Fresh installs start without a business name** and with receipt prefix `RCPT` (`RCPT/2026/0001`). The receipt profile checklist asks for the name first; until it's set, receipts and statements print "Your business name" so it's obvious, and WhatsApp messages simply sign off without a name. Once a name is saved it can be changed but not cleared.
- **Sample data:** the sample properties are now *Lakeview Residences*, *Maple Court Villa* and *Skyline Heights*.

---

## 3.19.0

**WhatsApp messages rewritten.** Every reminder now uses WhatsApp's own styling (*bold*, _italic_, ```monospace```) and short blocks, so the key facts stand out and nothing sits in brackets:

```
Hi Ramesh 🙏

This is a gentle reminder that your rent is pending.

📅 Month: *November 2026*
🏠 House no.: *A-203*
💰 Amount due: *₹18,500*

Kindly pay at your earliest convenience.

💳 *Pay by UPI*
Pay with GPay, PhonePe, Paytm or any UPI app to:
UPI ID: ```lakeview@okhdfcbank```
Payment note: _Rent Nov 2026 A-203_

Thank you,
*Tenura*
```

- **House number** has its own labelled line instead of sitting in brackets after the month.
- **UPI:** the UPI ID appears once, in monospace so it's easy to copy, with the payment note to add. The raw `upi://pay?…` link is no longer pasted into the text: WhatsApp doesn't make it tappable, so it only added clutter. The pay link still travels in the QR image ("Share QR with reminder"), and that message now says "Scan the QR code above".
- **Firm reminders** state the days overdue and the 3-day ask in bold, with the same labelled facts.
- **Receipts, statements and settlements** are shared with a matching caption (receipt number, amount, month and house number on labelled lines).
- **Previews** in Settings › Reminders, Remind all and the Welcome tour show the bold, italic and monospace text as WhatsApp will.
- **Share address** on Properties & units now works with just an address (a map pin adds the directions link), and the message is styled the same way.
- **Tenants tab:** the rangoli on the doorstep is gone.
- **Business profile hero (Settings):** shows the full letterhead, with every address line, "Ph:" and "Email:", exactly as the receipt prints it.

---

## 3.18.0

**Edge-to-edge skies, a full road, and labelled contact details on receipts.**
- **True edge-to-edge:** every hero's sky now starts at the very top of the screen, so the gradient, stars, sun and moon run behind Android's clock and battery icons with no band or seam. Once a hero scrolls up past the status bar, a band of the same sky fades in behind the icons so cards never slide under them. On Units and Tenants, the sticky chips and search bar stop just below the status icons.
- **Time of day on every header:** the smaller teal headers (Move out, Remind overdue tenants) now share the heroes' live sky, with a quiet street of two slim towers and a lamp at the far right.
- **Full road:** the street and its brass edge now run the full width of every hero instead of fading out on the left.
- **Tenant page:** the rangoli in front of the tenant's door is gone.
- **Dark theme:** the sky is dimmed and the buildings sit in a calmer evening tone, the sun's glow is softer, and windows and lamps glow a little more. Midday heroes no longer glare on a dark page, and white text stays readable at every hour.
- **Property address:** the address on Properties & units is now a small card with a brass pin badge, a "PROPERTY ADDRESS" label, the first line in bold with the rest beneath, and "Pinned on map" when there's a map pin. Directions and Share sit along the bottom as two even buttons. Press and hold the address to copy it.
- **Receipts and statements:** the letterhead labels the contact details as "Ph:", "Email:" and "Pin:" (for example "Bengaluru, Pin: 560011"). This applies to the receipt preview, receipt PDFs, statements, reports and the preview in Business details.

---

## 3.17.0

**One finish for every button, message and form error.**
- **Buttons:** every second action now uses the same button as Cancel in pop-up sheets: white with a hairline outline, the same height and corners as the main teal button, a slight press dip and a haptic tick. That includes Discard, Choose photo or PDF, Renew, Meter bill, Pick on map, Directions, Skip and Pause, the backup options, and Save or Print on the PDF preview. Actions that delete or settle something use a red outline and a firmer tick: Move out, Delete property, Delete unit, Delete expense, Erase sample data and Remove automatic increase.
- **Text links:** links such as View all, Change, Remove pin and Clear filters share one style. They're at least 48 dp tall and give a haptic tick.
- **Messages:** short notices such as "Saved", "Couldn't create the statement" or "No camera app found" now use the app's own dark message bar with a brass edge, instead of Android's grey toast. Each screen's own message bar uses the same style. The bar stays up when the screen changes.
- **Discard changes?:** the dialog is now a centred card with an edit mark. "Keep editing" is the main button, so a slip doesn't lose your work.
- **Form errors:** a field's error shows as a small warning mark with the reason in the app's red. A form that can't be saved shows a soft red banner. TalkBack reads both as they appear.
- **Payment history filters:** filters are now pills showing the current choice with a chevron, for example "Status · Reversed", and they are highlighted while filtering.
- **Small touches:** segmented tabs and suggestion chips now give a haptic tick, and suggestion chips dip slightly when pressed.

---

## 3.16.0

**One street, six views.** The heroes on Home, Money, Units, Tenants and Settings, and on each tenant's page, now share one look:
- the same time-of-day sky, with the sun or moon where the clock puts it and stars at night;
- the same distant buildings and pavement with a brass edge;
- teal buildings with brass trim and warm lit windows.

Only the subject changes, and the picture always sits on the right, clear of the text.

- **Same height everywhere.** Every one of these heroes is 300 dp below the status bar, so switching tabs never makes the header jump. The heading sits at the top, the key figures at the bottom, and the picture in between. Only the largest system text sizes make a hero taller.
- **Home:** the neighbourhood, with two towers with lit lobbies, a house and a street lamp. The collection ring moves to the top right, beside the greeting.
- **Money:** the year's income drawn as a gold line rising over the street. It draws itself when the screen opens, and a dot pulses at the latest month. It replaces the olive and khaki blocks. The year switcher now sits beside the title.
- **Units:** your building with the front wall cut away. Every let flat is a warm, furnished room; vacant flats are dark with dashed outlines. The lights come on floor by floor.
- **Tenants:** a doorstep row with three doors, each with a toran, plus diyas on the step (one per tenant, up to seven). (The rangoli was removed in 3.19.) The hero also shows how many properties and agreements there are, and how many tenants are paid up this month.
- **Settings:** your office front, with the business name on a brass signboard that catches the light, a striped awning and a lit shopfront. It replaces the faint kolam. The hero shows one line with your area, such as "Jayanagar, Bengaluru". The full address stays in Business details. The receipt-profile checklist moves to its own card just below the hero.
- **Tenant page:** the tenant's own front door, with the unit number on a brass nameplate:
  - **Paid:** the door stands open, with lamps, diyas and a rangoli.
  - **Due:** the door is ajar.
  - **Overdue:** the door is shut and only the porch lamp is on.
  - **Moved out:** padlock and a swinging "TO LET" board.

  A rent status badge now sits above the agreement timeline.
- **"How totals work"** is now a small ⓘ beside the main figure on Home and Money.
- **Motion:**
  - When a hero first appears, its buildings rise from the street and the windows light up one by one.
  - After that, motion stays slow: a few windows switch on and off, lamps glow, diya flames flicker, the doors move in the breeze, the toran sways and birds cross the sky by day.
  - Everything stays still when the phone's "Remove animations" setting is on.

---

## Earlier releases

Tap a version to expand it.

<details>
<summary><strong>3.15.6</strong></summary>

Home and Money share a taller hero layout. Units and Tenants share a compact layout, and profile heroes grow with their content. Period controls stack on narrow screens and at larger text sizes.

</details>

<details>
<summary><strong>3.15.5</strong></summary>

Units, Tenants and Settings use the shared time-of-day sky behind the Android status bar. Their existing artwork animates below it.

</details>

<details>
<summary><strong>3.15.4</strong></summary>

Home and Money share the same time-of-day sky gradient behind the status bar and hero.

</details>

<details>
<summary><strong>3.15.3</strong></summary>

- Money uses Collection Skyline. Apartment windows light up below the Android status bar, and a continuous teal gradient runs behind the system icons.
- The sample portfolio covers the full previous financial year and the current year to date, with three properties, 17 units, 15 tenants, viewable sample papers, a map pin, and more payment, billing and move-out examples. To reload the new sample portfolio, use **Erase sample data**, then **Explore with sample data** on an otherwise empty app.

</details>

<details>
<summary><strong>3.15.2</strong></summary>

Properties & units shows addresses in a dedicated multiline block. When adding or editing a property, use **Pick on map** to save the entrance separately from the manual address. **Directions** opens the exact pin and **Share location** includes its link in a message you can send to a tenant.

</details>

<details>
<summary><strong>3.15.1</strong></summary>

Home uses one sky gradient across the hero and Android status bar. PDFs use clearer word spacing and separate the date from its label in the letterhead.

</details>

<details>
<summary><strong>3.15.0</strong></summary>

- Unit setup includes studio apartments, duplexes, penthouses, villas, row houses, independent floors, single rooms and 5+ BHK units.
- The tenant hero shows the diya and rangoli above the summary cards. Settings has a multiline business address and clearer backup controls. The receipt preview and PDF use the multiline address too.
- Tenant reminders can share a branded UPI QR image with a caption, or open a prefilled text reminder. The recipient can scan the QR or pay using the displayed UPI ID. Opening a UPI link in a chat depends on the messaging client.
- About places the credits farther down and the version in the footer.

</details>

<details>
<summary><strong>3.14.6</strong></summary>

Units, Tenants and Settings use full-width heroes. Their sky extends behind the status bar, and their artwork and controls sit below it.

</details>

<details>
<summary><strong>3.14.5</strong></summary>

Home and Money extend the sky behind the status bar. Animated details, scrolling content and controls stay below it.

</details>

<details>
<summary><strong>3.14.4</strong></summary>

Uploaded papers appear above the tenant checklist. Gentle is the default reminder style. Home and Money keep their animated artwork below the status bar, and the Home and Tenants doorways have square tops. The tenant hero’s unit plate fits the full label.

</details>

<details>
<summary><strong>3.14.3</strong></summary>

The tenant’s Papers tab groups documents by type. Share, Open in…, Rename and Delete are all visible in the document preview.

</details>

<details>
<summary><strong>3.14.2</strong></summary>

Settings opens with the business profile and search bar. The Backup section sits directly above Security.

</details>

<details>
<summary><strong>3.14.1</strong></summary>

Settings › Backup offers **Connect Google Drive** and **Back up to a file** together. The second button opens the file picker for nightly backups. Once Drive is linked, **See backups** opens its management controls.

</details>

<details>
<summary><strong>3.14</strong></summary>

- **Money › Payments & receipts.** Find any receipt, including reversals, by receipt number, transfer reference, tenant or exact amount. Filter by property, payment status and inclusive dates. Tap a result to open the existing receipt and its PDF actions.
- **Duplicate transfer warning.** Record payment and Got paid show the existing receipt when a UPI or bank reference was already used. The check spans both transfer modes and is case-insensitive. It ignores blank references and reversed payments. Choose **Record anyway** to confirm an intentional entry.
- **Clearer totals.** Home shows collections allocated to the selected month's bills. Money groups receipts by payment date, counts amounts recovered from deposits and deducts returned advances. Its month detail agrees with its chart and lists any returned advance.
- **Actions next to the record.** The tenant's balance offers **Got paid** when money is owed. Agreements near expiry offer **Renew** on the agreement tile.
- **Easier recovery.** Settings puts the latest verified Drive backup, backup actions and **Restore from file** together. The first-run Home screen also offers local restore. Both explain which records will be replaced before restoring.

[3.14 build and test log](qa/gradle-3.14-verification.log) · [APK verification](qa/apk-3.14-verification.txt)

These links record paths from the original evidence archive, which is absent from this checkout.

</details>

<details>
<summary><strong>3.13</strong></summary>

- Welcome keeps its controls reachable on short screens and waits until Home to request notification permission. Owners who decline can enable notifications in Android Settings.
- Mark paid from a notification calculates and records the remaining balance in one transaction. Simultaneous taps can create only one payment for that balance.
- Restore validates the database before replacing local records. Restoring an older backup on the same phone keeps the highest receipt counter available there. Moving the device clock back also keeps the last issued sequence.
- The Undo bar preserves a newer deletion while an earlier Undo finishes. Pending notification links survive Activity recreation, and the screenshot preference is applied before the first frame.
- The receipt and its PDF share the same breakdown labels. Got paid explains when it opens the PDF preview.

See [release verification and open checks](FINDINGS.md).

</details>

<details>
<summary><strong>3.12</strong></summary>

**Animated welcome slides.** Each of the four slides plays a short story, about two seconds, when it comes into view, then holds still. Swiping back replays it.

1. **Homes.** A glowing brass pen traces the property card. The unit tiles pop in and the percentage counts up. The cards behind rise up, then the chips.
2. **Who has paid.** ₹0 counts up to ₹3,78,500 as the ring sweeps round and the status bar fills in its colours. Then Ramesh's overdue row slides in and pulses softly twice.
3. **Receipts.** The receipt prints out of a slot, tilts, and the PAID stamp lands with a bounce, a ring of ink and a light haptic tick. A paper-plane copy then flies off along a dotted trail and "Sent to Ramesh on WhatsApp" appears.
4. **Reminders.** A brass clock ticks to 9:00 and the notification drops in. Typing dots appear, then the reminder arrives and its double tick turns blue. The agreement pill flips down like a calendar page.

Across all four slides:
- **Behind the slides:** the real time-of-day sky, with stars at night. While you drag between slides, the cards and chips behind each picture lag behind it, and the sky drifts slowly.
- **Text:** the title rises word by word, and the active dot fills like a progress bar.
- **Get started:** the button glows softly. Tapping it plays a short burst of warm light, then Home opens.
- **"Remove animations" on (and UI tests):** every slide shows its finished picture at once.

The timing is in `domain/WelcomeStory.kt` and unit tested (`WelcomeStoryTest`); `OnboardingUiTest` checks the finished pictures.

</details>

<details>
<summary><strong>3.11</strong></summary>

- **Faster first launch and smoother first transitions (baseline profile).**
  - `app/src/main/baseline-prof.txt` lists the app's startup and most-used screens, and `androidx.profileinstaller` installs it, even for APKs that don't come from the Play Store.
  - Android compiles that code when the app is installed instead of interpreting it the first few times, so the first launch, first scroll and first tenant transition don't stutter.
  - It only works in **release** builds. Debug builds always run slower, so judge smoothness on a release build.
- **Predictive back (Android 14+).**
  - Swiping back now shows where you'll land. The current page slides partway to reveal the one underneath, and the tenant page shrinks back towards its row. Let go to go back, or swipe back in to stay.
  - Pop-up sheets follow your finger as well: they shrink slightly and lean away from the edge you swipe from.
  - Swiping back on a sheet with unsaved changes still asks "Discard changes?".
  - On a main tab, the system shows its "back to home" preview.
  - On older Android versions, Back works as before.
- **Undo instead of "Are you sure?".**
  - These actions now happen at once and show a dark *"… deleted · Undo"* bar for about 8 seconds:
    - deleting an expense, a property, a unit or a document;
    - reversing a payment, which still asks for the reason first.
  - The bar sits above the bottom bar and follows you to the previous screen.
  - Undo puts things back exactly as they were:
    - a restored property gets its expenses linked again;
    - a restored document is the same file, which isn't erased until the bar goes away;
    - a payment whose reversal is undone keeps its original receipt number.
  - Erasing sample data and restoring a backup still ask first, because they change too much to undo.
- **"Mark paid" on overdue notifications.**
  - With up to 6 overdue tenants, each gets their own notification in the daily summary, with **Mark paid** and **Remind** buttons.
  - **Mark paid** records the tenant's whole balance as it stands when you tap, in the way they usually pay, dated today, with the next receipt number, without opening the app. The notification then changes to *"Recorded ₹12,000 from Ravi · Receipt RCPT/2026/0012"*, with **Undo** and **View receipt** buttons.
  - Safety:
    - Android asks you to unlock the phone before either button works.
    - The lock screen hides names and amounts.
    - A tenant who has paid in the meantime gets *"Nothing to record"*, never an advance.
  - **Remind** opens the tenant's page.
  - With more than 6 overdue tenants you get only the summary, with *Remind all*.

</details>

<details>
<summary><strong>3.10</strong></summary>

- **Tap a month on the Money chart.**
  - Each month's bars are a button. Tapping one highlights it and opens that month underneath: money in, money out and net, then every payment (tenant, unit, date, mode; reversed ones struck through) and every expense (tap to edit).
  - Tap the month again or *Close* to fold it away.
  - TalkBack reads each month as its own button.
- **This year vs last year.** The Money overview opens with a line like "Collected ₹4.2L this year, ₹38k more than this time last year".
  - While a year is still running it compares like for like: 1 April to today against 1 April to the same day last year.
  - Below the line, each property shows its total and a ▲ / ▼ change (or *new*).
- **Tablets and foldables.** From 600 dp wide (a tablet, an unfolded foldable, a big phone on its side), Tenants shows the list on the left and the tenant's page on the right. The chosen tenant is outlined. Got paid, receipts, documents and editing work from the right-hand pane.
- **Haptics.**
  - A light tap on Save and other main buttons, switches, chips and chart bars.
  - A firmer buzz on destructive confirmations: erase, reverse, move out, discard changes.
  - The phone's *Touch feedback* setting still applies.
- **Shared element transitions.** Opening a tenant from Home or Tenants grows their row into the tenant page: the card becomes the page header while the avatar and name fly into place, and Back plays it in reverse. With *Remove animations* on, pages switch normally.

</details>

<details>
<summary><strong>3.9</strong></summary>

- **Status shapes, not just colours.** Every status has its own shape wherever it appears:
  - **✓** in a circle for paid;
  - **!** in a triangle for overdue;
  - **◔** half-filled circle for part paid;
  - a clock for due;
  - a dashed square for vacant.

  The shapes appear in status pills, tenant rows, unit tiles, the units bar legend, filter chips and month cards in the statement. People who can't tell red from green can still read every status.
- **Overdue stands out.**
  - The overdue pill is solid deep red with bold white text (e.g. "Overdue 12 days").
  - Tenant rows show "12 days late" in bold.
- **TalkBack labels.**
  - Tenant rows and *Needs attention* rows read as one sentence ("Ramesh Kumar, A-203, Residency A. Overdue by 12 days, ₹18,500 due.").
  - Charts are described in words: the collection trend month by month, money in and out by month, the units bar ("14 units: 9 paid, 2 due soon…"), the progress ring, the Units progress bar and the agreement timeline.
  - The Today tiles, tenant-page tiles and quick actions are each announced as one item.
- **Largest system font (200%).** Layouts change instead of cutting text off:
  - Today tiles, tenant-page tiles and *Needs attention* rows stack.
  - The tenant page's action buttons wrap onto two lines.
  - Unit tiles drop to 2 per row (1 on narrow phones).
  - Save bars put their buttons under the status line.
  - Tenant names get 2 lines.
  - The bottom bar shows only the current tab's label; every icon keeps its name for TalkBack.
  - Segmented controls grow with the text, and fixed-height buttons became minimum heights.

</details>

<details>
<summary><strong>3.8</strong></summary>

- **Numbers that move.**
  - Home's collected amount counts up when Home first opens.
  - Balances on Home, Tenants, Units and the tenant page count up or down when they change, for example right after *Got paid*.
  - A brass **progress ring** next to the collected amount fills smoothly to this month's percentage.
- **Celebration moments.**
  - The first time Home sees the month fully collected, a short brass shimmer runs across the header and a card says **"All rent collected for December"**. It shows once per month.
  - After saving a payment, the receipt opens with a **"Payment saved"** check that draws itself, then fades.
- **Skeleton loading.** Home, Tenants, Units, Money and the tenant page show soft grey placeholder shapes with a slow light sweep while data loads, instead of a blank screen.
- **Empty-state drawings.** Every empty screen has its own small line drawing in the twin-blocks style:
  - a sunrise for a brand-new app;
  - a "+" window for units;
  - a new arrival for tenants;
  - coins for Money;
  - a receipt for payments;
  - a plot marker for properties;
  - a check for "all clear";
  - a magnifier for a search with no matches.
- With the phone's **Remove animations** setting on, all of these appear in their final state without moving.

</details>

<details>
<summary><strong>3.7</strong></summary>

- **Today card on Home.** The first card says what needs doing now, for example "2 overdue · 1 due this week · 1 agreement ending". Each number opens Tenants already filtered to exactly those people (new filters: *Due this week* and *Agreement ending*).
- **Got paid in one tap.**
  - A ✓ button sits next to each tenant in *Needs attention*.
  - Swipe a tenant **right** on Home or Tenants for *Got paid*, or **left** to send the WhatsApp reminder.
  - The sheet fills in the whole balance and the tenant's usual payment mode, so saving is one more tap. It then opens the receipt and can share it straight away.
  - Part payments, other dates and notes still use the full form, which is one tap away.
  - TalkBack users get the same two actions from the row's actions menu.
- **Tenant page redesign.**
  - The tenant's photograph (from Papers) or initials, with name, unit, property and phone.
  - A row of quick actions: **Call · WhatsApp · Remind · Got paid · Statement**.
  - Four tiles: **Unit**, **Rent**, **Balance** (tinted by status, counting down when a payment comes in, with *Show UPI QR*) and **Agreement** (end date, days left, highlighted when renewal is close).
- **Units as a floor plan.**
  - Each building is drawn floor by floor, top floor first, with units side by side.
  - Each tile is tinted by status and shows the tenant's first name (or *Vacant*) and what's due.
  - Floors come from the unit's floor field, or are read from the number (401 → 4th floor, A-203 → 2nd, G01 → ground).
  - Houses and units without a floor sit in one row.

</details>

<details>
<summary><strong>3.6</strong></summary>

- **Redesigned Settings.**
  - **Receipt profile** meter in the top card ("3 of 4") with a button for each missing item.
  - **Search settings** box: everyday words work, such as "penalty", "gpay" or "dark".
  - Backup status card near the top, with **Back up now** and **See backups**.
  - Rows show their current value ("Not set", "On", the next receipt number).
  - Theme choices drawn as small pictures, and display size as "Aa".
  - "Restore from backup file" sits in a separate red-outlined section.
- **Business details:**
  - live receipt-header preview;
  - street, PIN code and city (city fills in by itself for major city PINs);
  - +91 phone;
  - optional **email** (spots typos like `@gmail` or `@gmial.com`);
  - optional **owner PAN**, printed on receipts and statements so tenants can claim HRA.
- **UPI ID:**
  - tap your bank or app's ending (@okhdfcbank, @ybl, @paytm…);
  - "Looks right · HDFC Bank via Google Pay" check;
  - live QR preview;
  - **Check it with ₹1**, which opens your UPI app to pay yourself ₹1.
- **Late fee:**
  - on/off switch;
  - quick amounts;
  - grace days with − / +;
  - a worked example for this month (due → grace → fee date).
- **Meter rates** show units (per kWh, per kL) and an example bill.
- **One form style everywhere:**
  - fields with help text and counters;
  - green ticks when right;
  - errors only after you leave a field, with a one-tap fix where possible;
  - large deposits and lease amounts spelled out in words.
- **Save bar on every Settings sheet:** shows "2 changes" or "Fix 1 field to save", and Save stays off until there's something valid to save. Swiping a sheet away with unsaved changes asks **"Discard changes?"**

</details>

<details>
<summary><strong>3.5</strong></summary>

- **Backups that are confirmed online.** Automatic backup now uploads straight to Google Drive through the Drive API.
  After every upload the app asks Drive for the checksum (MD5) and size of the stored file and compares them with the
  copy it made on the phone. Only when they match does Settings say **"Backed up to Google Drive · verified"**.
- **See what's on Drive.** Settings › Automatic backup › **See backups on Google Drive** lists every backup stored
  there, with date, size, number of tenants and the phone it came from, and can restore any of them.
- **Restore on a new phone, like WhatsApp.** On a fresh install, Home shows **"Moving from another phone?"**. The
  app finds the latest backup on your Google Drive and brings everything back: properties, tenants, payments,
  receipts and documents.
- **Getting started checklist** on Home for new owners: add a property, first tenant, phone number for receipts,
  UPI ID and Google Drive backup. It ticks itself off and can be hidden.
- **Better empty states.** The **+ Record payment** button stays hidden until there is a tenant. "Record payment" with no tenants now says so and offers "Add tenant". A property with
  no units offers "Add units". The Money overview explains what will fill the chart instead of showing empty bars.

</details>

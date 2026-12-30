# Test cases — Tenura (v4.0.0)

> **Automated tests in the v4.0.0 inventory**
>
> **439 total** · 265 JVM unit tests · 174 on-device tests

**Legend** · ✅ Automated · 🖐 Manual check before release

## Quick index

| Area | Jump to |
| --- | --- |
| **Core rules** | [Money & receipts text](#1-money--receipts-text-moneytest-amountinwordstest) · [Monthly billing](#2-monthly-billing-billingenginetest-rentrepositorytest) · [Balances, allocation, status](#3-balances-allocation-status-ledgerandstatustest-portfoliotest) · [Validation](#4-validation-validationandreceiptstest) · [Receipts & reminders](#5-receipts--reminders-validationandreceiptstest-rentrepositorytest) · [Data integrity](#6-data-integrity-rentrepositorytest) |
| **Screens and accessibility** | [Appearance](#4d-appearance-appearancetest-palettecontrasttest-screensuitest) · [Screens](#7-screens-screenstatetest-screensuitest) · [Navigation & Settings polish](#16-navigation--settings-polish-tabnavigationtest-screensuitest) · [Readability and accessibility](#24-readability-and-accessibility-statuscuestest-accessibilityuitest) · [Edge to edge, dark heroes and labelled receipts](#35-edge-to-edge-dark-heroes-and-labelled-receipts-318) |
| **Payments and backup** | [Statement, tenants list, PDFs](#19-statement-tenants-list-pdfs-statementviewtest-statementandpdfuitest) · [Google Drive backup, new-phone restore, app states](#20-google-drive-backup-new-phone-restore-app-states-drivebackuptest-setupchecklisttest-backupandstatesuitest) · [Google Drive reconnect](#38-google-drive-reconnect-41) · [Payment filters](#39-payment-filters-42) · [Backup section](#40-backup-section-43) · [On time, tap to pay, security](#41-on-time-tap-to-pay-security-44) |
| **Release verification** | [Release hardening](#31-release-hardening-313) · [Security and street headers](#42-security-and-street-headers-441) · [Manual QA checklist](#8-manual-qa-checklist-real-phone-before-going-live) |

## 1. Money & receipts text (MoneyTest, AmountInWordsTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 1.1 | Format 18,500 / 1,25,500 / 1 crore | `₹18,500`, `₹1,25,500`, `₹1,00,00,000` (Indian grouping) | ✅ |
| 1.2 | Paise and negatives | `₹18,500.50`, `₹0.05`, `-₹9,000` | ✅ |
| 1.3 | Parse "18500", "18,500", "₹ 18,500", "18500.5" | correct paise | ✅ |
| 1.4 | Reject "", "abc", "-500", "12.345", 11-digit amounts | null | ✅ |
| 1.5 | Amount in words: 18,500 / 1,25,500 / 1 crore 2 lakh / 100 crore | "Rupees Eighteen Thousand Five Hundred Only" etc. | ✅ |
| 1.6 | Teens, hundreds, zero, paise | correct words | ✅ |

## 2. Monthly billing (BillingEngineTest, RentRepositoryTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 2.1 | Lease billed from billing-start to current month | one charge per month, rent+maintenance, due date = due day | ✅ |
| 2.2 | Billing-start earlier than lease start | starts at lease start month | ✅ |
| 2.3 | Running twice / app opened many times | no duplicate charges (also enforced by unique DB index) | ✅ |
| 2.4 | New month arrives | missing months are caught up | ✅ |
| 2.5 | Move-out on 25 Nov | billed through November only | ✅ |
| 2.6 | Future lease | nothing billed yet | ✅ |
| 2.7 | Due day 31 in Feb / Apr, leap year | clamped to 28/29/30 | ✅ |
| 2.8 | Year boundary Dec → Jan | continuous | ✅ |
| 2.9 | Renewal with new rent | old bills unchanged, new months use new rent | ✅ |

## 3. Balances, allocation, status (LedgerAndStatusTest, PortfolioTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 3.1 | Balance = opening + charges − payments | correct | ✅ |
| 3.2 | Reversed payment | ignored in balance, kept in statement | ✅ |
| 3.3 | ₹25,000 against ₹2,000 opening + Oct + Nov | applied oldest-first | ✅ |
| 3.4 | Overpayment | becomes advance; status Paid "Advance ₹500" | ✅ |
| 3.5 | Unpaid past due date | Overdue with correct days late | ✅ |
| 3.6 | On the due date itself | still Due soon; overdue next day | ✅ |
| 3.7 | Partly paid before due date | Part paid | ✅ |
| 3.8 | Previous pending amount | overdue immediately | ✅ |
| 3.9 | Statement order & running balance | chronological; charge before same-day payment | ✅ |
| 3.10 | Month summary expected/collected/% | uses allocated amounts | ✅ |
| 3.11 | Status counts, needs-attention order | overdue (most days) → part paid → due soon | ✅ |
| 3.12 | Moved-out tenant | history kept, unit shows Vacant | ✅ |
| 3.13 | Orphan records (missing property/unit) | ignored safely, no crash | ✅ |
| 3.14 | Empty portfolio | welcome state, 100% for empty month | ✅ |

## 4. Validation (ValidationAndReceiptsTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 4.1 | Phone formats (+91, spaces, leading 0) | normalised to 10 digits | ✅ |
| 4.2 | Invalid phones (short, starts with 5) | rejected | ✅ |
| 4.3 | Valid lease form | typed values, name whitespace cleaned | ✅ |
| 4.4 | Empty form | every missing field reported | ✅ |
| 4.5 | End date not after start; billing before lease | field errors | ✅ |
| 4.6 | Payment: empty, zero, no date, future date, cheque without number | errors | ✅ |
| 4.7 | UPI without reference, cash | allowed | ✅ |

## 4b. Typing experience (InputFormatTest, ScreenStateTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 4b.1 | Amount typed as "18,500", "₹ 18500.5", "007", ".5", "12.3.4" | cleaned to 18500 / 18500.5 / 7 / 0.5 / 12.34 | ✅ |
| 4b.2 | Amount shown while typing | 1,25,000 (Indian grouping); cursor never lands inside a comma | ✅ |
| 4b.3 | Phone pasted as "+91 98765 43210" | stored 9876543210, shown "98765 43210" | ✅ |
| 4b.4 | Fixing one field in Add tenant | only that field's error disappears | ✅ |
| 4b.5 | Deposit "2 months" chip, due-day chip | fill the form correctly | ✅ |

## 4c. Adding units (UnitPlannerTest, ScreensUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 4c.1 | Floors 1–4 × 3 units, "101" style | 101…103, 201…, 403 (12 units) | ✅ |
| 4c.2 | Ground floor + prefix "A-" | A-G01, A-G02, A-101 … | ✅ |
| 4c.3 | "1A, 1B" and running "1, 2, 3" numbering | correct labels | ✅ |
| 4c.4 | Next-number suggestion | A-101→A-102, G09→G10, 1B→1C | ✅ |
| 4c.5 | Sheet: increase floors, remove a unit, save | count updates live; removed unit not saved | ✅ |
| 4c.6 | One by one: type A-101, tap + | field becomes A-102; both saved | ✅ |
| 4c.7 | Units that already exist | shown as "exists", skipped | ✅ |
| 4c.8 | Settings: next receipt number | RCPT/2026/0043 after 42; resets in new year | ✅ |

## 4d. Appearance (AppearanceTest, PaletteContrastTest, ScreensUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 4d.1 | Theme System / Light / Dark | System follows the phone; Light/Dark override it | ✅ |
| 4d.2 | Display sizes | exactly 100%, 90%, 85% | ✅ |
| 4d.3 | Corrupt or missing saved preference | falls back to System + 100% | ✅ |
| 4d.4 | Text contrast, light and dark palettes | every key pair ≥ 4.5:1 (WCAG AA) | ✅ |
| 4d.5 | Dark theme + 85% applied to a real screen | palette is dark; layout density × 0.85 | ✅ |

## 5. Receipts & reminders (ValidationAndReceiptsTest, RentRepositoryTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 5.1 | Sequential receipt numbers | RCPT/2026/0001, 0002 … | ✅ |
| 5.2 | New year | restarts at 0001 | ✅ |
| 5.3 | Failed payment attempts | don't consume numbers | ✅ |
| 5.4 | Settings save | can't reset the counter; prefix change applies to next | ✅ |
| 5.5 | Duplicate receipt number in DB | rejected by unique index | ✅ |
| 5.6 | Receipt for exact month payment | shows rent + maintenance split | ✅ |
| 5.7 | Reversed payment receipt | marked REVERSED | ✅ |
| 5.8 | Reminder text | first name, amount, month, unit, UPI ID, business name | ✅ |
| 5.9 | WhatsApp link | `wa.me/91…`, properly URL-encoded | ✅ |
| 5.10 | Seal initials | "Lakeview Rentals" → LR; max 3 letters; blank → RCPT | ✅ |
| 5.11 | Seal date | zero-padded 05·03·2026 | ✅ |
| 5.12 | Receipt card (ScreensUiTest) | receipt no chip, "Payment received" badge, rent/maintenance rows, Total received, reference, PAID seal | ✅ |
| 5.13 | Reversed receipt card, dark theme | "Reversed" badge, REVERSED seal, single "Rent & dues" row | ✅ |

## 6. Data integrity (RentRepositoryTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 6.1 | Duplicate unit label in same property | rejected; allowed in another property | ✅ |
| 6.2 | Delete property with units / unit with tenant history | blocked | ✅ |
| 6.3 | Second tenant on occupied unit | blocked until move-out | ✅ |
| 6.4 | Reverse twice / reverse without reason | rejected | ✅ |
| 6.5 | Edit tenant phone | normalised; invalid rejected | ✅ |

## 7. Screens (ScreenStateTest, ScreensUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 7.1 | Dashboard numbers, month label, overdue tenant | shown | ✅ |
| 7.2 | Tap WhatsApp remind / tenant row | callbacks fire with right tenant | ✅ |
| 7.3 | First launch | welcome + "Add property & units" | ✅ |
| 7.4 | Unit grid: occupied → ledger, vacant → add tenant | correct navigation | ✅ |
| 7.5 | Units filter by property and status | correct tiles | ✅ |
| 7.6 | Payment: quick Full, balance-after preview, save label | correct | ✅ |
| 7.7 | Payment error shown; button disabled while saving | no double save | ✅ |
| 7.8 | Cheque mode selection; reference field | shown | ✅ |
| 7.9 | Add tenant: field errors; no vacant units → setup | correct | ✅ |
| 7.10 | Bulk unit labels "101, 102,103" | parsed, de-duplicated | ✅ |
| 7.11 | Welcome slides: Next through 4 slides, Skip hidden on last, Get started finishes | correct | ✅ |
| 7.12 | Welcome slides: Back returns a slide, Skip finishes | correct | ✅ |

## 9. Phase 2 (EscalationAndChargesTest, MoneyReportsTest, Phase2RepositoryTest, ScreenStateTest, ScreensUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 9.1 | Rent increase before first month | old rent | ✅ |
| 9.2 | 5% yearly on ₹12,000 | ₹12,600 → ₹13,230 → ₹13,890 (compounding, nearest ₹10) | ✅ |
| 9.3 | Next increase / next anniversary after missed cycles | correct month and rent | ✅ |
| 9.4 | Billing uses increased rent; maintenance unchanged | ✅ | ✅ |
| 9.5 | Increase set when adding a tenant starts on the next lease anniversary | billed from that month | ✅ |
| 9.6 | Changing/removing an increase keeps the rent already reached | no double increase | ✅ |
| 9.7 | Extra charges owed and paid oldest-due-first | correct allocation | ✅ |
| 9.8 | Waived charge | not owed, shown as "Waived" in statement | ✅ |
| 9.9 | Late fee only after grace days, once per month, only from the month turned on | ✅ | ✅ |
| 9.10 | No late fee on electricity / other extras, or when paid / turned off | ✅ | ✅ |
| 9.11 | % late fee rounds to the rupee | 2% of ₹18,499 = ₹370 | ✅ |
| 9.12 | Meter bill = units × rate, rounded to ₹; bad readings rejected | ✅ | ✅ |
| 9.13 | Meter: previous reading pre-filled from last bill for the unit; one bill per month per meter; no future months | ✅ | ✅ |
| 9.14 | Deposit covers dues + deductions → refund | ₹50,000 − 12,000 − 8,000 = ₹30,000 | ✅ |
| 9.15 | Dues above deposit → tenant still owes | ✅ | ✅ |
| 9.16 | Advance returned with deposit; ledger ends exactly at "still owed" | ✅ | ✅ |
| 9.17 | Settlement creates "Adjusted from deposit" receipt, marks unit vacant, only once | ✅ | ✅ |
| 9.18 | Settlement deductions can't be waived; deposit mode can't be picked on Record payment | ✅ | ✅ |
| 9.19 | Late move-out removes bills after the move-out month | ✅ | ✅ |
| 9.20 | Expense validation (category, amount, no future date); add/edit/delete | ✅ | ✅ |
| 9.21 | Deleting a property keeps its expenses as "General" | ✅ | ✅ |
| 9.22 | Financial year Apr–Mar, labels "FY 2026-27" | ✅ | ✅ |
| 9.23 | Income statement: per property, per month, reversed payments excluded, deposit recoveries counted | ✅ | ✅ |
| 9.24 | House-property working: NAV, 30% deduction, loan interest | ✅ | ✅ |
| 9.25 | Collection report per month incl. extras; status per tenant | ✅ | ✅ |
| 9.26 | Dues list includes moved-out tenants, most overdue first | ✅ | ✅ |
| 9.27 | CSV: quoting, formula protection (=, +, -, @), BOM, totals row | ✅ | ✅ |
| 9.28 | UPI ID validation and upi://pay link encoding | ✅ | ✅ |
| 9.29 | Database v1 → v2 migration keeps data and adds new tables/columns | ✅ (device) | ✅ |
| 9.30 | Money tab: net income, year label, tab switching, export buttons | ✅ (device) | ✅ |
| 9.31 | Expense sheet shows errors; settlement screen shows refund / still owed; add-tenant shows first increase | ✅ (device) | ✅ |

## 10. Home skyline animation (SkyClockTest, ScreensUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 10.1 | Loop starts at the real time of day (06:00 sunrise, 18:00 sunset, midnight mid-night) | ✅ | ✅ |
| 10.2 | Sun up by day, down at night; golden glow only near sunrise/sunset | ✅ | ✅ |
| 10.3 | Sky colours join up at the end of the loop (no jump) | ✅ | ✅ |
| 10.4 | Scene is drawn behind the Home hero | ✅ (device) | ✅ |

## 11. Phase 3 (Phase3Test, Phase3RepositoryTest, ScreenStateTest, ScreensUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 11.1 | Backup file type detected from first bytes (ZIP / legacy SQLite / other) | ✅ | ✅ |
| 11.2 | Restore only accepts the database, manifest and documents/…; rejects "..", absolute paths, backslashes | zip-slip safe | ✅ |
| 11.3 | Manifest JSON and dated file names | ✅ | ✅ |
| 11.4 | Backup location from provider: Google Drive / this phone (warned) / other app | ✅ | ✅ |
| 11.5 | "Backed up 5 hours ago", "yesterday", "4 days ago"; stale after 3 days (from switch-on if never succeeded) | ✅ | ✅ |
| 11.6 | Document checklist: agreement, ID proof, police verification; missing per lease | ✅ | ✅ |
| 11.7 | Photos scaled to 2000 px longest side, never enlarged; decode sample size | ✅ | ✅ |
| 11.8 | Only photos and PDFs accepted; default titles "ID proof", "ID proof 2"; size labels | ✅ | ✅ |
| 11.9 | Documents stored, renamed, deleted (file name returned for clean-up) | ✅ (device) | ✅ |
| 11.10 | Remind all: overdue only, most late first, reminded in last 3 days unticked | ✅ | ✅ |
| 11.11 | Gentle vs firm message; firm suggested when all are 30+ days late | ✅ | ✅ |
| 11.12 | Reminder run: sent / skipped / progress / finished | ✅ | ✅ |
| 11.13 | Reminder log keeps latest day per tenant | ✅ (device) | ✅ |
| 11.14 | Database v1 → v3 migration keeps data and adds documents/reminders tables | ✅ (device) | ✅ |
| 11.15 | Remind-all screen: list, preview, start, run, finished; documents checklist UI | ✅ (device) | ✅ |
| 11.16 | Tenant Papers groups uploads by type above the checklist | Each file row opens its own document. Empty types have no card. | ✅ (device) |
| 11.17 | Document preview with large text on a 320 dp screen | Share, Open in…, Rename and Delete are visible together in two rows. Each action responds to a tap. | ✅ (device) |

## 12. Hero scenes (HeroScenesTest, ScreensUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 12.1 | Units: one window per unit (max 40), lit in proportion to units let | ✅ | ✅ |
| 12.2 | Tenants: one diya per tenant, between 1 and 7 | ✅ | ✅ |
| 12.3 | All five tabs share a time-of-day sky gradient behind readable status icons. Animated artwork stays below the inset | 🖐 | 🖐 |
| 12.5 | Tenant door state from rent status (paid / due / overdue / moved out); doors and light increase as the tenant gets up to date | ✅ | ✅ |
| 12.6 | Lease arc position, open-ended leases, "renew soon" within 60 days | ✅ | ✅ |
| 12.4 | Scenes drawn on Units, Tenants (with counts) and Money. Money shows the skyline and totals with motion off | ✅ (device) | ✅ |

| 12.7 | Populated Home and Money heroes share a taller height. Units and Tenants share a compact height, with aligned first controls | ✅ (device) | ✅ |
| 12.8 | At 200% text size, Money puts the year control below the title, gives the received total a full row, and keeps the payment history reachable | ✅ (device) | ✅ |

## 13. Sample data (SampleDataTest, SampleDataRepositoryTest, ScreensUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 13.1 | A complete previous financial year and the current year to date, with no future transactions | ✅ | ✅ |
| 13.2 | Everything labelled: "(sample)" properties, DEMO/ receipts numbered in date order | ✅ | ✅ |
| 13.3 | Same plan every time (deterministic) | ✅ | ✅ |
| 13.4 | Run through real billing: paid, overdue, part-paid and vacant all appear | ✅ | ✅ |
| 13.5 | Move-out fully settled from the deposit (₹58,500 adjusted, ₹61,500 refunded) | ✅ | ✅ |
| 13.6 | Reports, dues, Remind-all and lease alerts all have content | ✅ | ✅ |
| 13.7 | Works on any date (Jan, Mar 31, Jun, leap day) | ✅ | ✅ |
| 13.8 | Loads only into an empty app; real receipt counter untouched | ✅ (device) | ✅ |
| 13.9 | Erase removes only sample records; real property, tenant and expenses added later stay | ✅ (device) | ✅ |
| 13.10 | Empty Home offers sample data; Home banner offers Erase | ✅ (device) | ✅ |
| 13.11 | Expired agreement with ongoing billing, opening balance, rent increase, water charges, waived charge, reversal and advance credit | ✅ | ✅ |
| 13.12 | A repeated sample UPI reference triggers a warning without consuming a receipt number | ✅ (device) | ✅ |
| 13.13 | Sample agreement and portrait open as PDF and JPEG. Erasure deletes their files | ✅ (device) | ✅ |

## 14. About page (ScreensUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 14.1 | Version and credits shown; no "The journey", "Your homes in numbers" or "Your data stays yours" sections; back works | ✅ (device) | ✅ |

## 15. Logo, seal and app name (BrandMarkTest, ScreensUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 15.1 | Windows and door sit inside their towers; the lit window is on the tall tower | ✅ | ✅ |
| 15.2 | Tall tower is taller; bridge joins both towers; towers stand on the plinth | ✅ | ✅ |
| 15.3 | Every point of the mark lies within its stated bounds | ✅ | ✅ |
| 15.4 | Towers fit inside the seal's inner ring | ✅ | ✅ |
| 15.5 | Rounded boxes are closed; towers have square feet; windows fully rounded | ✅ | ✅ |
| 15.6 | Vector path data is compact and scales correctly | ✅ | ✅ |
| 15.7 | Launcher, monochrome and notification icons match `BrandMark` exactly; no stroked trishul left | ✅ | ✅ |
| 15.8 | Launcher mark stays inside the adaptive-icon safe zone (works with round masks) | ✅ | ✅ |
| 15.9 | Launcher name is "Tenura" (≤ 12 characters); full name "Tenura" kept | ✅ | ✅ |
| 15.10 | Receipt card shows the brand seal in its header | ✅ (device) | ✅ |

## 16. Navigation & Settings polish (TabNavigationTest, ScreensUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 16.1 | Units → Home: one tap lands on Home | ✅ (device) | ✅ |
| 16.2 | Visit every tab, then Home: one tap; then Units and Home again: one tap each | ✅ (device) | ✅ |
| 16.3 | Tapping Home repeatedly stays on Home with nothing stacked under it | ✅ (device) | ✅ |
| 16.4 | Home works from a page opened on top of Units | ✅ (device) | ✅ |
| 16.5 | Back from any tab returns to Home | ✅ (device) | ✅ |
| 16.6 | "Send reminders with" choices are all the same width and height; tapping one selects it | ✅ (device) | ✅ |
| 16.7 | Settings Edit is a solid brass pill, at least 36 dp tall, and opens Business details | ✅ (device) | ✅ |

## 17. Smart suggestions & UI polish (SmartSuggestTest, PolishUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 17.1 | Plurals: 1 unit / 0 units / 3 properties / 1 day / 2 branches / irregular | ✅ | ✅ |
| 17.2 | Names tidied: spaces, ALL CAPS, lower case, initials, hyphens; mixed case kept | ✅ | ✅ |
| 17.3 | UTR found in a bank SMS; phone numbers, amounts and 13-digit numbers ignored | ✅ | ✅ |
| 17.4 | Bank reference found (NEFT/IMPS); nothing offered for cash or cheque | ✅ | ✅ |
| 17.5 | Usual payment mode = most common of last 6; ties → latest; reversals and deposit adjustments ignored; UPI if none | ✅ | ✅ |
| 17.6 | Rent hints: last tenant of the unit (with increases) + median of same type in the same property | ✅ | ✅ |
| 17.7 | No history → no hints, due day 5 | ✅ | ✅ |
| 17.8 | Learns due day, property maintenance and deposit multiple | ✅ | ✅ |
| 17.9 | Vendor suggestions match word starts, rank by use then recency, carry last amount/mode | ✅ | ✅ |
| 17.10 | "Due again": vendor in ≥ 2 of the last 3 months and not yet this month | ✅ | ✅ |
| 17.11 | Categories ordered by use, none lost | ✅ | ✅ |
| 17.12 | Segmented tabs equal width; tap selects | ✅ (device) | ✅ |
| 17.13 | A large amount shrinks to fit a narrow box, full text kept | ✅ (device) | ✅ |
| 17.14 | Search clear button empties the query | ✅ (device) | ✅ |
| 17.15 | Paste chip fills the UTR from a copied SMS; says so when nothing matches; hidden for cash | ✅ (device) | ✅ |
| 17.16 | Add tenant: contacts button, rent and maintenance chips fill the fields | ✅ (device) | ✅ |
| 17.17 | Expense: "Due again" fills vendor/category/amount/mode/property; vendor hint fills category, amount, mode | ✅ (device) | ✅ |

## 18. Rental vs lease, tenant records, parking, reminders (TenancyTest, TenancyRepositoryTest, TenancyUiTest, SampleDataTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 18.1 | Deposit label and default length per type (11 months / 3 years) | ✅ | ✅ |
| 18.2 | Lease needs a lease amount, ignores rent, has no increase | ✅ | ✅ |
| 18.3 | Rental still needs rent | ✅ | ✅ |
| 18.4 | No ₹0 monthly bills for a lease without maintenance | ✅ | ✅ |
| 18.5 | Monthly total includes parking | ✅ | ✅ |
| 18.6 | PAN and email checks | ✅ | ✅ |
| 18.7 | Vehicle numbers formatted (KA 01 AB 1234, BH series); invalid ones flagged | ✅ | ✅ |
| 18.8 | Parking billed monthly from the month taken, due with rent, titled and detailed | ✅ | ✅ |
| 18.9 | Parking never twice, stops after move-out, none when 0 | ✅ | ✅ |
| 18.10 | Edit form cleaned (name, phones, PAN, vehicles) | ✅ | ✅ |
| 18.11 | Edit form reports every bad field | ✅ | ✅ |
| 18.12 | Lease edit needs lease amount, rent ignored | ✅ | ✅ |
| 18.13 | Contact / emergency checklist flags | ✅ | ✅ |
| 18.14 | Reminder style starts Gentle; saved styles are respected; Auto turns firm after 15 days; UPI line optional | ✅ | ✅ |
| 18.15 | Photo required; PAN, address and employment/student proof recommended | ✅ | ✅ |
| 18.16 | Sample data has a lease, parking and vehicles; still fully consistent | ✅ | ✅ |
| 18.17 | Lease bills only maintenance; bare lease has no bills and shows paid | ✅ (device) | ✅ |
| 18.18 | Parking + vehicles + details saved at creation; daily billing never duplicates | ✅ (device) | ✅ |
| 18.19 | Edit: name/phone/PAN/deposit/due day/end/vehicles now; rent & parking from next month | ✅ (device) | ✅ |
| 18.20 | Removing parking stops future charges | ✅ (device) | ✅ |
| 18.21 | v1 → v4 migration keeps data; old tenancy is a rental; vehicles table works | ✅ (device) | ✅ |
| 18.22 | Add tenant: lease hides rent and increase, shows lease amount; type switch | ✅ (device) | ✅ |
| 18.23 | Add tenant: parking and more-details sections open on demand | ✅ (device) | ✅ |
| 18.24 | Edit screen shows details, edits rent, saves | ✅ (device) | ✅ |
| 18.25 | Reminders: preview shows the real message; app choice only with both WhatsApps | ✅ (device) | ✅ |

## 19. Statement, tenants list, PDFs (StatementViewTest, StatementAndPdfUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 19.1 | Statement grouped by month, newest first; bills and payments kept apart; reversed payment not counted | ✅ | ✅ |
| 19.2 | Balances carry between months; status Paid / Part paid / Unpaid per month | ✅ | ✅ |
| 19.3 | Totals (billed, paid, balance) and receipt numbers on payments | ✅ | ✅ |
| 19.4 | Overpayment shows as Advance; empty statement has no months | ✅ | ✅ |
| 19.5 | Month card shows BILLED and RECEIVED groups; header toggles | ✅ (device) | ✅ |
| 19.6 | Bills filter hides payments | ✅ (device) | ✅ |
| 19.7 | Tenant row: name, unit, papers dot; opens the tenant | ✅ (device) | ✅ |
| 19.8 | Tenant statement PDF generated | ✅ (device) | ✅ |
| 19.9 | Long report continues over several pages | ✅ (device) | ✅ |
| 19.10 | Receipt PDF is one A5 page | ✅ (device) | ✅ |
| 19.11 | Preview shows pages with Share, Save and Print | ✅ (device) | ✅ |

## 20. Google Drive backup, new-phone restore, app states (DriveBackupTest, SetupChecklistTest, BackupAndStatesUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 20.1 | Backup file name | `tenura-backup-2026-11-30-0205.zip`; other files in the folder ignored | ✅ |
| 20.2 | Upload verified only when Drive's MD5 and size equal the phone's copy (case-insensitive hex) | different checksum, size or missing checksum → not verified | ✅ |
| 20.3 | MD5 hex matches Drive's format | `9e107d9d…` for the standard test sentence | ✅ |
| 20.4 | Backup to offer on a new phone | newest first; skips empty files, non-app files and backups from a newer database version | ✅ |
| 20.5 | Keep newest 3 | older copies deleted; the backup just uploaded is never deleted, even with a wrong clock | ✅ |
| 20.6 | Backup description | "30 Nov 2026, 2:01 PM · 4.2 MB · 12 tenants · Pixel 8" | ✅ |
| 20.7 | Getting started checklist | fresh owner: 5 steps pending, 0%; ticks independently; active owner: none | ✅ |
| 20.8 | Status labels | "Backed up to Google Drive · verified" only for a Drive checksum match; file backups say "upload not confirmed"; failed, not connected, off | ✅ (device) |
| 20.9 | Settings panel | Connect Google Drive when not linked; account, list "On Google Drive (n)", Restore asks first; "Uploading and verifying…" while busy | ✅ (device) |
| 20.9a | Settings order and backup shortcut | Business profile first, then search. Backup sits directly above Security with the file button immediately below Connect Google Drive. A backup alert takes the user to Backup. | ✅ (device) |
| 20.10 | Restore card on a fresh install | Find my backup → Backup found (date, size, tenants) → Restore asks first; nothing found → Try another Google account | ✅ (device) |
| 20.11 | Setup card | "2 of 5 done"; tapping a pending step opens it | ✅ (device) |
| 20.12 | Record payment with no tenants | "No tenants yet" with Add tenant | ✅ (device) |
| 20.12a | "+ Record payment" button on a fresh install / after the first tenant is added (TenancyRepositoryTest) | hidden / shown | ✅ (device) |
| 20.13 | Real Drive: Connect, Back up now, then Settings shows "verified"; Drive › Manage apps shows the app's data size | 🖐 |
| 20.14 | Turn on airplane mode, Back up now | "Last backup failed" with "No internet"; nothing marked verified | 🖐 |
| 20.15 | New phone (or clear app data / reinstall), same Google account | Home shows "Moving from another phone?", finds the latest backup; Restore brings back tenants, payments and documents, app restarts | 🖐 |
| 20.16 | Nightly run after revoking access (myaccount.google.com › Security › Third-party access) | notification asking to open Settings; Settings reconnects | 🖐 |
| 20.17 | Property with no units → Units tab | "No units in … yet" with Add units | 🖐 |
| 20.18 | Money tab in a year with no records | text explaining what will appear instead of an empty chart | 🖐 |

## 21. Settings redesign and form kit (BusinessProfileTest, SettingsFormsUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 21.1 | Full address | "Street, City PIN"; blanks skipped; old one-line address kept as the street after upgrading (migration 4→5) | ✅ |
| 21.2 | Contact line | address · +91 98450 12345 · email; landlines kept as typed | ✅ |
| 21.3 | Receipt profile | name, address, valid mobile, valid UPI → "n of 4" and % | ✅ |
| 21.4 | Business form checks | name required; PIN 6 digits (one is missing / don't start with 0 / only digits); 10-digit mobile; email; PAN ABCDE1234F; blank optional fields OK | ✅ |
| 21.5 | City from PIN | 560xxx → Bengaluru, 600xxx → Chennai…; unknown area or incomplete PIN → nothing filled | ✅ |
| 21.6 | Email typo help | ram@gmail → ram@gmail.com; gmial → gmail; .con → .com | ✅ |
| 21.7 | UPI handles | chip swaps the part after @; "Looks right · HDFC Bank via Google Pay"; `ram@ok` asks "Did you mean…?", an unknown ending suggests the ₹1 check, and both can still be saved | ✅ |
| 21.8 | Late-fee example | due 5th, 5 days grace → fee on the 11th; due 31 in February → 28th; 2% of ₹18,500 = ₹370 | ✅ |
| 21.9 | Meter example / words | 120 units × ₹8.00 = ₹960; "One lakh eighty five thousand rupees" | ✅ |
| 21.10 | Settings search | "penalty" → Late fee, "gpay" → UPI, "drive" → Backup, "dark theme" → Appearance; nothing → message | ✅ |
| 21.11 | Business sheet | Save off with no changes; PIN fills city with AUTO; preview updates; 2 changes → Save | ✅ (device) |
| 21.12 | Email error | "Fix 1 field to save"; suggestion chip fixes it; then saves | ✅ (device) |
| 21.13 | Unsaved changes | Discard / swipe / Back asks "Discard 1 change?"; Keep editing keeps the text | ✅ (device) |
| 21.14 | UPI sheet | handle chip completes the ID; QR preview appears; saves | ✅ (device) |
| 21.15 | Late fee sheet | switch on → example; + makes 6 days; ₹1,000 chip → "+₹1,000 if unpaid"; saves (true, 6, FIXED, 1000) | ✅ (device) |
| 21.16 | Meter sheet / profile meter / theme picker | example bill; "3 of 4" with + Add UPI ID; Dark tile selects DARK | ✅ (device) |
| 21.17 | Check it with ₹1 | opens a UPI app with ₹1 to your own ID; with no UPI app, a message says so | 🖐 |
| 21.18 | Receipt with owner PAN | "Owner PAN: …" under the contact line on the receipt screen, receipt PDF and report PDFs | 🖐 |
| 21.21 | Every sheet with 3-button navigation, gesture navigation, and with the keyboard open (Business details, UPI, Got paid, Who paid?, Discard) | last field and the Save / Cancel buttons fully visible above the navigation bar and keyboard; Back closes (asks first if there are changes) | 🖐 |
| 21.20 | Every pop-up sheet (Settings, Record payment pickers, confirmations), with gesture and 3-button navigation, before and after the keyboard opens, and while content grows or shrinks | flush with the bottom edge, no gap; content above the navigation bar; drag handle down closes (asks first if there are unsaved changes) | 🖐 |
| 21.19 | Dark theme | all new sheets, badges and pickers readable | 🖐 |

## 22. Home "Today", Got paid, tenant page, floor plan (PortfolioTest, FloorPlanTest, ScreenStateTest, HomeTodayUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 22.1 | Today summary | overdue count and amount; due this week (not late, owes, due within 7 days); agreements ending; headline skips zeros; "Nothing needs doing today" | ✅ |
| 22.2 | Quick pay amount | whole balance when owing, else this month's total; none for moved-out or a lease with nothing monthly; "Record ₹18,500 from Ramesh?" | ✅ |
| 22.3 | Floor from unit | 401 → 4, A-203 → 2, 1203 → 12, G01 → ground; typed floor wins; "Shop 1" / "A-2" → other | ✅ |
| 22.4 | Floor labels and order | Ground / 1st / 2nd / 3rd / 11th / 22nd floor; top floor first, "Other units" last | ✅ |
| 22.5 | Agreement tile | "31 Mar 2027 · 120 days left"; "19 days left · renew soon"; "Ended 1 day ago"; "No end date"; "Moved out" | ✅ |
| 22.6 | Units state | tiles grouped by property → floor; vacant tile says "Vacant" | ✅ |
| 22.7 | Today card | headline; tapping Overdue opens Tenants filtered to Overdue | ✅ (device) |
| 22.8 | ✓ Got paid on Home | opens quick pay for that tenant with the balance | ✅ (device) |
| 22.9 | Quick pay sheet | amount, usual mode and "share receipt" pre-set; Save → (18500, UPI, "", true) | ✅ (device) |
| 22.10 | Tenant row actions | swipe hint shown; "Got paid" and "Send reminder" actions fire | ✅ (device) |
| 22.11 | Floor plan | 2nd floor row shown; tile shows "Ramesh" | ✅ (device) |
| 22.12 | Swipe gestures | right = Got paid sheet, left = WhatsApp reminder; row springs back; paid-up tenant: left swipe says nothing to remind | 🖐 |
| 22.13 | Tenant page | photo from Papers (or initials); Call / WhatsApp / Remind / Got paid / Statement work; Remind greyed when paid up; moved-out shows only Call, WhatsApp, Statement | 🖐 |
| 22.14 | Balance tile | counts down after Got paid; tinted by status; Show UPI QR only when owing and UPI set | 🖐 |
| 22.15 | Got paid → receipt | receipt opens; with "Share the receipt" on, WhatsApp share opens | 🖐 |

## 23. Motion, celebration, skeletons, empty-state art (FeelUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 23.1 | Home loading | grey skeleton (header, cards, rows) instead of a blank screen | ✅ (device) |
| 23.2 | Amount changes | settles on the new value (₹18,500 → ₹8,500) | ✅ (device) |
| 23.3 | Progress ring | shows the month's percentage | ✅ (device) |
| 23.4 | Celebration | "All rent collected for November" card; OK hides it and records the month | ✅ (device) |
| 23.5 | Receipt after saving | "Payment saved" check appears | ✅ (device) |
| 23.6 | Empty-state art | each empty screen shows its drawing | ✅ (device) |
| 23.7 | Record the last payment of the month, go Home | shimmer + card once; not again after OK or on reopening | 🖐 |
| 23.8 | Got paid → back to Home / Tenants | balance counts down instead of jumping | 🖐 |
| 23.9 | Settings › Developer options › Remove animations (or Animator scale off) | nothing moves; final values shown at once | 🖐 |
| 23.10 | Old phone / big data | skeletons appear, then content, without flicker | 🖐 |
| 23.11 | Dark theme | skeletons, ring, celebration card and drawings readable | 🖐 |

## 24. Readability and accessibility (StatusCuesTest, AccessibilityUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 24.1 | Shapes | every status has a different shape: paid ✓, overdue !, part paid ◔, due clock, vacant dashed square | ✅ |
| 24.2 | Late label | "12 days late" / "1 day late"; none when not overdue | ✅ |
| 24.3 | Spoken sentences | "Overdue by 12 days, ₹18,500 due"; part paid with date; advance; whole tenant row incl. "Papers missing" | ✅ |
| 24.4 | Chart descriptions | units bar "14 units: 9 paid, …"; trend month by month | ✅ |
| 24.5 | Overdue on Home | ! shape shown; row read as "… Overdue by 12 days …" | ✅ (device) |
| 24.6 | Charts described | trend chart, units bar, progress ring have descriptions | ✅ (device) |
| 24.7 | Tenant row | one sentence for TalkBack | ✅ (device) |
| 24.8 | Home at 200% font | Today tiles stacked full width; Got paid still reachable | ✅ (device) |
| 24.9 | Save bar at 200% font | buttons under the status line | ✅ (device) |
| 24.10 | TalkBack walk-through | Home → Tenants → tenant page → Got paid → receipt with TalkBack on; every control named, charts read as sentences | 🖐 |
| 24.11 | Settings › Display › Font size at maximum (and Display size at maximum) | every screen readable: nothing cut off or overlapping; bottom bar shows the current tab name only | 🖐 |
| 24.12 | Colour-blind check (Developer options › Simulate colour space › Deuteranomaly / Protanomaly) | statuses still distinguishable by shape and words | 🖐 |

## 25. Money chart, year over year, tablets, haptics, shared transitions (YearOverYearTest, MoneyChartUiTest)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 25.1 | Compact amounts | ₹950, ₹9.5k, ₹38k, ₹4.2L, ₹4L, ₹1.3Cr, -₹38k | ✅ |
| 25.2 | Comparison sentence | more / less / same / nothing to compare / nothing collected; "this time last year" while the year runs | ✅ |
| 25.3 | Like for like | running year compares 1 Apr → today with 1 Apr → same day last year; reversed payments left out; properties biggest first; past years compare whole years | ✅ |
| 25.4 | Month detail | only that month's payments and expenses; received ignores reversed; net | ✅ |
| 25.5 | Tap a month bar | detail opens with "November 2026" and the payment; tap again closes | ✅ (device) |
| 25.6 | Year comparison card | headline shown | ✅ (device) |
| 25.7 | Tablet / unfolded / landscape ≥ 600 dp | Tenants: list left, tenant page right; chosen tenant outlined; Got paid / receipt / edit work; fold back → single list | 🖐 |
| 25.8 | Haptics | light tick on Save, switches, chips, month bars; firmer on Erase / Reverse / Discard; nothing with Touch feedback off | 🖐 |
| 25.10 | Row → tenant page, many times, from Home and Tenants, with and without a photo | one continuous movement: card grows into the header, photo and name glide into place together, no flash of the loading placeholder, no sideways slide; Back reverses it smoothly | 🖐 |
| 25.9 | Shared transition | Home or Tenants row grows into the tenant page (avatar, name); Back reverses; with Remove animations, plain switch | 🖐 |

## 26. Record payment button (3.10.3)

| Case ID | Case | Expected | Coverage |
| :--- | --- | --- | :---: |
| 26.1 | Home with tenants | full "+ Record payment" pill; scroll down → round + button; scroll up → pill again; TalkBack reads "Record payment" either way | 🖐 |
| 26.2 | Units / Tenants | no floating button; last row fully visible; Got paid via ✓ / swipe right | 🖐 |
| 26.3 | Back to Home from another tab | button shows as the full pill again | 🖐 |

## 27. Defaults, Block screenshots, Drive button (3.10.7)

| Case ID | Steps | Expected |
| :--- | --- | --- |
| 27.1 | Fresh install (or Clear storage), open Settings → Appearance | Theme is **Light**, display size **90% (Default)**, even if the phone is in dark mode. `AppearanceTest` covers the defaults. |
| 27.2 | Existing user who had picked Dark / 100% updates the app | Their choice is kept. |
| 27.3 | Settings → Security → turn on **Block screenshots**, try a screenshot on Home and on a receipt | Phone says screenshots aren't allowed; screen recording shows black. |
| 27.4 | With it on, open Recent apps | App preview is blank. |
| 27.5 | Turn it off, take a screenshot | Works again. Setting survives app restart. |
| 27.6 | Settings search "screenshot" | Finds the Security group. |
| 27.7 | Backup card before connecting, at 85%, 90%, 100% and largest system font | One "Connect Google Drive" button, followed directly by "Back up to a file". Both open their respective pickers from the card. |

## 28. Baseline profile, predictive back, Undo, Mark paid (3.11)

| Case ID | Case | Unit | Device / manual |
| :--- | --- | :---: | :---: |
| 28.1 | Undo bar bookkeeping: one at a time, a new one finalises the previous, undo and timeout never both run (`UndoQueueTest`) | ✅ | |
| 28.2 | Expense, property (with its expense links), unit and reversal undo round-trips; receipt number kept (`Phase2RepositoryTest`) | | ✅ |
| 28.3 | Undo bar shows, Undo restores and says "… restored"; an undone change is never finalised (`UndoUiTest`) | | ✅ |
| 28.4 | Delete an expense, a property, a unit and a document: no "Are you sure?"; bar shows with Undo; Undo brings each back | | 🖐 |
| 28.5 | Delete a document, let the bar time out: the file is gone; delete another and tap Undo: it opens again | | 🖐 |
| 28.6 | Reverse a payment, tap Undo: receipt is no longer marked reversed; balance back as before | | 🖐 |
| 28.7 | Android 14+: on a detail page, swipe back slowly: the page underneath shows; swipe back in: stays put | | 🖐 |
| 28.8 | Android 14+: tenant page, swipe back slowly: it shrinks back towards its row | | 🖐 |
| 28.9 | Android 14+: open any pop-up sheet, swipe back slowly: it shrinks and leans away; release closes it, swiping back in keeps it | | 🖐 |
| 28.10 | Sheet with unsaved changes, swipe back: "Discard changes?" appears and the sheet springs back | | 🖐 |
| 28.11 | Android 13 or older: Back still closes sheets and pages | | 🖐 |
| 28.12 | Overdue notice texts, most-late first, max 6 individually, Mark paid never pays ahead, open-request links (`DueNoticesTest`) | ✅ | |
| 28.13 | 2–6 overdue tenants: one notification each under the summary, each with Mark paid and Remind | | 🖐 |
| 28.14 | Tap Mark paid with the phone locked: asks to unlock; then "Recorded ₹… from …" with receipt number; app shows the payment | | 🖐 |
| 28.15 | Tap Undo on that: "Payment undone"; receipt shows Reversed; balance back | | 🖐 |
| 28.16 | Pay the tenant in the app, then tap an old Mark paid: "Nothing to record" | | 🖐 |
| 28.17 | Lock screen: notifications say "Rent overdue · Unlock to see who and how much" | | 🖐 |
| 28.18 | Tap a tenant's notice / Remind: opens their page. Tap "Recorded …" / View receipt: opens the receipt | | 🖐 |
| 28.19 | Release build: cold start and first tenant transition feel smooth on a budget phone (compare with a debug build) | | 🖐 |

## 29. Hero scenes (3.11.1)

| Case ID | Check on a 360 dp phone and a 412 dp phone, day and night | Coverage |
| :--- | --- | :---: |
| 29.1 | Tenant page: name, unit line and agreement timeline never overlap the house wall; nameplate clear of the window | 🖐 |
| 29.2 | Tenants: three wooden doors (open, ajar, nearly shut) on a step; pills wrap rather than touching the doors | 🖐 |
| 29.3 | Units (4 units and 34+ units): building on a ground line with an arched entrance; all windows inside the card; "collected · … let" wraps clear of it | 🖐 |
| 29.4 | Settings: faint kolam on the right; Edit button and name easy to read | 🖐 |
| 29.5 | Money: window lights animate below the title row and stay still when Android animations are disabled | 🖐 |
| 29.6 | Home: both towers have lobby doors under a canopy, lit warm at night | 🖐 |

## 30. Welcome slides (3.12)

| Case ID | Case | Unit | Device / manual |
| :--- | --- | :---: | :---: |
| 30.1 | Story timing: stages, easings, words in order, count-up lands exactly, pulses (`WelcomeStoryTest`) | ✅ | |
| 30.2 | With animations off every slide shows its finished picture; Get started finishes once (`OnboardingUiTest`) | | ✅ |
| 30.3 | Slide 1: pen traces the card, tiles pop in, 86% counts up, back cards and chips rise; then still | | 🖐 |
| 30.4 | Slide 2: ₹0 → ₹3,78,500, ring to 83%, bar fills in order; Ramesh slides in and pulses twice | | 🖐 |
| 30.5 | Slide 3: receipt prints from the slot, stamp lands with a haptic tick, plane flies off, "Sent" appears | | 🖐 |
| 30.6 | Slide 4: clock ticks to 9:00, notification drops, typing dots, bubble, ticks turn blue, pill flips | | 🖐 |
| 30.7 | Drag slowly between slides: back cards and chips lag behind the mock-up; at night the stars drift | | 🖐 |
| 30.8 | Swipe back to a slide: its story plays again. Title rises word by word on every slide; active dot fills | | 🖐 |
| 30.9 | Get started: button glows; tap shows a warm burst, then Home | | 🖐 |
| 30.10 | Phone "Remove animations" on: all slides still and complete; Get started opens Home at once | | 🖐 |
| 30.11 | TalkBack reads each title as one heading | | 🖐 |

## 31. Release hardening (3.13)

| Case ID | Case | Coverage |
| :--- | --- | :---: |
| 31.1 | Move the clock back into the previous year after issuing a receipt. The next receipt continues the latest issued year and sequence. | `ValidationAndReceiptsTest` |
| 31.2 | Restore an unrelated SQLite file with a valid header. The app rejects it and the local records still open. | `BackupManagerTest` |
| 31.3 | Restore a backup taken before a newer receipt was issued on the same device. The restored records use the higher counter for subsequent receipts. | `BackupManagerTest` |
| 31.4 | Start four simultaneous Mark paid actions after a partial payment. Exactly one payment clears the ₹36,000 balance. | `RentRepositoryTest` |
| 31.5 | Start Undo, delete another item, then let the first restore finish. The newer deletion stays on the bar and remains undoable. | `UndoUiTest` |
| 31.6 | Open real Room database fixtures starting at v1, v2, v3 and v4. Verify the v5 database keeps the seeded values, including the business address, receipt sequence, Unicode tenant name, expenses, documents and vehicles as applicable. | `Phase2RepositoryTest` |
| 31.7 | Run Welcome in a short landscape viewport at maximum font size. The artwork and Next remain visible, and Get started still opens Home. | `OnboardingUiTest` and manual |
| 31.8 | Fresh install on Android 13+. Keep Welcome open, then finish the tour. The notification prompt appears on Home once. Deny it and open the app again. Enable notifications later through Android Settings. | Manual |
| 31.9 | Enable Block screenshots, cold-start the app, open a sheet and check Recent apps. Open a notification while the app is locked and rotate before unlocking. The original request still opens after unlock. | Manual |
| 31.10 | Record general rent with no selected month. The receipt breakdown lists “Rent & dues” once. Got paid identifies the PDF preview that opens after saving when sharing is selected. | `ScreensUiTest`, `HomeTodayUiTest` and manual |

## 32. Payment history and clarity (3.14)

| Case ID | Case | Coverage |
| :--- | --- | :---: |
| 32.1 | Search all receipts by number, reference, tenant or exact amount in rupees with paise. Combine property, status and inclusive date filters, then open the selected receipt. | `PaymentHistoryTest`, `Release314UiTest` |
| 32.2 | Enter an existing UPI reference as a bank reference with different case. Verify the warning and confirm that cancelling leaves the receipt sequence unchanged. An earlier confirmation cannot silently accept a newly recorded duplicate. | `RentRepositoryTest`, `Release314UiTest` |
| 32.3 | Re-enter a reversed reference or record a blank or non-transfer reference. Verify the normal save path. | `RentRepositoryTest` |
| 32.4 | Check Home's selected-month bill label and explanation. Compare Money's chart and month detail when an advance is returned. | `HomeTodayUiTest`, `ScreensUiTest`, `YearOverYearTest` |
| 32.5 | Open a tenant with money owed and an expiring agreement. Use Got paid and Renew from their respective tiles. | `Release314UiTest` |
| 32.6 | Open the first-run recovery card. Try both Drive and Restore from file. Pick a local file from Settings or Home, check the replacement warning, then confirm or cancel. | `Release314UiTest` and manual |

## 33. One street, six views (3.16)

| Case ID | Case | Unit | Device / manual |
| :--- | --- | :---: | :---: |
| 33.1 | Income curve rises to the latest month, never dips, stays in 0..1; cut-away building fits 1–40 units in ≤ 8 floors; stable randomness (`HeroScenesTest`) | ✅ | |
| 33.2 | Settings hero line: locality and city, else phone, else a nudge (`BusinessProfileTest`) | ✅ | |
| 33.3 | Home, Money, Units and Tenants heroes are all 300 dp; the Units and Tenants controls line up (`ScreensUiTest`) | | ✅ |
| 33.4 | Switch between all five tabs on a 360 dp and a 412 dp phone: hero height never changes; no text over a building, door or sign | | 🖐 |
| 33.5 | Open a tenant from Home and from Tenants: the row grows into the 300 dp door hero smoothly; Back reverses it | | 🖐 |
| 33.6 | Tenant door for paid, due, overdue and moved-out tenants: open / ajar / shut with porch lamp / padlock and TO LET | | 🖐 |
| 33.7 | Units: let flats warm, vacant flats dashed; lights come on floor by floor on first open | | 🖐 |
| 33.8 | Money: gold line draws itself, "now" dot pulses; line sits above the tiles and clear of the year switcher and net income | | 🖐 |
| 33.9 | Settings: business name fits on the signboard (try a long name); shine passes across it; checklist card shows under the hero until the profile is complete | | 🖐 |
| 33.10 | Morning, afternoon, sunset and night (change the phone clock): sun or moon and stars move together on every hero | | 🖐 |
| 33.11 | "Remove animations" on: every hero is still and complete on first frame | | 🖐 |
| 33.12 | Largest system font: heroes grow taller instead of clipping; Money's year switcher moves below the title | | 🖐 |
| 33.13 | Tablet two-pane Tenants: the doorstep stays on the right of its pane, text on the left | | 🖐 |
| 33.14 | Dark theme: sky, street and text read the same as in light theme | | 🖐 |

## 34. Consistent finish (3.17)

| Case ID | Case | Unit | Device / manual |
| :--- | --- | :---: | :---: |
| 34.1 | Every secondary button (sheet Cancel, Discard, Choose photo/PDF, Renew, Meter bill, Pick on map, Directions, Skip/Pause, backup options, PDF Save/Print) is the same height, corners and outline, dips when pressed and ticks | | 🖐 |
| 34.2 | Destructive actions (Move out, Delete property/unit/expense, Erase sample data, Remove automatic increase) are red-outlined or red links with a firmer tick | | 🖐 |
| 34.3 | Messages appear in the dark bar with a brass edge (not a grey toast), including after leaving the screen | | 🖐 |
| 34.4 | Discard changes? is a centred card; Keep editing is the main button (`SettingsFormsUiTest`) | | ✅ |
| 34.5 | Field errors show the warning mark in red; save failures show the red banner and TalkBack reads them (`ScreensUiTest` payment error) | | ✅ |
| 34.6 | Payment history filters are pills that highlight when active (`Release314UiTest`) | | ✅ |
| 34.7 | Dark theme: buttons, banners, pills and message bars all readable | | 🖐 |

## 35. Edge to edge, dark heroes and labelled receipts (3.18)

| Case ID | Case | Unit | Device / manual |
| :--- | --- | :---: | :---: |
| 35.1 | On Home, Money, Units, Tenants, Settings and a tenant page, the hero's sky (and stars at night) runs behind the status icons with no band or seam | | 🖐 |
| 35.2 | Scroll each of those screens: once the hero has gone up past the status bar, a matching sky band fades in behind the icons; scrolling back fades it out | | 🖐 |
| 35.3 | Units and Tenants: the property chips / search bar stick just below the status icons, never behind them; below the hero they sit at the same gap as before | | 🖐 |
| 35.4 | Move out and Remind overdue tenants headers show the live sky and a small street at the far right; text stays readable | | 🖐 |
| 35.5 | The road and its brass edge run the full width of every hero on 360, 390 and 412 dp phones and on a tablet | | 🖐 |
| 35.6 | Tenant page: no rangoli in front of the door (any rent state) | | 🖐 |
| 35.7 | Dark theme at midday, sunset and night: heroes are dimmer than in light theme, white text readable (`SkyClockTest` dark sky) | ✅ | 🖐 |
| 35.8 | Properties & units: address card with pin badge, bold first line, "Pinned on map", even Directions / Share buttons; long-press copies the address (`ScreensUiTest` property location) | | ✅ 🖐 |
| 35.9 | Receipt preview, receipt PDF, statement and report PDFs show "Ph: …", "Email: …" and "City, Pin: 560011" (`BusinessProfileTest`, `ScreensUiTest` receipt lines, `SettingsFormsUiTest`) | ✅ | ✅ |
| 35.10 | Loading and empty states on Home and Money keep their content below the status bar | | 🖐 |

## 36. WhatsApp messages and letterhead (3.19)

| Case ID | Case | Unit | Device / manual |
| :--- | --- | :---: | :---: |
| 36.1 | Gentle and firm reminders: month, house no. and amount on labelled bold lines; no "(A-203)" after the month (`ValidationAndReceiptsTest`, `Phase3Test`) | ✅ | 🖐 open in WhatsApp |
| 36.2 | UPI ID appears once in monospace with the payment note; no `upi://` text; turning off "Include UPI" removes the block (`TenancyTest`) | ✅ | 🖐 |
| 36.3 | Share QR with reminder: caption says "Scan the QR code above"; any-amount request reads correctly | | 🖐 |
| 36.4 | Receipt, statement and settlement shares carry the styled caption (`ValidationAndReceiptsTest` receipt caption) | ✅ | 🖐 |
| 36.5 | Settings › Reminders, Remind all and the Welcome tour previews show bold/italic/monospace without the * _ ``` markers | | 🖐 |
| 36.6 | Properties & units: "Share address" shows for a property with only an address; with a pin the message adds Directions (`PropertyLocationTest`) | ✅ | 🖐 |
| 36.7 | Tenants tab hero: no rangoli on the doorstep | | 🖐 |
| 36.8 | Settings hero shows every address line, "Ph:" and "Email:" like the receipt preview; long addresses wrap without hiding the stats | | 🖐 |

## 37. Tenura rename (4.0)

| Case ID | Case | Unit | Device / manual |
| :--- | --- | :---: | :---: |
| 37.1 | Launcher shows "Tenura"; lock screen, Welcome tour, About title and tagline say Tenura (`BrandMarkTest`) | ✅ | 🖐 |
| 37.2 | Installs as `com.tenura.app` beside an older Shiva Shree build | | 🖐 |
| 37.3 | Restore a backup file made by the old app (contains `shivashree.db`); all records and documents come back (`Phase3Test`) | ✅ | 🖐 |
| 37.4 | Drive: backups named `shivashree-backup-…` and `tenura-backup-…` are both listed (`DriveBackupTest`) | ✅ | 🖐 (new OAuth client) |
| 37.5 | Fresh install: business name blank, checklist asks for it, next receipt is RCPT/YEAR/0001; receipts show "Your business name" until set (`BusinessProfileTest`) | ✅ | 🖐 |
| 37.6 | Settings saves (late fee, prefix, reminders) work before a name is set; clearing a saved name is refused | | 🖐 |
| 37.7 | Sample data shows Lakeview Residences, Maple Court Villa and Skyline Heights; sample papers say "TENURA / SAMPLE PAPER" | | 🖐 |
| 37.8 | PDF footers read "Made with Tenura"; backup files are named Tenura-backup-DATE.zip | | 🖐 |

## 38. Google Drive reconnect (4.1)

| Case ID | Case | Unit | Device / manual |
| :--- | --- | :---: | :---: |
| 38.1 | Prompt rules: only with Drive backup on and permission missing; "Later" hides it 12 h (`DriveReconnectTest`) | ✅ | |
| 38.2 | Quiet check runs at most every 30 min on opening (`DriveReconnectTest`) | ✅ | 🖐 |
| 38.3 | Revoke Tenura at myaccount.google.com › Security › Third-party access, reopen the app: the Reconnect card appears with the last backup date and account | | 🖐 |
| 38.4 | Reconnect → Google's screen → Allow: card closes, "Google Drive reconnected · backing up now", Settings shows a fresh verified backup | | 🖐 |
| 38.5 | Later: card hides; it returns after 12 h or on the next check once snooze ends | | 🖐 |
| 38.6 | Nightly run without permission: "Google Drive backup paused" notification; tapping it opens the app with the card | | 🖐 |
| 38.7 | Settings › Automatic backup: "Paused · reconnect Google Drive" and "Reconnect and back up" button | | 🖐 |
| 38.8 | Never shown on the lock screen or Welcome tour; never shown when backups go to a file or are off | | 🖐 |

## 39. Payment filters (4.2)

| Case ID | Case | Unit | Device / manual |
| :--- | --- | :---: | :---: |
| 39.1 | Count and "₹… received" (reversed excluded) beside a 44 dp Filters button; badge shows the number of filters on (`PaymentHistoryTest`) | ✅ | 🖐 |
| 39.2 | Active filters show as chips; tapping one removes it; Clear all removes every filter | | ✅ 🖐 |
| 39.3 | Sheet: property chips, status tabs, date presets select and highlight correctly; From/Through still work and flag a reversed range (`PaymentHistoryTest` presets) | ✅ | ✅ 🖐 |
| 39.4 | Sheet button reads "Show N payments" and updates live; Reset all filters appears only when a filter is on (`Release314UiTest`) | | ✅ |
| 39.5 | Large text and 360 dp width: the row, chips and sheet don't clip or overlap | | 🖐 |

## 40. Backup section (4.3)

| Case ID | Case | Unit | Device / manual |
| :--- | --- | :---: | :---: |
| 40.1 | Status line wording and colour for healthy, stale (>3 days), paused, failed, off and first time (`BackupSummaryTest`) | ✅ | 🖐 |
| 40.2 | First time: one Connect Google Drive button, file card below it (`BackupAndStatesUiTest`) | | ✅ |
| 40.3 | Paused: pill "Paused", main button "Reconnect" runs the backup after Google's screen (`BackupAndStatesUiTest`) | | ✅ 🖐 |
| 40.4 | Turning on "every night" for a file asks where to save, then the Drive switch shows Off · a backup file is saved every night instead | | 🖐 |
| 40.5 | Turning Drive nightly back on says "Nightly backup now goes to Google Drive instead of a file" | | 🖐 |
| 40.6 | Backups (N) opens the sheet; Restore asks to confirm; the app restarts after | | 🖐 |
| 40.7 | Search "backup", "file" or "restore" in Settings shows the whole section; a backup notification scrolls to it | | 🖐 |

## 41. On time, tap to pay, security (4.4)

| Case ID | Case | Unit | Device / manual |
| :--- | --- | :---: | :---: |
| 41.1 | Next 9 AM / 2 AM, once-a-day guards (`OnTimeAndPayLinkTest`) | ✅ | |
| 41.2 | Don't open the app for a day: overdue notification arrives about 9 AM, Drive backup about 2 AM (Settings shows "today, 2:0x AM") | | 🖐 |
| 41.3 | Restart the phone, don't open Tenura: the next 9 AM notification still arrives | | 🖐 |
| 41.4 | Battery Optimized: "Let Tenura run on time" shows; Unrestricted: it disappears on return | | 🖐 |
| 41.5 | With `tenura.payLinkBase` set: reminder has a tappable link; on Android it opens a UPI app with amount and note (`OnTimeAndPayLinkTest`) | ✅ | 🖐 |
| 41.6 | App lock and Block screenshots ask for fingerprint/screen lock both ways; cancelling leaves the switch unchanged | | 🖐 |
| 41.7 | Lock screen shows "Tenura" only | | 🖐 |

## 42. Security and street headers (4.4.1)

| Case ID | Case | Unit | Device / manual |
| :--- | --- | :---: | :---: |
| 42.1 | Enable App lock, press Android Home and reopen Tenura. Cancel the prompt to see the Tenura lock screen, then authenticate and check that the previous screen and scroll position return. | | 🖐 |
| 42.2 | On an emulator without an enrolled credential, try enabling Block screenshots. Settings asks for device setup, the switch stays off, and the app remains visible in captures. | | 🖐 |
| 42.3 | With a device credential, cancel screenshot protection once, then authenticate to turn it on and off. The capture is black only while protection is on. | | 🖐 |
| 42.4 | Fling Tenants until the hero goes offscreen, then scroll back. The sky covers the status icons and the sticky search and filters remain usable. Repeat in light and dark. | | 🖐 |
| 42.5 | Open Payments & receipts and Properties & units in light and dark. Scroll each list and check the sky and road, then open payment filters and check the listed property address actions. | | 🖐 |
| 42.6 | At font scale 1.3 with a narrow portrait viewport, the Home information icon follows the final word on the wrapped line and opens How totals work. | | 🖐 |
| 42.7 | Receipt numbering uses RCPT by default and keeps a configured prefix when the sequence advances or resets for a new year (`ScreenStateTest`). | ✅ | |

## 8. Manual QA checklist (real phone, before going live)

| Case ID | Check | Coverage |
| :--- | --- | :---: |
| 8.0 | Fresh install shows welcome slides once; swipe works; not shown again after Get started | 🖐 |
| 8.1 | Install, add 1 building + 1 house, bulk-add units, add 3 tenants | 🖐 |
| 8.2 | Record UPI payment → receipt opens → Share → WhatsApp shows the PDF | 🖐 |
| 8.3 | WhatsApp reminder button opens chat with the pre-filled message | 🖐 |
| 8.4 | Call button opens dialer | 🖐 |
| 8.5 | Notification permission prompt (Android 13+); overdue notification appears next morning | 🖐 |
| 8.6 | Turn on fingerprint lock → close & reopen app → prompt appears; screen-lock fallback works | 🖐 |
| 8.7 | Save backup file to Drive → add a test payment → restore → test payment gone, app restarts | 🖐 |
| 8.8 | Change phone date to next month → open app → new month's charges appear | 🖐 |
| 8.9a | Bottom bar is fixed (not floating); Record payment button shows on Home only | 🖐 |
| 8.9b | Screen transitions slide smoothly; keyboard Next moves through Add tenant fields | 🖐 |
| 8.9c | All pop-ups rise from the bottom with a centred handle; swipe down closes them | 🖐 |
| 8.9d | Settings: toggling App lock saves instantly and locks from the next time the app is reopened (see 42.1) | 🖐 |
| 8.9e | Settings › Appearance: switch Dark/Light/System — every screen, sheet, status-bar icons and receipts update instantly | 🖐 |
| 8.9f | Display size 90% and 85%: nothing is cut off; Add tenant and Record payment fit better on small phones | 🖐 |
| 8.9 | Rotate screen / dark system theme / large font size — layouts readable | 🖐 |
| 8.9g | Receipt PDF: open on phone and print on A5/A4 — header, amount, seal and signature line fit on one page; long names end with "…" | 🖐 |
| 8.11 | Upgrade test: install the MVP build, add data, install v2.0 over it — everything still there | 🖐 |
| 8.12 | Money tab › Reports: each PDF opens and prints; each CSV opens in Excel / Google Sheets with ₹ and names correct | 🖐 |
| 8.13 | Tenant › QR: scan the on-screen QR with GPay/PhonePe — payee name and amount pre-filled; "Send to tenant" image scans from WhatsApp | 🖐 |
| 8.14 | Meter bill: add Oct and Nov readings; Nov's "previous" is pre-filled with Oct's current | 🖐 |
| 8.15 | Late fee: turn on (₹500, 5 days); next morning an overdue tenant gets one fee; waive it from the statement | 🖐 |
| 8.16 | Move out & settle: add Painting deduction, confirm, share statement PDF; unit shows Vacant | 🖐 |
| 8.17 | Home skyline: watch one full loop (~48 s) — sunrise, clouds and birds, sunset, stars and windows lighting up — no stutter; text stays readable at every moment; light and dark theme | 🖐 |
| 8.18 | Settings › Accessibility › Remove animations on: Home shows a still scene for the current time of day | 🖐 |
| 8.19 | Auto backup: Settings › Automatic backup › Choose Google Drive location → save in My Drive → file appears in Drive within minutes; "Backed up just now" | 🖐 |
| 8.20 | Leave the phone overnight on Wi-Fi → next morning "Backed up N hours ago"; Drive › file › Manage versions shows 2 versions | 🖐 |
| 8.21 | Disaster drill: on a second phone (or after uninstall), install the app → Restore from backup file → pick the Drive file → all tenants, payments and documents back | 🖐 |
| 8.22 | Documents: photograph an Aadhaar card — saved upright and readable when zoomed; add a 5-page PDF agreement — pages scroll; share one to WhatsApp | 🖐 |
| 8.23 | Remind all with 3 overdue tenants: chats open one after another; each message correct; coming back asks "Did you send it?", and "Reminded today" shows only after "Yes, sent" | 🖐 |
| 8.24 | With WhatsApp and WhatsApp Business both installed, choose Business in Settings › Reminders — no "Open with" prompt | 🖐 |
| 8.25 | Overdue notification › "Remind all" opens the Remind screen | 🖐 |
| 8.26 | Hero scenes: open Units, Tenants, Money, Settings — each scene moves gently and its text stays readable. Check at different times of day and in dark theme | 🖐 |
| 8.27 | Units scene: let a vacant unit — one more window is lit next time Units opens | 🖐 |
| 8.28 | Tenant page: an overdue tenant shows nearly-shut doors; record a full payment — balance counts down, brass shimmer, doors swing open, diya flares; moved-out tenant shows the padlock | 🖐 |
| 8.29 | Home clouds: soft single shapes with flat bases, no darker overlapping circles | 🖐 |
| 8.30 | Fresh install → Explore with sample data → visit every tab, a tenant page, Money reports, Remind all, a receipt and the moved-out tenant's settlement | 🖐 |
| 8.31 | Erase sample data → app returns to the empty welcome screen; then add your first real property | 🖐 |
| 8.32 | Settings › About: logo draws itself, name rises in, sparks drift; tap the logo: it presses in like a stamped seal and springs back, a light band sweeps across the towers, two gold rings ripple out and a few star glints twinkle on the ring (about 1.5 s, with a light haptic tick); tapping again restarts it cleanly; with "Remove animations" on, everything shows still and complete | 🖐 |
| 8.33 | App drawer and home screen show "Tenura" in full under the twin-blocks icon; circle/squircle icon shapes don't clip the towers | 🖐 |
| 8.34 | Android 13+ themed icons on: the icon becomes a one-colour silhouette with windows visible | 🖐 |
| 8.35 | A notification shows the white towers in the status bar | 🖐 |
| 8.36 | Receipt PDF and a report PDF show the ringed seal in the header; About page: ring closes around the towers | 🖐 |
| 8.37 | Open Units from Home's link and from the tab bar; tap Home once each time → Home opens | 🖐 |
| 8.38 | Settings: Edit pill clearly visible (light and dark theme); "Send reminders with" boxes are even | 🖐 |
| 8.39 | Dark theme: Money chart bars, Remind-all checkboxes/progress, switches and date picker clearly visible | 🖐 |
| 8.40 | 360 dp phone (e.g. small Android): tenant page header, tabs and actions fit with no clipped text; big amounts shrink, never "…" | 🖐 |
| 8.41 | Tenant → Home and Units → Home: tab cross-fade; bottom bar slides out on detail pages and back in | 🖐 |
| 8.42 | Record payment from the + button: tenant list opens by itself; usual mode preselected; copy a bank SMS then tap "Paste from SMS" | 🖐 |
| 8.43 | Add tenant: "Pick from contacts" fills name and number; rent/maintenance chips appear for a unit with history | 🖐 |
| 8.44 | Add expense in a new month: "Due again" shows the watchman/society bills | 🖐 |
| 8.45 | TalkBack: UPI QR / Remind / Call read their full labels; tabs announce "selected" | 🖐 |
| 8.46 | Tenant page: brass Edit at top right opens Edit tenant; change rent → note says this month stays; save | 🖐 |
| 8.47 | Add a Lease tenant: no rent field, lease amount required; tenant page shows "Tenant · lease", Lease/Monthly stats; move-out says "return lease amount" | 🖐 |
| 8.48 | Parking ₹1,000 + a car: statement shows "Parking · <month>" each month; search Tenants by "4521" | 🖐 |
| 8.49 | Papers tab: photo required; PAN/address/employment recommended; "Emergency contact" → Edit | 🖐 |
| 8.50 | Settings › Reminders: switch style → preview changes; turn off UPI → reminder text has no UPI line | 🖐 |
| 8.51 | Home at 8 am, 2 pm, 6:30 pm, 10 pm: sky matches; skyline buildings fully visible above the trend card | 🖐 |
| 8.52 | All five main tabs extend the sky behind readable status icons. Hero details, controls and scrolling content stay below the bar. The tenant page shows a teal band when scrolled. Date pickers and long sheets leave the status icons readable. | 🖐 |
| 8.53 | Tenant page › Statement: months grouped, Billed vs Received obvious at a glance; tap a payment → receipt; tap "PDF" → preview | 🖐 |
| 8.54 | Tenants: filters Overdue / Due soon / Papers missing; rows uncluttered on a small phone | 🖐 |
| 8.55 | Receipt → Share: preview opens; Share, Save to phone (Downloads) and Print all work | 🖐 |
| 8.56 | Money › Reports › PDF and the settlement statement open in preview; CSV still shares directly | 🖐 |
| 8.57 | Print a report on paper / Save as PDF: colours, pills and page numbers look right | 🖐 |
| 8.10 | Enter all real 34 units and tenants; compare totals with your notebook for one month | 🖐 |

## UI/UX fixes (UxFixesUiTest, BillingEngineTest, PortfolioTest, RentRepositoryTest)

| # | Case | Expected | Status |
|---|---|---|---|
| UX.1 | Add a tenant who moves in today, due day already past | first bill due today, "Due", no late fee | ✅ |
| UX.2 | Record a payment when nothing is owed | month is the next unpaid one | ✅ |
| UX.3 | Remind a tenant who owes three months | message names the whole range | ✅ |
| UX.4 | Part payment | RECEIVED seal and "Balance still due" on card, PDF and caption | ✅ |
| UX.5 | Back or Cancel on a changed form | asks; Keep editing keeps the text | ✅ |
| UX.6 | Same tenant, amount and day twice | "Same payment again?"; Go back is the main button | ✅ |
| UX.7 | Type in Add tenant and Add property, phone sideways, then Tab to the next field | field stays visible, no crash | ✅ (device) |
| UX.8 | Home "owed to you in all" with one tenant in advance | the advance doesn't lower the total | ✅ |

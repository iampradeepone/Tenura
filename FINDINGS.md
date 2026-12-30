# Tenura 3.13 release audit

> **Signed release candidate**
>
> Version code 28 · 1 December 2026

The builds and automated checks used the installed Android SDK and JDK 21. The device runner and signed-APK smoke checks used clean Android 17 emulators. The existing 3.12 debug installation on the owner's emulator was left intact.

**On this page** · [Build and tests](#build-and-test-evidence) · [Issues and fixes](#issues-reproduced-and-fixed) · [Device checks](#device-and-workflow-checks) · [Open checks](#open-release-checks)

> [!NOTE]
> The `qa/` links record the original evidence paths. Those files are absent from this checkout.

## Build and test evidence

| Check | Result |
|---|---|
| Gradle debug and signed release, including release lint | Passed |
| JVM suite | 255 passed, 0 failed, 0 skipped |
| Connected Android 17 suite | 156 passed, 0 failed, 0 skipped |
| Install and launch | Signed APK installed and opened on clean Android 17. In-place update with the same key preserved the sample records. |
| Baseline profile | Profile files are in the APK. ProfileInstaller logged profile installation and the emulator reported ARM64 `speed-profile` compilation. |
| Package | 10,525,145 bytes. The signed APK passed 16 KB ZIP alignment. Gradle packaged the AndroidX graphics-path library unstripped, and its native load segments are 16 KB aligned. |

[Gradle evidence](qa/gradle-release-verification.log) · [APK verification](qa/apk-verification.txt) · [Rebuild and signing steps](README.md#build-a-signed-release).

## Issues reproduced and fixed

<details>
<summary><strong>Restore</strong> · Blocker</summary>

**Reproduction and cause**

Import an unrelated SQLite database with a valid SQLite header. The old code accepted the header as proof of a valid backup and replaced the app database.

**Fix and verification**

`BackupManager.kt` opens the staged file with Room and runs integrity and foreign-key checks before replacing live data. It swaps the database last and restores staged documents on a failed swap. The test `unrelatedSqliteFileLeavesLiveRecordsInPlace` failed on the old code and now checks that the original records survive.

</details>

<details>
<summary><strong>Receipt counter after restore</strong> · Major</summary>

**Reproduction and cause**

Make a backup at sequence 41, issue receipt 42, then restore the old file on the same phone. The counter was restored to 41, so 42 could be issued again.

**Fix and verification**

`BackupManager.kt` preserves the higher of the local and restored counters. `restoringAnOlderBackupRetainsTheHighestIssuedReceiptSequence` reproduced the reset and verifies the higher counter after reopening the database.

</details>

<details>
<summary><strong>Receipt counter after a clock rollback</strong> · Major</summary>

**Reproduction and cause**

Issue a receipt in 2027, then put the phone back in 2026. The numbering helper reset any time the year changed.

**Fix and verification**

`domain/Receipts.kt` continues the current receipt series until the clock reaches a later year. `receiptNumberKeepsAdvancingAfterClockMovesBackIntoLastYear` failed before the change.

</details>

<details>
<summary><strong>Overdue notification, Mark paid</strong> · Blocker</summary>

**Reproduction and cause**

After ₹1,000 of a ₹37,000 debt has been paid, send four simultaneous Mark paid requests. All four read ₹36,000 before any write. The regression reproduced four payments of ₹36,000 each.

**Fix and verification**

`RentRepository.kt` reads and records the balance in one Room transaction. `PaymentActionReceiver.kt` checks whether the phone is locked and serializes action feedback. `Notifier.kt` keeps a successful payment's Undo notice if a duplicate arrives. `concurrentMarkPaidUsesRemainingBalanceOnce` expects one ₹36,000 payment and a zero balance.

</details>

<details>
<summary><strong>Undo bar</strong> · Major</summary>

**Reproduction and cause**

Start an Undo that takes time, then delete a second item before the first Undo completes. The older completion message displaced and finalized the newer delete.

**Fix and verification**

`ui/components/Undo.kt` publishes the completion message only when the bar is free. `finishingAnUndoDoesNotReplaceTheNextDelete` checks that the second delete stays undoable. The timing failure was captured in the test results.

</details>

<details>
<summary><strong>Welcome, short landscape</strong> · Major</summary>

**Reproduction and cause**

On a 360 dp phone with the largest system font, rotate Welcome to landscape. The caption squeezed the illustration out and Next was clipped.

**Fix and verification**

`ui/onboarding/OnboardingScreen.kt` places the illustration beside the caption in landscape, scrolls the copy and keeps slide actions reachable. `welcomeControlsStayReachableInShortLandscapeAtLargeFont` reproduced the failure and exercises all four slides through Get started. [Before](qa/screenshots/welcome-landscape-before.png) · [After](qa/screenshots/welcome-landscape-after.png)

</details>

<details>
<summary><strong>Welcome permission prompt</strong> · Minor</summary>

**Reproduction and cause**

Open a clean install on Android 13 or later. The notification dialog covered the first slide.

**Fix and verification**

`MainActivity.kt` asks after Home opens. `MessagingPrefs.kt` records the request for that installation and the Android backup XML excludes the flag. The signed emulator pass denied permission and relaunched Home without a second prompt. [Before](qa/screenshots/welcome-permission-before.png) · [Welcome after](qa/screenshots/welcome-permission-after.png) · [Prompt on Home](qa/screenshots/home-permission.png)

</details>

<details>
<summary><strong>Welcome and lock status icons</strong> · Minor</summary>

**Reproduction and cause**

On a light-theme installation, the system status icons stayed dark against the teal startup screens.

**Fix and verification**

`MainActivity.kt` selects light status icons for startup screens. Welcome was checked visually on the signed build.

</details>

<details>
<summary><strong>Pending notification link and screenshot setting</strong> · Major</summary>

**Reproduction and cause**

Recreation before a pending notification route was consumed lost the request. The screenshot window flag was first set after Compose started.

**Fix and verification**

`MainActivity.kt` saves the pending request in the Activity state and applies the saved screenshot policy before setting content. The combined lock, rotate and notification redirect still needs a device pass.

</details>

<details>
<summary><strong>Receipt and PDF wording</strong> · Minor</summary>

**Reproduction and cause**

Use Got paid without a specific month. The receipt and PDF displayed “Rent & dues · Rent & dues” because both assembled the label by prefixing the fallback period string.

**Fix and verification**

`domain/Receipts.kt`, `RentRepository.kt`, `ReceiptScreen.kt` and `ReceiptPdf.kt` share one breakdown definition. `generalRentReceiptListsRentAndDuesOnceInItsBreakdown` reproduced the repeated wording. [Before](qa/screenshots/receipt-breakdown-before.png) · [After](qa/screenshots/receipt-breakdown-after.png)

</details>

<details>
<summary><strong>Got paid sharing hint</strong> · Minor</summary>

**Reproduction and cause**

Save with sharing selected. The app described launching WhatsApp. The next screen is the PDF preview with save, print and share controls.

**Fix and verification**

`ui/payment/QuickPay.kt` names the preview. The updated `quickPaySheetIsPrefilled` assertion failed on the previous text. [Before](qa/screenshots/got-paid-before.png) · [After](qa/screenshots/got-paid-after.png)

</details>

<details>
<summary><strong>Android 17 device test runner</strong> · Blocker for QA</summary>

**Reproduction and cause**

The original suite reported 100 failures in 147 tests. Espresso 3.6.1 called the removed reflective `InputManager.getInstance` API in all 98 Compose tests.

**Fix and verification**

`gradle/libs.versions.toml` uses Espresso 3.7.0 with its matching test runner and JUnit extension. The update affects instrumentation dependencies. [AndroidX test release notes](https://developer.android.com/jetpack/androidx/releases/test#espresso-3.7.0)

</details>

<details>
<summary><strong>Sample-data and UI assertions</strong> · Minor</summary>

**Reproduction and cause**

Sample assertions expected the tenant counts from before Arjun was added. UI tests expected exact pixel division, scrolled a horizontal chip row without first scrolling the form vertically, used the old Welcome title semantics, or selected text by a parent tag.

**Fix and verification**

Corrected the original tests in `SampleDataRepositoryTest`, `PolishUiTest`, `ScreensUiTest`, `SettingsFormsUiTest`, `StatementAndPdfUiTest` and `TenancyUiTest`. Pixel allocation may differ by one pixel. The chip tests still use real taps and now scroll the correct containers. Sample tests verify 10 active leases, 11 total and Arjun's presence.

</details>

<details>
<summary><strong>Settings version caption</strong> · Minor</summary>

**Reproduction and cause**

Open Settings › Help & about in 3.13. The About row still contained a literal 3.12 even though the About screen showed the installed package version.

**Fix and verification**

`SettingsScreen.kt` now reads the package version for the caption. [Before](qa/screenshots/settings-version-before.png) · [After](qa/screenshots/settings-version-after.png)

</details>

<details>
<summary><strong>Historical migrations</strong> · Major QA gap</summary>

**Reproduction and cause**

The suite exercised v1 through the migration chain but had no independently opened fixtures starting at v2, v3 or v4.

**Fix and verification**

Added real SQLite fixtures opened by Room with Unicode names, expenses, documents, vehicles, settings and receipt counters in `Phase2RepositoryTest.kt`.

</details>

<details>
<summary><strong>Tenants tablet compiler warning</strong> · Polish</summary>

**Reproduction and cause**

Build 3.12. The two-pane branch performed an always-true second null check.

**Fix and verification**

`TenantsScreen.kt` binds the width and detail check at the branch. The phone and tablet dispatch remain separate.

</details>

## Device and workflow checks

Signed-release smoke screenshots use the built-in sample data. [Empty Home](qa/screenshots/empty-home.png) · [Home](qa/screenshots/sample-home-412.png) · [Units](qa/screenshots/units-412.png) · [Tenants](qa/screenshots/tenants-412.png) · [Tenant ledger](qa/screenshots/tenant-ledger-412.png).

On 1 December the Home snapshot showed ₹41,500 collected against ₹1,91,000 billed. The remaining ₹1,49,500 and 21% display matched the subtraction and whole-percentage calculation. Home identified one overdue tenant with ₹59,500 outstanding. The overdue filter opened that tenant, whose ledger showed ₹1,18,000 billed minus ₹58,500 paid.

Got paid recorded the ₹59,500 balance as `RCPT/2026/0001`. The in-app receipt spelled out the amount, the one-page PDF saved in Downloads, and Share opened Android’s chooser. A reversal kept the receipt number, and Undo restored its paid status. The Home collection total rose by ₹19,500, the December share of the payment. The other ₹40,000 covered older bills. [Reversed receipt](qa/screenshots/receipt-reversed.png) · [Undo confirmation](qa/screenshots/receipt-undo.png).

Money showed ₹11,26,368 received less ₹1,70,850 spent, yielding ₹9,55,518 net. December cash receipts were ₹1,01,000, matching the prior ₹41,500 plus the ₹59,500 payment. [Money overview](qa/screenshots/money-412.png).

The local backup picker wrote a valid ZIP. Erasing the sample data returned Home to the empty state, and restoring the ZIP reopened Home with 12 units and ₹61,000 allocated to December. The disconnected Drive flow displayed Google’s no-network message. [Restored Home](qa/screenshots/restore-home.png).

The signed release also ran at 360 dp with maximum font size in portrait and landscape, and at 768 dp with the Tenants list and detail pane both visible. The tablet smoke pass exercised Light, Dark and the 85%, 90% and 100% display settings. Enabling Block screenshots set the secure window flag on the 360 dp emulator with 3-button navigation, blanked the app in captures and hid its content in Recents. [Small phone](qa/screenshots/empty-home-360-large-font.png) · [Two-pane Tenants](qa/screenshots/tenants-tablet.png) · [Dark at 100%](qa/screenshots/tenants-tablet-dark-large.png) · [Blocked capture](qa/screenshots/screenshot-blocked.png) · [Recents preview](qa/screenshots/recents-screenshot-blocked.png).

App lock prompted for the test device credential on a cold start and opened Home after the correct PIN. The Android crash buffers for the two QA emulators contained no fatal entry for the app during the smoke runs.

## Open release checks

| Area | Status and next check |
|---|---|
| Android 9 and 14/15 coverage | The only bootable installed image was Android 17. Official ARM system-image downloads repeatedly timed out. Repeat the checklist on a small Android 8/9 phone and a 412 dp Android 14/15 phone. |
| Physical performance and accessibility | A production device pass is still needed for TalkBack, all three display sizes in both themes, gesture and 3-button navigation, keyboard and inset changes, cancelled predictive-back gestures, and release animation and memory profiling on budget and mid-range phones. |
| Drive sign-in and restore | Live Drive OAuth against the new release certificate and a fresh-device recovery need a Google Cloud OAuth client and a test Google account. The on-device no-network path and independent local restore passed. |
| Receipt recovery on a wiped phone | A fresh installation can recover the counter stored in its selected backup. An older backup cannot supply receipt numbers issued after it was made if the phone has no newer local state. Verify the latest backup before replacing a lost phone. |
| Backup concurrency and recovery | The new restore code validates before swapping and can roll back file errors. Sudden process or power loss between replacing documents and the database remains untested. Simultaneous manual and scheduled Drive operations also still need coverage because the Drive transport uses shared staging filenames. |
| Notification limits and lifecycle | The unit tests cover the six-tenant threshold and routing format. Lock-screen redaction, notification taps while killed or app-locked, agreement-ending alerts, reboot scheduling, and actual WhatsApp handoff still need system-level end-to-end checks. Lease IDs spaced 1,000 apart can collide in notification IDs. |
| Full screen matrix and diagnostics | Individual Compose, repository and signed smoke checks do not cover every screen, sheet, data size, reversal, document type and environment combination in the handoff. Collect StrictMode, profiler, ANR and memory evidence on physical devices. |

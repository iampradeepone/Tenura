# Tenura on Google Play: start here

| Item | Value |
|---|---|
| App name | Tenura: Rent & Tenant Manager |
| Package name | `com.tenura.app` (permanent after the first upload) |
| Version | 4.5.0 (version code 57) |
| Android | Runs on Android 8.0 and later, targets Android 16 (API 36) |
| Default language | English (India), en-IN |
| Type and price | App, Free (a free app can't be made paid later) |
| Category | Business |
| Countries | India |

## What's in this folder

| Folder or file | Use it for |
|---|---|
| `01-release/` | The signed `.aab`, its checksum and the release notes |
| `02-store-listing/` | App name, short and full description, ready to paste |
| `03-console-answers.md` | Every App content question, with the answer and why |
| `04-graphics/` | Icon, feature graphic, 8 phone, 7 seven-inch and 7 ten-inch screenshots |
| `05-privacy-policy/` | The web page to host |
| `06-testing-and-production.md` | Closed test plan and the production access questions |
| `tools/` | Regenerates the privacy policy for the app and the web together |

## Only you can provide

- [ ] A Google Play developer account (one-time fee, identity check)
- [ ] A support email. Google shows it publicly on the store page
- [ ] The privacy policy's web address (step 1)
- [ ] At least 12 testers, if your personal account was created after 13 November 2023

## Steps, in order

1. **Host the privacy policy.** Put `05-privacy-policy/index.html` on any public web page. With GitHub Pages: create a public repository `tenura-privacy`, upload the file, then Settings › Pages › branch **main**, folder **/ (root)**. The address will be `https://iampradeepone.github.io/tenura-privacy/`. Open it in a private window to check.
2. **Create the app** in Play Console with the values above.
3. **Choose the signing key before the first upload.** See "Signing" below. It can't easily be changed later.
4. **Fill in the store listing** from `02-store-listing/` and `04-graphics/`.
5. **Fill in App content** from `03-console-answers.md`.
6. **Upload** `01-release/Tenura-4.5.0-57.aab` to Internal testing first, and install it from Play on a real phone.
7. **Make Google Drive work.** See "Google Drive" below, then test connect, back up and restore on that phone.
8. **Run the closed test**, then apply for production: `06-testing-and-production.md`.

## Signing

The bundle is signed with your key in `~/Library/Application Support/Tenura/Release signing/`. **Back up that folder somewhere safe and private.** Never put it in GitHub.

SHA-1 of that key: `62:DF:A4:1E:16:89:E5:56:0A:06:A7:16:C0:41:35:93:ED:09:80:3F`

| Choice in Play Console | What it means |
|---|---|
| **Google makes the app signing key** (the default) | Simplest and safest. A phone that already has Tenura installed from a file can't update to the Play version: save a backup file, uninstall, install from Play, then restore. |
| **Upload your own key** | Phones with a copy signed by this key update normally, and the Drive setup for this key keeps working. You must never lose or leak the key. |

If only you have Tenura installed today, choose the default. Debug builds from Android Studio can't update to the Play version either way.

## Google Drive

Drive sign-in fails in the Play version until Google Cloud knows the key Play signs with.

1. Play Console: open the App signing page and copy the **App signing key certificate** SHA-1.
2. Google Cloud console: Google Auth Platform › Clients › Create client › Android, package `com.tenura.app`, and that SHA-1.
3. Google Auth Platform › Audience: **Publish app**. While it says Testing, only listed test users can connect.
4. Google Auth Platform › Branding: add the privacy policy address and support email.

## Checked before packing

- 299 unit tests and 188 device tests passed on this code
- Bundle signature verified, not debuggable, 16 KB page size supported
- The signed release build itself was installed on a test emulator and used for every screenshot

Not checked: Google Drive sign-in, a real WhatsApp send, UPI scanning, or installing from Play. These need your accounts and a real phone.

Before every later upload, raise `versionCode` in `app/build.gradle.kts`; Play refuses a number it has seen.

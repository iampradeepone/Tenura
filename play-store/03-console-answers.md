# Play Console questions and answers

Based on what version 4.5.0 actually does. Google sometimes rewords these forms; if a question isn't here, answer from the facts in "What the app does with data" at the end.

## Create app

| Question | Answer |
|---|---|
| App name | Tenura: Rent & Tenant Manager |
| Default language | English (India), en-IN |
| App or game | App |
| Free or paid | Free |
| Developer Program Policies, US export laws | Read and accept (these are your declarations) |

## Store settings

| Question | Answer |
|---|---|
| Category | Business |
| Tags | Choose the closest offered, such as property management or accounting |
| Contact email | Your support email (public) |
| Phone, website | Optional |

## App content

| Section | Answer |
|---|---|
| **Privacy policy** | The web address from README step 1. The same text is in the app under Settings › About › Privacy policy. |
| **Ads** | No, my app does not contain ads |
| **Sign-in details (App access)** | All functionality is available without special access. App lock is off by default. |
| **Target audience** | 18 and over only |
| **Could the store listing unintentionally appeal to children?** | No |
| **News app** | No |
| **Government app** | No |
| **Health apps** | My app does not have any health features |
| **Financial features** | My app doesn't provide any financial features |
| **Advertising ID** | No, my app does not use an advertising ID (the permission isn't in the bundle) |
| **Permissions declaration** | Not expected. The app doesn't request SMS, call log, contacts, location, camera, photo library, all-files or exact-alarm access. |

**Why "no financial features":** Tenura keeps records. It doesn't hold or move money, lend, or give credit. The UPI QR code is paid in the tenant's own UPI app, directly to the owner. If a reviewer disagrees, explain it with these words.

**If there is a box for reviewer notes:**

> No login is needed. On the first screen tap Skip, then "Explore with sample data" to fill the app with fictional tenants and payments. Google Drive backup is optional and uses the reviewer's own Google account. WhatsApp and UPI buttons open those separate apps if they are installed.

## Content rating questionnaire

| Question | Answer |
|---|---|
| Email | Your support email |
| Category | All other app types (utility, productivity, communication or other) |
| Violence, fear, sexual content, nudity | No |
| Offensive language | No |
| Drugs, alcohol, tobacco | No |
| Gambling, real or simulated | No |
| Can users interact or exchange content with other users in the app? | No. Sharing opens other apps such as WhatsApp. |
| Does it share the user's current location with other users? | No |
| Can users buy digital goods? | No |
| Is it a web browser or search engine? | No |
| Is it mainly a news or educational product? | No |

This should give the lowest rating. The final rating comes from the questionnaire.

## Data safety

Google counts data as "collected" when the app sends it off the phone. The developer receives nothing, but the optional Drive backup does send records to the owner's own Google Drive. These answers declare that, which is the cautious choice.

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **Yes** |
| Is all collected user data encrypted in transit? | **Yes** (HTTPS) |
| Account creation | My app does not allow users to create an account |
| Can users log in with accounts created outside the app? | No. Connecting Drive gives backup permission; it isn't a login. |
| Do you provide a way for users to request that their data is deleted? | **Yes.** Owners delete it themselves; steps are in the privacy policy under "Keeping and deleting data". If a link is asked for, use the privacy policy address. |
| Independent security review | No |
| UPI badge | No |

Tick these data types:

| Category | Types |
|---|---|
| Personal info | Name, Email address, Address, Phone number, Other info (ID proof, PAN, vehicles, work details) |
| Financial info | User payment info (UPI ID), Other financial info (rent, payments, expenses) |
| Photos and videos | Photos |
| Files and docs | Files and docs |

For **every** type above, give the same answers:

| Question | Answer |
|---|---|
| Collected, shared, or both? | **Collected** only |
| Processed ephemerally? | No |
| Required, or can users choose? | **Users can choose** |
| Why is it collected? | **App functionality** only |

**Why "not shared":** Drive backup, WhatsApp messages and shared PDFs happen only when the owner chooses them, which Google doesn't count as sharing.

**Leave unticked:** Location (the app never reads the phone's location; owners type an address or move a map pin), Contacts (Android's picker returns only the one contact chosen), Messages, Calendar, Audio, Health, App activity, Web browsing, App info and performance (crash reports leave only if the owner shares one), Device or other IDs.

## Pricing and distribution

| Question | Answer |
|---|---|
| Countries | India |
| Devices | Phones and tablets |
| In-app products or subscriptions | None |

## Graphics upload

| Play Console field | Files |
|---|---|
| App icon | `04-graphics/app-icon-512.png` (512 × 512) |
| Feature graphic | `04-graphics/feature-graphic-1024x500.png` |
| Phone screenshots | `04-graphics/phone/` (8, 1440 × 2560) |
| 7-inch tablet screenshots | `04-graphics/tablet-7-inch/` (7, 1080 × 1920) |
| 10-inch tablet screenshots | `04-graphics/tablet-10-inch/` (7, 1800 × 3200) |
| Video | Leave empty |

All people, homes and payments shown are the app's fictional sample data, and phone numbers are hidden.

## What the app does with data

- Records are kept in the app's private storage on the phone. There is no Tenura server, analytics, advertising or tracking code.
- Leaves the phone only by: the optional Google Drive backup, Android's own backup if the phone has it on, map pictures from OpenStreetMap while choosing a property's location, and things the owner shares.
- Permissions: internet, notifications, biometric or fingerprint, run at startup. Background-work libraries add wake lock, network state and foreground service.

package com.tenura.app.domain

/**
 * The privacy policy shown in About. Generated with the web page by play-store/tools/privacy_policy.py, so the two
 * always match: edit it there, not here.
 */
object PrivacyPolicy {
    const val UPDATED = "30 December 2026"

    data class Section(val title: String, val points: List<String>)

    val sections = listOf(
        Section("In short", listOf(
            "Tenura is a rent book for home owners. Your records stay on your phone. The developer has no server, can't see your records, and doesn't sell data. Tenura has no ads, analytics or tracking.",
        )),
        Section("Who this covers", listOf(
            "This policy covers the Tenura Android app (com.tenura.app). \"The developer\" is the developer named on Tenura's Google Play page.",
        )),
        Section("What you enter", listOf(
            "Your business details: name, address, phone, email, PAN and UPI ID. PAN and email are optional.",
            "Tenant details you choose to add: name, phone numbers, email, address, ID proof, PAN, work or college, emergency contact and vehicles.",
            "Rent records: rent, deposits, bills, payments, receipts, expenses and notes.",
            "Photos and files you add, such as agreements and ID proofs.",
            "Property addresses and the spots you pin on the map. Tenura does not read your phone's location.",
        )),
        Section("How it is used", listOf(
            "Only to run the app for you: bills, reminders, receipts, reports, documents and backups. It is never used for advertising or profiling.",
        )),
        Section("When data leaves your phone", listOf(
            "Google Drive backup, only if you connect it: a backup with your records and documents goes to a private Tenura folder in your own Google Drive. Tenura can't see your other Drive files.",
            "Android's own backup: if it is on in your phone's settings, Android may save Tenura's database and settings to your Google account.",
            "Property map: opening it asks OpenStreetMap for map pictures. OpenStreetMap receives your internet address, the map area viewed, and the app's name and version, but no tenant or rent records.",
            "Things you send: reminders, receipts, reports, backup files, calls and directions open the app you choose, such as WhatsApp or Google Maps, with the details needed.",
            "Crash reports: saved on your phone and sent only if you choose to share one.",
        )),
        Section("Permissions", listOf(
            "Internet: Google Drive backup and property map.",
            "Notifications: rent and backup alerts.",
            "Fingerprint, face or screen lock: the optional app lock. Android does the check; Tenura never receives your fingerprint or face.",
            "Run at startup: sets the daily alerts and nightly backup again after a restart.",
            "Contacts, photos and files are opened through Android's own pickers, so Tenura only gets the item you pick.",
        )),
        Section("Security", listOf(
            "Records are kept in the app's private storage. Data sent to Google Drive and OpenStreetMap is encrypted on the way (HTTPS).",
            "Backup files are not locked with a password, so keep any you save or share somewhere safe.",
        )),
        Section("Keeping and deleting data", listOf(
            "Records stay until you delete them. Clearing the app's storage or uninstalling Tenura removes everything it keeps on the phone. Files you saved elsewhere stay until you delete them.",
            "To delete Google Drive backups: open Google Drive on the web, then Settings, Manage apps, Tenura, Options, Delete hidden app data. Android's own backups can be deleted in Google Drive under Storage, Backups.",
            "Tenura has no accounts, and the developer holds no copy of your data to delete.",
        )),
        Section("Your tenants' information", listOf(
            "You decide which tenant details to record. Please collect only what you need, tell your tenants, and follow the laws that apply to you.",
        )),
        Section("Children", listOf(
            "Tenura is made for adults who let out property. It is not meant for children.",
        )),
        Section("Changes and contact", listOf(
            "If this policy changes, the date above changes too. For questions, use the developer contact email on Tenura's Google Play page.",
        )),
    )
}

"""One source for the privacy policy: writes the in-app text (PrivacyPolicy.kt) and the web page (privacy-policy.html)."""
import html, pathlib
ROOT = pathlib.Path(__file__).resolve().parents[2]
UPDATED = "30 December 2026"
S = [
 ("In short", ["Tenura is a rent book for home owners. Your records stay on your phone. The developer has no server, can't see your records, and doesn't sell data. Tenura has no ads, analytics or tracking."]),
 ("Who this covers", ["This policy covers the Tenura Android app (com.tenura.app). \"The developer\" is the developer named on Tenura's Google Play page."]),
 ("What you enter", [
  "Your business details: name, address, phone, email, PAN and UPI ID. PAN and email are optional.",
  "Tenant details you choose to add: name, phone numbers, email, address, ID proof, PAN, work or college, emergency contact and vehicles.",
  "Rent records: rent, deposits, bills, payments, receipts, expenses and notes.",
  "Photos and files you add, such as agreements and ID proofs.",
  "Property addresses and the spots you pin on the map. Tenura does not read your phone's location."]),
 ("How it is used", ["Only to run the app for you: bills, reminders, receipts, reports, documents and backups. It is never used for advertising or profiling."]),
 ("When data leaves your phone", [
  "Google Drive backup, only if you connect it: a backup with your records and documents goes to a private Tenura folder in your own Google Drive. Tenura can't see your other Drive files.",
  "Android's own backup: if it is on in your phone's settings, Android may save Tenura's database and settings to your Google account.",
  "Property map: opening it asks OpenStreetMap for map pictures. OpenStreetMap receives your internet address, the map area viewed, and the app's name and version, but no tenant or rent records.",
  "Things you send: reminders, receipts, reports, backup files, calls and directions open the app you choose, such as WhatsApp or Google Maps, with the details needed.",
  "Crash reports: saved on your phone and sent only if you choose to share one."]),
 ("Permissions", [
  "Internet: Google Drive backup and property map.",
  "Notifications: rent and backup alerts.",
  "Fingerprint, face or screen lock: the optional app lock. Android does the check; Tenura never receives your fingerprint or face.",
  "Run at startup: sets the daily alerts and nightly backup again after a restart.",
  "Contacts, photos and files are opened through Android's own pickers, so Tenura only gets the item you pick."]),
 ("Security", [
  "Records are kept in the app's private storage. Data sent to Google Drive and OpenStreetMap is encrypted on the way (HTTPS).",
  "Backup files are not locked with a password, so keep any you save or share somewhere safe."]),
 ("Keeping and deleting data", [
  "Records stay until you delete them. Clearing the app's storage or uninstalling Tenura removes everything it keeps on the phone. Files you saved elsewhere stay until you delete them.",
  "To delete Google Drive backups: open Google Drive on the web, then Settings, Manage apps, Tenura, Options, Delete hidden app data. Android's own backups can be deleted in Google Drive under Storage, Backups.",
  "Tenura has no accounts, and the developer holds no copy of your data to delete."]),
 ("Your tenants' information", ["You decide which tenant details to record. Please collect only what you need, tell your tenants, and follow the laws that apply to you."]),
 ("Children", ["Tenura is made for adults who let out property. It is not meant for children."]),
 ("Changes and contact", ["If this policy changes, the date above changes too. For questions, use the developer contact email on Tenura's Google Play page."]),
]
k = lambda s: '"' + s.replace('\\','\\\\').replace('"','\\"').replace('$','\\$') + '"'
kt = ["package com.tenura.app.domain", "", "/**", " * The privacy policy shown in About. Generated with the web page by play-store/tools/privacy_policy.py, so the two",
      " * always match: edit it there, not here.", " */", "object PrivacyPolicy {", f"    const val UPDATED = {k(UPDATED)}", "",
      "    data class Section(val title: String, val points: List<String>)", "", "    val sections = listOf("]
for t, ps in S:
    kt += [f"        Section({k(t)}, listOf("] + [f"            {k(p)}," for p in ps] + ["        )),"]
kt += ["    )", "}", ""]
(ROOT/"app/src/main/java/com/tenura/app/domain/PrivacyPolicy.kt").write_text("\n".join(kt))
e = lambda s: html.escape(s, quote=False)
body = "".join(f"<h2>{e(t)}</h2>\n" + (f"<p>{e(ps[0])}</p>\n" if len(ps)==1 else "<ul>\n"+"".join(f"<li>{e(p)}</li>\n" for p in ps)+"</ul>\n") for t, ps in S)
(ROOT/"play-store/05-privacy-policy").mkdir(exist_ok=True)
(ROOT/"play-store/05-privacy-policy/index.html").write_text(f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>Tenura privacy policy</title>
<style>
body{{margin:0;background:#f4f8f8;color:#13201f;font:17px/1.6 system-ui,sans-serif}}
header{{background:#0e4a57;color:#fff;padding:40px 20px}} main,header>div{{max-width:680px;margin:0 auto}}
main{{padding:12px 20px 60px}} h1{{margin:0;font-size:30px;line-height:1.2}} header p{{margin:8px 0 0;color:#fbddа8}}
h2{{font-size:20px;margin:32px 0 6px;color:#0e5363}} p{{margin:0}} ul{{margin:0;padding-left:22px}} li{{margin:6px 0}}
</style>
</head>
<body>
<header><div><h1>Tenura privacy policy</h1><p>Last updated {UPDATED}</p></div></header>
<main>
{body}</main>
</body>
</html>
""".replace("fbddа8","fbdda8"))

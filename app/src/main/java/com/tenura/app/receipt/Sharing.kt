package com.tenura.app.receipt

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

object Sharing {

    private fun authority(context: Context) = context.packageName + ".fileprovider"

    /** Opens the share sheet with the receipt PDF (WhatsApp, Gmail, Drive, …). */
    fun sharePdf(context: Context, file: File, message: String) {
        val uri = FileProvider.getUriForFile(context, authority(context), file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        start(context, Intent.createChooser(send, "Share receipt"))
    }

    /** Shares any file from the app cache (PDF report, CSV for Excel, PNG payment request). */
    fun shareFile(context: Context, file: File, mime: String, message: String, title: String = "Share", packageName: String? = null) {
        val uri = FileProvider.getUriForFile(context, authority(context), file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newUri(context.contentResolver, file.name, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            if (message.isNotBlank()) putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (packageName != null) send.setPackage(packageName)
        start(context, Intent.createChooser(send, title))
    }

    /** Writes text (e.g. CSV) to the shared cache folder and returns the file. */
    fun writeText(context: Context, fileName: String, text: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        return File(dir, safeName(fileName)).apply { writeText(text, Charsets.UTF_8) }
    }

    /** File names without characters that some apps reject. */
    fun safeName(name: String): String = name.replace(Regex("[^A-Za-z0-9._ -]"), "-").replace(' ', '-')

    /** Opens a wa.me link (WhatsApp chat with pre-filled text). False when nothing on the phone could open it. */
    fun openWhatsApp(context: Context, url: String, packageName: String? = null): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { if (packageName != null) setPackage(packageName) }
        return start(context, intent, fallback = "WhatsApp is not installed")
    }

    /** Hands a UPI payment request to an installed UPI app. */
    fun openUpi(context: Context, uri: String) {
        start(context, Intent(Intent.ACTION_VIEW, Uri.parse(uri)), fallback = "No UPI app is installed")
    }

    /** Opens a stored document (PDF/photo) in the phone's viewer. */
    fun view(context: Context, uri: Uri, mime: String) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        start(context, intent, fallback = "No app found to open this file")
    }

    /** Shares a stored document through WhatsApp, Gmail, Drive … */
    fun shareUri(context: Context, uri: Uri, mime: String, title: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        start(context, Intent.createChooser(send, "Share $title"))
    }

    fun openLink(context: Context, url: String) {
        start(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)), fallback = "No app can open this link")
    }

    fun shareText(context: Context, text: String, title: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        start(context, Intent.createChooser(send, title))
    }

    fun dial(context: Context, tenDigitPhone: String) {
        start(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:+91$tenDigitPhone")))
    }

    private fun start(context: Context, intent: Intent, fallback: String = "No app found to do this"): Boolean =
        try {
            if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, fallback, Toast.LENGTH_SHORT).show()
            false
        }
}

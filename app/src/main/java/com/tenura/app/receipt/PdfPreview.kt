package com.tenura.app.receipt

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.compose.runtime.staticCompositionLocalOf
import java.io.File

/** A generated PDF waiting to be looked at before it's shared, saved or printed. */
data class PdfPreview(val file: File, val title: String, val shareText: String = "")

/**
 * Opens the in-app PDF preview. The navigation host provides the real one; the default (used in tests and
 * previews) skips straight to sharing.
 */
val LocalPdfPreview = staticCompositionLocalOf<(Context, PdfPreview) -> Unit> {
    { context, p -> Sharing.shareFile(context, p.file, "application/pdf", p.shareText, "Share ${p.title}") }
}

object PdfActions {
    /** Copies the PDF to a place the owner chose (Downloads, Drive…). */
    fun saveTo(context: Context, file: File, target: Uri) {
        context.contentResolver.openOutputStream(target)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            ?: error("Couldn't open the destination")
    }

    /** Sends the PDF to Android's print screen (also offers "Save as PDF"). */
    fun print(context: Context, file: File, jobName: String) {
        val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        manager.print(jobName, object : PrintDocumentAdapter() {
            override fun onLayout(old: PrintAttributes?, new: PrintAttributes?, cancel: CancellationSignal?, callback: LayoutResultCallback, extras: Bundle?) {
                if (cancel?.isCanceled == true) { callback.onLayoutCancelled(); return }
                callback.onLayoutFinished(
                    PrintDocumentInfo.Builder(file.name).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(),
                    true,
                )
            }

            override fun onWrite(pages: Array<out PageRange>?, destination: ParcelFileDescriptor, cancel: CancellationSignal?, callback: WriteResultCallback) {
                try {
                    file.inputStream().use { input -> ParcelFileDescriptor.AutoCloseOutputStream(destination).use { input.copyTo(it) } }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }, null)
    }
}

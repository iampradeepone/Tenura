package com.tenura.app.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.tenura.app.domain.DocumentKind
import com.tenura.app.domain.DocumentRules
import com.tenura.app.domain.SampleData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/** Creates viewable, clearly labelled papers without real identity images or personal information. */
internal suspend fun DocumentStore.writeSamplePaper(leaseId: Long, paper: SampleData.Paper): StoredFile =
    withContext(Dispatchers.IO) {
        val photo = paper.kind == DocumentKind.PHOTO
        val extension = if (photo) "jpg" else "pdf"
        val fileName = "lease_$leaseId/sample-${UUID.randomUUID()}.$extension"
        val destination = file(fileName)
        try {
            destination.parentFile?.mkdirs()
            if (photo) writeSamplePortrait(destination) else writeSamplePdf(destination, paper)
            StoredFile(fileName, if (photo) DocumentRules.JPEG else DocumentRules.PDF, destination.length())
        } catch (failure: IOException) {
            destination.delete()
            throw RentException("Couldn't create the sample papers. Check that there is space on the device.")
        } catch (failure: Exception) {
            destination.delete()
            throw failure
        }
    }

private fun writeSamplePdf(destination: File, paper: SampleData.Paper) {
    val teal = Color.rgb(18, 65, 57)
    val ink = Color.rgb(36, 51, 47)
    val document = PdfDocument()
    try {
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val canvas = page.canvas
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = teal
        canvas.drawRect(0f, 0f, 595f, 115f, paint)
        paint.color = Color.WHITE
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = 15f
        canvas.drawText("TENURA  /  SAMPLE PAPER", 40f, 43f, paint)
        paint.textSize = 23f
        canvas.drawText(paper.title, 40f, 82f, paint)
        paint.color = ink
        paint.typeface = Typeface.DEFAULT
        paint.textSize = 14f
        paper.lines.forEachIndexed { index, line -> canvas.drawText(line, 40f, 158f + 29f * index, paint) }
        paint.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText("Fictional example for exploring the app.", 40f, 774f, paint)
        document.finishPage(page)
        destination.outputStream().use(document::writeTo)
    } finally {
        document.close()
    }
}

private fun writeSamplePortrait(destination: File) {
    val bitmap = Bitmap.createBitmap(480, 520, Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(230, 239, 233))
        paint.color = Color.rgb(196, 218, 204)
        canvas.drawCircle(240f, 210f, 143f, paint)
        paint.color = Color.rgb(52, 106, 90)
        canvas.drawCircle(240f, 167f, 49f, paint)
        canvas.drawRoundRect(145f, 230f, 335f, 299f, 32f, 32f, paint)
        paint.color = Color.rgb(18, 65, 57)
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 26f
        canvas.drawText("SAMPLE PORTRAIT", 240f, 408f, paint)
        paint.textSize = 18f
        canvas.drawText("Illustration for the Papers tab", 240f, 443f, paint)
        destination.outputStream().use {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, DocumentRules.JPEG_QUALITY, it)) {
                throw IOException("Could not write the sample JPEG")
            }
        }
    } finally {
        bitmap.recycle()
    }
}

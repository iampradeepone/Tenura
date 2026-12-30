package com.tenura.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.tenura.app.domain.DocumentRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** A file saved into the app's private documents folder. */
data class StoredFile(val fileName: String, val mimeType: String, val sizeBytes: Long)

/**
 * Keeps lease documents in the app's private storage (filesDir/documents/lease_<id>/…).
 * Other apps can't read them; they're included in backup files and shared only when the owner taps Share.
 * Photos are straightened (EXIF) and scaled to [DocumentRules.MAX_IMAGE_SIDE] as JPEG; PDFs are copied as-is.
 */
class DocumentStore(private val context: Context) {

    val root: File get() = File(context.filesDir, FOLDER).apply { mkdirs() }

    fun file(fileName: String): File = File(root, fileName)

    /** content:// link other apps (viewer, WhatsApp) can open with a temporary grant. */
    fun shareUri(fileName: String): Uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file(fileName))

    /** A fresh location for the camera to write a photo into. */
    fun newCameraUri(): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "capture-${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    }

    suspend fun import(source: Uri, leaseId: Long, mimeHint: String? = null): StoredFile = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mime = (resolver.getType(source) ?: mimeHint ?: guessMime(source)).lowercase()
        if (!DocumentRules.isSupported(mime)) throw RentException("Only photos and PDFs can be added")
        val dir = File(root, "lease_$leaseId").apply { mkdirs() }
        val id = UUID.randomUUID().toString().take(12)
        if (mime == DocumentRules.PDF) {
            val size = sizeOf(source)
            if (size != null && size > DocumentRules.MAX_FILE_BYTES) throw RentException("That PDF is over 15 MB. Please compress it first.")
            val out = File(dir, "$id.pdf")
            resolver.openInputStream(source)?.use { input -> out.outputStream().use { input.copyTo(it) } }
                ?: throw RentException("Couldn't open that file")
            if (out.length() > DocumentRules.MAX_FILE_BYTES) { out.delete(); throw RentException("That PDF is over 15 MB. Please compress it first.") }
            return@withContext StoredFile("lease_$leaseId/${out.name}", DocumentRules.PDF, out.length())
        }
        val bitmap = decodeUpright(source) ?: throw RentException("Couldn't read that photo")
        val out = File(dir, "$id.jpg")
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, DocumentRules.JPEG_QUALITY, it) }
        bitmap.recycle()
        StoredFile("lease_$leaseId/${out.name}", DocumentRules.JPEG, out.length())
    }

    fun delete(fileName: String) {
        val f = file(fileName)
        if (f.canonicalPath.startsWith(root.canonicalPath)) f.delete()
    }

    /** Total bytes of all stored documents (shown in Settings). */
    fun totalBytes(): Long = root.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private fun decodeUpright(source: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply { inSampleSize = DocumentRules.sampleSize(bounds.outWidth, bounds.outHeight, DocumentRules.MAX_IMAGE_SIDE) }
        val decoded = resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val rotation = runCatching {
            resolver.openInputStream(source)?.use { ExifInterface(it).rotationDegrees } ?: 0
        }.getOrDefault(0)
        val (w, h) = DocumentRules.scaledSize(decoded.width, decoded.height)
        val matrix = Matrix().apply {
            if (w != decoded.width) postScale(w.toFloat() / decoded.width, h.toFloat() / decoded.height)
            if (rotation != 0) postRotate(rotation.toFloat())
        }
        if (matrix.isIdentity) return decoded
        val result = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (result != decoded) decoded.recycle()
        return result
    }

    private fun sizeOf(uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }
    }.getOrNull()

    private fun guessMime(uri: Uri): String {
        val path = uri.lastPathSegment.orEmpty().lowercase()
        return when {
            path.endsWith(".pdf") -> DocumentRules.PDF
            path.endsWith(".png") -> "image/png"
            else -> DocumentRules.JPEG
        }
    }

    companion object {
        const val FOLDER = "documents"
    }
}

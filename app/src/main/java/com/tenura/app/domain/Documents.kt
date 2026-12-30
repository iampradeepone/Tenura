package com.tenura.app.domain

import java.time.LocalDate

/**
 * Papers kept for a tenancy. [required] papers are expected for every tenant (checked on the tenant page and the
 * Tenants list); [recommended] ones are good practice and shown separately so they don't nag.
 */
enum class DocumentKind(val label: String, val required: Boolean, val recommended: Boolean = false) {
    AGREEMENT("Agreement", true),
    ID_PROOF("ID proof", true),
    PHOTO("Tenant photograph", true),
    POLICE_VERIFICATION("Police verification", true),
    PAN("PAN card", false, recommended = true),
    ADDRESS_PROOF("Address proof", false, recommended = true),
    OCCUPATION_PROOF("Employment / student proof", false, recommended = true),
    OTHER("Other", false);

    companion object {
        fun fromName(name: String): DocumentKind = entries.firstOrNull { it.name == name } ?: OTHER
        val requiredKinds: List<DocumentKind> = entries.filter { it.required }
        val recommendedKinds: List<DocumentKind> = entries.filter { it.recommended }
    }
}

/** A stored document (the file itself lives in the app's private storage). */
data class DocumentInfo(
    val id: Long,
    val leaseId: Long,
    val kind: DocumentKind,
    val title: String,
    /** Path relative to the documents folder, e.g. "lease_12/7f3a….jpg". */
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val addedOn: LocalDate,
) {
    val isPdf: Boolean get() = mimeType == DocumentRules.PDF
    val isImage: Boolean get() = mimeType.startsWith("image/")
}

object DocumentRules {
    const val PDF = "application/pdf"
    const val JPEG = "image/jpeg"

    /** Photos are scaled down to this longest side: sharp enough to read an Aadhaar number, small enough to back up. */
    const val MAX_IMAGE_SIDE = 2000
    const val JPEG_QUALITY = 85
    /** PDFs are copied as-is up to this size. */
    const val MAX_FILE_BYTES = 15L * 1024 * 1024

    fun isSupported(mimeType: String?): Boolean = mimeType != null && (mimeType == PDF || mimeType.startsWith("image/"))

    /** Required papers not yet on file, in checklist order. */
    fun missing(present: Collection<DocumentKind>): List<DocumentKind> = DocumentKind.requiredKinds.filter { it !in present }

    /** Missing required papers for each lease that has any. */
    fun missingByLease(leaseIds: Collection<Long>, documents: List<DocumentInfo>): Map<Long, List<DocumentKind>> {
        val byLease = documents.groupBy({ it.leaseId }, { it.kind })
        return leaseIds.associateWith { missing(byLease[it].orEmpty()) }.filterValues { it.isNotEmpty() }
    }

    /** Size that keeps the aspect ratio and fits within [max] on the longest side (never upscales). */
    fun scaledSize(width: Int, height: Int, max: Int = MAX_IMAGE_SIDE): Pair<Int, Int> {
        require(width > 0 && height > 0) { "empty image" }
        val longest = maxOf(width, height)
        if (longest <= max) return width to height
        val scale = max.toDouble() / longest
        return maxOf(1, Math.round(width * scale).toInt()) to maxOf(1, Math.round(height * scale).toInt())
    }

    /** Power-of-two decode step so a large camera photo never has to be loaded at full size. */
    fun sampleSize(width: Int, height: Int, target: Int): Int {
        var sample = 1
        while (maxOf(width, height) / (sample * 2) >= target) sample *= 2
        return sample
    }

    /** "Police verification", then "Police verification 2", … */
    fun defaultTitle(kind: DocumentKind, existingOfKind: Int): String =
        if (existingOfKind == 0) kind.label else "${kind.label} ${existingOfKind + 1}"

    /** "820 KB", "1.4 MB" */
    fun sizeLabel(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${(bytes + 512) / 1024} KB"
        else -> {
            val tenths = (bytes * 10 + 512 * 1024) / (1024 * 1024)
            "${tenths / 10}.${tenths % 10} MB"
        }
    }
}

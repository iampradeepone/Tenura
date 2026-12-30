package com.tenura.app.domain

import java.time.LocalDate

/**
 * The backup file: a ZIP holding the database, every lease document and a small manifest.
 * Older backups (a bare SQLite database from v1/v2) can still be restored.
 */
object BackupFormat {
    const val DB_ENTRY = "tenura.db"
    /** Backups made before the app was renamed to Tenura hold the database under this name; they still restore. */
    const val LEGACY_DB_ENTRY = "shivashree.db"
    const val DOCS_PREFIX = "documents/"
    const val MANIFEST = "manifest.json"
    const val MIME = "application/zip"

    enum class Kind { ZIP, SQLITE, UNKNOWN }

    private val SQLITE = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    /** Tells a backup ZIP from a legacy database file by its first bytes. */
    fun detect(header: ByteArray): Kind = when {
        header.size >= 4 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte() &&
            header[2] == 3.toByte() && header[3] == 4.toByte() -> Kind.ZIP
        header.size >= SQLITE.size && header.copyOf(SQLITE.size).contentEquals(SQLITE) -> Kind.SQLITE
        else -> Kind.UNKNOWN
    }

    /**
     * Only these entries are restored, and never outside the app's folders ("zip slip" protection):
     * the database, the manifest, and files under documents/ without "..", backslashes or absolute paths.
     */
    fun isSafeEntry(name: String): Boolean {
        if (name.isEmpty() || name.startsWith("/") || name.contains('\\') || name.contains('\u0000')) return false
        if (name.split('/').any { it == ".." || it == "." }) return false
        return name == DB_ENTRY || name == LEGACY_DB_ENTRY || name == MANIFEST || (name.startsWith(DOCS_PREFIX) && name.length > DOCS_PREFIX.length && !name.endsWith("/"))
    }

    fun manifest(appVersion: String, createdAtIso: String, schemaVersion: Int, documents: Int): String =
        """{"app":"Tenura","appVersion":"${esc(appVersion)}","createdAt":"${esc(createdAtIso)}",""" +
            """"schemaVersion":$schemaVersion,"documents":$documents}"""

    private fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")

    fun fileName(date: LocalDate): String = "Tenura-backup-$date.zip"

    const val AUTO_FILE_NAME = "Tenura-auto-backup.zip"

    /** Where the automatic backup goes, from the document provider's authority. */
    enum class Location(val label: String, val offPhone: Boolean) {
        GOOGLE_DRIVE("Google Drive", true),
        THIS_PHONE("This phone", false),
        OTHER_APP("Another app", true),
    }

    fun location(authority: String?): Location = when {
        authority == null -> Location.OTHER_APP
        authority.startsWith("com.google.android.apps.docs") -> Location.GOOGLE_DRIVE
        authority == "com.android.externalstorage.documents" || authority == "com.android.providers.downloads.documents" ||
            authority == "com.android.providers.media.documents" -> Location.THIS_PHONE
        else -> Location.OTHER_APP
    }

    /** "Backed up 3 hours ago", "Backed up yesterday", "Not backed up yet" */
    fun ageLabel(lastSuccessMillis: Long?, nowMillis: Long): String {
        if (lastSuccessMillis == null || lastSuccessMillis <= 0) return "Not backed up yet"
        val minutes = ((nowMillis - lastSuccessMillis) / 60_000).coerceAtLeast(0)
        return when {
            minutes < 2 -> "Backed up just now"
            minutes < 60 -> "Backed up $minutes minutes ago"
            minutes < 24 * 60 -> "Backed up ${minutes / 60} ${if (minutes / 60 == 1L) "hour" else "hours"} ago"
            minutes < 48 * 60 -> "Backed up yesterday"
            else -> "Backed up ${minutes / (24 * 60)} days ago"
        }
    }

    /**
     * True when automatic backup is on but hasn't succeeded for [days] days (counting from when it was
     * turned on if it never has) — shown as a warning in Settings and on Home.
     */
    fun isStale(enabled: Boolean, lastSuccessMillis: Long?, enabledAtMillis: Long, nowMillis: Long, days: Int = 3): Boolean {
        if (!enabled) return false
        val since = lastSuccessMillis?.takeIf { it > 0 } ?: enabledAtMillis
        return nowMillis - since > days * 24L * 60 * 60 * 1000
    }
}

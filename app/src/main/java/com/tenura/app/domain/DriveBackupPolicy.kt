package com.tenura.app.domain

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A backup stored in the app's private Google Drive folder (hidden "app data"), as listed by the Drive API. */
data class RemoteBackup(
    val id: String,
    val name: String,
    val sizeBytes: Long,
    val modifiedMillis: Long,
    /** MD5 that Google Drive computed from the bytes it actually stored. */
    val md5: String,
    val device: String = "",
    val appVersion: String = "",
    val schemaVersion: Int = 0,
    val tenants: Int = -1,
    val documents: Int = -1,
)

/**
 * Rules for the Google Drive backup — kept free of Android so they can be tested:
 * file names, which copies to keep, when an upload counts as verified, and which backup to offer for restore.
 */
object DriveBackupPolicy {
    /** Copies kept on Drive; older ones are deleted after each verified upload (like WhatsApp keeping one). */
    const val KEEP = 3

    private val nameFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm", Locale.ENGLISH)
    private val labelFormat = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH)

    fun fileName(now: LocalDateTime): String = PREFIX + nameFormat.format(now) + ".zip"

    /** True for files this app wrote (other names in the folder are ignored). */
    fun isOurs(name: String): Boolean = (name.startsWith(PREFIX) || name.startsWith(LEGACY_PREFIX)) && name.endsWith(".zip")

    const val PREFIX = "tenura-backup-"
    /** Drive backups made before the rename to Tenura are still listed and restorable. */
    const val LEGACY_PREFIX = "shivashree-backup-"

    /**
     * An upload is verified only when Google Drive reports the same size and the same MD5 checksum as the file
     * made on the phone — i.e. the backup really is stored online, byte for byte.
     */
    fun isVerified(localMd5: String, localSize: Long, remote: RemoteBackup): Boolean =
        remote.md5.isNotBlank() && remote.md5.equals(localMd5, ignoreCase = true) && remote.sizeBytes == localSize

    /** Backups this version of the app can restore, newest first. A backup from a newer app version can't be opened. */
    fun restorable(all: List<RemoteBackup>, currentSchema: Int): List<RemoteBackup> =
        all.filter { isOurs(it.name) && it.sizeBytes > 0 && it.schemaVersion <= currentSchema }.sortedByDescending { it.modifiedMillis }

    /** The backup to offer first on a new phone. */
    fun latest(all: List<RemoteBackup>, currentSchema: Int): RemoteBackup? = restorable(all, currentSchema).firstOrNull()

    /** Older copies to delete so only the newest [keep] remain. Never deletes [justUploaded]. */
    fun toDelete(all: List<RemoteBackup>, justUploaded: String?, keep: Int = KEEP): List<RemoteBackup> =
        all.filter { isOurs(it.name) }.sortedByDescending { it.modifiedMillis }.drop(keep).filter { it.id != justUploaded }

    /** "30 Nov 2026, 2:01 AM" in the phone's time zone. */
    fun whenLabel(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        labelFormat.format(Instant.ofEpochMilli(millis).atZone(zone))

    /** "30 Nov 2026, 2:01 AM · 4.2 MB · 12 tenants · Pixel 8" */
    fun describe(b: RemoteBackup, zone: ZoneId = ZoneId.systemDefault()): String = buildList {
        add(whenLabel(b.modifiedMillis, zone))
        add(DocumentRules.sizeLabel(b.sizeBytes))
        if (b.tenants >= 0) add(Words.plural(b.tenants, "tenant"))
        if (b.device.isNotBlank()) add(b.device)
    }.joinToString(" · ")

    /** Lowercase hex, as Drive reports md5Checksum. */
    fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }
}

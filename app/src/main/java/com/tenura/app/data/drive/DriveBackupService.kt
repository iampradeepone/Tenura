package com.tenura.app.data.drive

import android.content.Context
import android.net.Uri
import android.os.Build
import com.tenura.app.data.BackupManager
import com.tenura.app.data.RentDatabase
import com.tenura.app.data.RentRepository
import com.tenura.app.domain.DriveBackupPolicy
import com.tenura.app.domain.RemoteBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.time.LocalDateTime

/**
 * Backs up to, lists and restores from the app's private Google Drive folder.
 *
 * Every upload is verified: after uploading, the app asks Drive for the file again and compares Drive's own MD5
 * checksum and size with the file made on the phone. Only then is the backup marked "verified"; otherwise the
 * partial copy is removed and the backup is retried. Restores are checked the same way before any data is replaced.
 */
class DriveBackupService(
    private val context: Context,
    private val backupManager: BackupManager,
    private val repository: RentRepository,
) {
    private val work: File get() = File(context.cacheDir, "drive").apply { mkdirs() }

    suspend fun accountEmail(token: String): String = withContext(Dispatchers.IO) { DriveApi(token).accountEmail() }

    /** Backups of this app on Drive that this version can restore, newest first. */
    suspend fun list(token: String): List<RemoteBackup> = withContext(Dispatchers.IO) {
        DriveBackupPolicy.restorable(DriveApi(token).list(), RentDatabase.SCHEMA_VERSION)
    }

    /** Uploads a fresh backup, verifies it and keeps only the newest copies. Returns the verified file's details. */
    suspend fun backUp(token: String): RemoteBackup = withContext(Dispatchers.IO) {
        val api = DriveApi(token)
        val file = File(work, "upload.zip")
        val digest = MessageDigest.getInstance("MD5")
        DigestOutputStream(file.outputStream(), digest).use { backupManager.writeZip(it) }
        val localMd5 = DriveBackupPolicy.hex(digest.digest())
        val localSize = file.length()
        try {
            val portfolio = repository.currentPortfolio()
            val props = mapOf(
                "device" to listOf(Build.MANUFACTURER.replaceFirstChar { it.uppercase() }, Build.MODEL).distinct().joinToString(" ").take(60),
                "appVersion" to appVersion(),
                "schema" to RentDatabase.SCHEMA_VERSION.toString(),
                "tenants" to portfolio.activeLeases.size.toString(),
                "documents" to repository.currentDocuments().size.toString(),
            )
            val uploaded = api.upload(file, DriveBackupPolicy.fileName(LocalDateTime.now()), props)
            val stored = api.get(uploaded.id)
            if (!DriveBackupPolicy.isVerified(localMd5, localSize, stored)) {
                runCatching { api.delete(stored.id) }
                throw DriveException("The upload didn't arrive complete. It will be tried again.")
            }
            DriveBackupPolicy.toDelete(api.list(), justUploaded = stored.id).forEach { old -> runCatching { api.delete(old.id) } }
            stored
        } finally {
            file.delete()
        }
    }

    /** Downloads [backup], checks it against Drive's checksum, then replaces all data with it. Restart the app afterwards. */
    suspend fun restore(token: String, backup: RemoteBackup) = withContext(Dispatchers.IO) {
        val file = File(work, "restore.zip")
        try {
            DriveApi(token).download(backup.id, file)
            val md5 = MessageDigest.getInstance("MD5").let { d ->
                file.inputStream().use { input -> val buf = ByteArray(64 * 1024); while (true) { val n = input.read(buf); if (n < 0) break; d.update(buf, 0, n) } }
                DriveBackupPolicy.hex(d.digest())
            }
            if (backup.md5.isNotBlank() && !md5.equals(backup.md5, ignoreCase = true)) {
                throw DriveException("The download was incomplete. Please try again.")
            }
            backupManager.importFrom(Uri.fromFile(file))
        } finally {
            file.delete()
        }
    }

    private fun appVersion(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "?"
}

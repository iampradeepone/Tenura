package com.tenura.app

import android.content.Context
import com.tenura.app.data.AppearancePrefs
import com.tenura.app.data.SecurityPrefs
import com.tenura.app.data.AutoBackupPrefs
import com.tenura.app.data.DocumentStore
import com.tenura.app.data.MessagingPrefs
import com.tenura.app.data.BackupManager
import com.tenura.app.data.RentDatabase
import com.tenura.app.data.RentRepository

/** Simple manual dependency container (no DI framework needed for an app this size). */
class AppContainer(private val context: Context) : BackupManager.AppContainerHandle {

    @Volatile private var db: RentDatabase? = null
    @Volatile private var repo: RentRepository? = null

    override val database: RentDatabase
        get() = db ?: synchronized(this) { db ?: RentDatabase.create(context).also { db = it } }

    val repository: RentRepository
        get() = repo ?: synchronized(this) { repo ?: RentRepository(database, documents).also { repo = it } }

    val backupManager: BackupManager by lazy { BackupManager(context, this) }

    val appearance: AppearancePrefs by lazy { AppearancePrefs(context) }
    val security: SecurityPrefs by lazy { SecurityPrefs(context) }

    val documents: DocumentStore by lazy { DocumentStore(context) }

    val autoBackup: AutoBackupPrefs by lazy { AutoBackupPrefs(context) }

    val messaging: MessagingPrefs by lazy { MessagingPrefs(context) }

    /** Google Drive backup: the linked account (carried to a new phone by Android's backup) and the Drive client. */
    val driveLink: com.tenura.app.data.drive.DriveLinkPrefs by lazy { com.tenura.app.data.drive.DriveLinkPrefs(context) }
    val driveBackup: com.tenura.app.data.drive.DriveBackupService by lazy {
        com.tenura.app.data.drive.DriveBackupService(context, backupManager, repository)
    }

    override fun closeDatabase() {
        synchronized(this) {
            db?.close()
            db = null
            repo = null
        }
    }
}

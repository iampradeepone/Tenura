package com.tenura.app.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.tenura.app.domain.BackupFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where the nightly backup goes. */
enum class BackupTarget {
    /** The app's private Google Drive folder, through the Drive API: uploads are verified with Drive's checksum. */
    DRIVE,
    /** A file the owner picked (any app or folder). The app can write it but can't confirm it reached the cloud. */
    FILE,
}

/** Automatic backup state. Kept per phone (not in the database), so restoring a backup never points at another phone's file. */
data class AutoBackupState(
    val enabled: Boolean = false,
    val target: BackupTarget = BackupTarget.DRIVE,
    /** When Google Drive last confirmed a backup (same size and checksum as the phone's copy). */
    val lastVerified: Long? = null,
    val uri: String? = null,
    val locationName: String = "",
    val location: BackupFormat.Location = BackupFormat.Location.OTHER_APP,
    val enabledAt: Long = 0,
    val lastSuccess: Long? = null,
    val lastSizeBytes: Long = 0,
    val lastError: String? = null,
    /** When the owner last saved a backup file by hand ("Save a backup file"). */
    val lastManual: Long? = null,
) {
    /** Ready to back up: a Drive account is linked, or a file was chosen. */
    fun configured(driveAccount: String?): Boolean = if (target == BackupTarget.DRIVE) !driveAccount.isNullOrBlank() else uri != null
}

/** Remembers where the nightly backup goes (a file on Google Drive) and how the last run went. */
class AutoBackupPrefs(private val context: Context) {
    private val prefs = context.getSharedPreferences("auto_backup", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<AutoBackupState> = _state.asStateFlow()

    private fun read() = AutoBackupState(
        enabled = prefs.getBoolean("enabled", false),
        // Owners who set up a file before v3.5 keep it until they switch to Drive.
        target = BackupTarget.entries.firstOrNull { it.name == prefs.getString("target", null) }
            ?: if (prefs.getString("uri", null) != null) BackupTarget.FILE else BackupTarget.DRIVE,
        lastVerified = prefs.getLong("lastVerified", 0).takeIf { it > 0 },
        uri = prefs.getString("uri", null),
        locationName = prefs.getString("name", "").orEmpty(),
        location = BackupFormat.Location.entries.firstOrNull { it.name == prefs.getString("location", null) } ?: BackupFormat.Location.OTHER_APP,
        enabledAt = prefs.getLong("enabledAt", 0),
        lastSuccess = prefs.getLong("lastSuccess", 0).takeIf { it > 0 },
        lastSizeBytes = prefs.getLong("lastSize", 0),
        lastError = prefs.getString("lastError", null),
        lastManual = prefs.getLong("lastManual", 0).takeIf { it > 0 },
    )

    private fun edit(block: android.content.SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
        _state.value = read()
    }

    /** Called after the owner picks (creates) the backup file. Keeps permission to write it across restarts. */
    fun setDestination(uri: Uri) {
        val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        // Release permission on an older destination.
        _state.value.uri?.let { old -> if (old != uri.toString()) runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(old), flags) } }
        edit {
            putString("uri", uri.toString())
            putString("name", displayName(uri))
            putString("location", BackupFormat.location(uri.authority).name)
            putString("target", BackupTarget.FILE.name)
            putBoolean("enabled", true)
            putLong("enabledAt", System.currentTimeMillis())
            remove("lastError")
        }
    }

    /** Back up to Google Drive (verified) from now on. */
    fun useDrive() = edit {
        putString("target", BackupTarget.DRIVE.name)
        putBoolean("enabled", true)
        putLong("enabledAt", System.currentTimeMillis())
        remove("lastError")
    }

    /** A verified Google Drive backup: Drive reported the same size and checksum. */
    fun recordVerified(sizeBytes: Long, atMillis: Long = System.currentTimeMillis()) = edit {
        putLong("lastSuccess", atMillis); putLong("lastVerified", atMillis); putLong("lastSize", sizeBytes); remove("lastError")
    }

    fun setEnabled(on: Boolean) = edit {
        putBoolean("enabled", on)
        if (on) putLong("enabledAt", System.currentTimeMillis())
    }

    fun recordSuccess(sizeBytes: Long) = edit {
        putLong("lastSuccess", System.currentTimeMillis()); putLong("lastSize", sizeBytes); remove("lastError")
    }

    /** A backup file saved by hand. Kept apart from the nightly backup, so it never hides a nightly one that has stopped. */
    fun recordManual() = edit { putLong("lastManual", System.currentTimeMillis()) }

    fun recordFailure(message: String) = edit { putString("lastError", message) }

    /** True if we still hold write permission for the chosen file. */
    fun hasPermission(): Boolean {
        val uri = _state.value.uri ?: return false
        return context.contentResolver.persistedUriPermissions.any { it.uri.toString() == uri && it.isWritePermission }
    }

    private fun displayName(uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: BackupFormat.AUTO_FILE_NAME
}

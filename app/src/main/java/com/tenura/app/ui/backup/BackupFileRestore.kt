package com.tenura.app.ui.backup

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.tenura.app.data.BackupManager
import com.tenura.app.data.RentException
import com.tenura.app.ui.components.ConfirmDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

data class BackupFileRestore(val busy: Boolean, val openPicker: () -> Unit)

@Composable
fun rememberBackupFileRestore(
    backup: BackupManager,
    onRestartRequired: () -> Unit,
    onError: (String) -> Unit,
): BackupFileRestore {
    var selectedFile by rememberSaveable { mutableStateOf<Uri?>(null) }
    var restoring by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { selectedFile = it }
    selectedFile?.let { file ->
        ConfirmDialog(
            title = "Restore from backup file?",
            message = "This replaces the properties, tenants, payments, receipts and documents on this phone with the backup. The app will restart.",
            confirmLabel = "Restore",
            onDismiss = { selectedFile = null },
            onConfirm = {
                selectedFile = null
                restoring = true
                scope.launch {
                    try {
                        backup.importFrom(file)
                        onRestartRequired()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        onError((error as? RentException)?.message ?: "Restore failed")
                    } finally {
                        restoring = false
                    }
                }
            },
        )
    }
    return BackupFileRestore(restoring) {
        if (!restoring) launcher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
    }
}

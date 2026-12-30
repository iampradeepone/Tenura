package com.tenura.app.data

import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.file.Files

@RunWith(AndroidJUnit4::class)
class BackupManagerTest {
    private lateinit var root: File
    private lateinit var context: Context
    private var live: RentDatabase? = null
    private val handle = object : BackupManager.AppContainerHandle {
        override val database: RentDatabase
            get() = live ?: RentDatabase.create(context).also { live = it }

        override fun closeDatabase() {
            live?.close()
            live = null
        }
    }

    @Before fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        root = Files.createTempDirectory(app.cacheDir.toPath(), "backup-test").toFile()
        context = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getDatabasePath(name: String) = File(name).let {
                if (it.isAbsolute) it else File(root, name)
            }
            override fun getCacheDir() = File(root, "cache").apply { mkdirs() }
            override fun getFilesDir() = File(root, "files").apply { mkdirs() }
        }
    }

    @After fun tearDown() {
        handle.closeDatabase()
        root.deleteRecursively()
    }

    @Test fun unrelatedSqliteFileLeavesLiveRecordsInPlace() = runTest {
        handle.database.settingsDao().upsert(SettingsEntity(businessName = "Live business"))
        val foreignFile = File(root, "unrelated.db")
        SQLiteDatabase.openOrCreateDatabase(foreignFile, null).use {
            it.execSQL("CREATE TABLE unrelated (id INTEGER PRIMARY KEY)")
            it.version = 5
        }

        val error = runCatching { BackupManager(context, handle).importFrom(Uri.fromFile(foreignFile)) }.exceptionOrNull()

        assertTrue("The unrelated database should be rejected before replacing the live one", error is RentException)
        assertEquals("Live business", handle.database.settingsDao().get()?.businessName)
    }

    @Test fun restoringAnOlderBackupRetainsTheHighestIssuedReceiptSequence() = runTest {
        val manager = BackupManager(context, handle)
        val settings = SettingsEntity(businessName = "Backup business", receiptYear = 2026, receiptSequence = 41)
        handle.database.settingsDao().upsert(settings)
        val property = PropertyEntity(
            name = "Sample residency", kind = "BUILDING", address = "12th Cross, Bengaluru",
            latitude = 12.9716, longitude = 77.5946,
        )
        val propertyId = handle.database.propertyDao().insert(property)
        val backup = File(root, "backup.zip")
        backup.outputStream().use(manager::writeZip)
        handle.database.settingsDao().upsert(settings.copy(businessName = "Live business", receiptSequence = 42))
        handle.database.propertyDao().update(property.copy(id = propertyId, latitude = null, longitude = null))

        manager.importFrom(Uri.fromFile(backup))

        assertEquals(settings.copy(receiptSequence = 42), handle.database.settingsDao().get())
        assertEquals(property.copy(id = propertyId), handle.database.propertyDao().get(propertyId))
    }
}

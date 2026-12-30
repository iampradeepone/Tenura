package com.tenura.app.data

import android.content.Context
import android.net.Uri
import com.tenura.app.domain.BackupFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup files hold everything: the database plus every lease document, in one ZIP
 * (see [BackupFormat]). Used for "Save backup file", the nightly Google Drive backup and restore.
 * Old v1/v2 backups (a bare database file) can still be restored.
 */
class BackupManager(private val context: Context, private val container: AppContainerHandle) {

    /** Lets the backup manager close and reopen the database owned by the app container. */
    interface AppContainerHandle {
        val database: RentDatabase
        fun closeDatabase()
    }

    private val documentsRoot: File get() = File(context.filesDir, DocumentStore.FOLDER)

    /** Writes a full backup to [uri] (a file the owner picked, e.g. on Google Drive). Returns the size in bytes. */
    suspend fun exportTo(uri: Uri): Long = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        // "wt" truncates an existing file; some providers only accept "w".
        val stream = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
            ?: runCatching { resolver.openOutputStream(uri, "w") }.getOrNull()
            ?: throw RentException("Could not open the backup file for writing")
        val counter = CountingStream(stream)
        counter.use { writeZip(it) }
        counter.count
    }

    /** Writes the ZIP: manifest, database (after flushing the write-ahead log) and documents. */
    fun writeZip(out: OutputStream) {
        val db = container.database
        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use {
            if (!it.moveToFirst() || it.getInt(0) != 0) throw RentException("Backup is busy. Please try again.")
        }
        val dbFile = context.getDatabasePath(RentDatabase.NAME)
        val docs = if (documentsRoot.exists()) documentsRoot.walkTopDown().filter { it.isFile }.toList() else emptyList()
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(BackupFormat.MANIFEST))
            zip.write(BackupFormat.manifest(appVersion(), LocalDateTime.now().toString(), RentDatabase.SCHEMA_VERSION, docs.size).toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry(BackupFormat.DB_ENTRY))
            dbFile.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
            docs.forEach { f ->
                val relative = f.relativeTo(documentsRoot).invariantSeparatorsPath
                zip.putNextEntry(ZipEntry(BackupFormat.DOCS_PREFIX + relative))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /** Replaces the current data (and documents, for ZIP backups) with a backup. The caller must restart the app afterwards. */
    suspend fun importFrom(uri: Uri) = withContext(Dispatchers.IO) {
        val staging = Files.createTempDirectory(context.cacheDir.toPath(), "restore-").toFile()
        var keepStaging = false
        try {
            val raw = File(staging, "backup.bin")
            context.contentResolver.openInputStream(uri)?.use { input -> raw.outputStream().use { input.copyTo(it) } }
                ?: throw RentException("Could not open the backup file")
            val header = raw.inputStream().use { s -> ByteArray(16).also { s.read(it) } }

            val dbCandidate: File
            var docsDir: File? = null
            when (BackupFormat.detect(header)) {
                BackupFormat.Kind.SQLITE -> dbCandidate = raw
                BackupFormat.Kind.ZIP -> {
                    val out = File(staging, "unzipped").apply { mkdirs() }
                    unzipSafely(raw, out)
                    dbCandidate = File(out, BackupFormat.DB_ENTRY).takeIf { it.exists() } ?: File(out, BackupFormat.LEGACY_DB_ENTRY)
                    docsDir = File(out, BackupFormat.DOCS_PREFIX.trimEnd('/'))
                }
                BackupFormat.Kind.UNKNOWN -> throw RentException("That file is not a Tenura backup")
            }
            if (!dbCandidate.exists() || !looksLikeSqlite(dbCandidate)) throw RentException("That backup has no data in it")

            val dbFile = context.getDatabasePath(RentDatabase.NAME)
            val liveSettings = container.database.settingsDao().get()
            validateCandidate(dbCandidate, liveSettings)
            val previousDocs = File(staging, "previous-documents")
            val replaceDocuments = docsDir != null
            if (docsDir != null && !docsDir.exists()) Files.createDirectory(docsDir.toPath())
            container.closeDatabase()

            // Swap the database last. A failed swap leaves the live database in place.
            var previousDocsMoved = false
            var newDocsMoved = false
            try {
                if (replaceDocuments && documentsRoot.exists()) {
                    Files.move(documentsRoot.toPath(), previousDocs.toPath())
                    previousDocsMoved = true
                }
                if (docsDir != null) {
                    Files.move(docsDir.toPath(), documentsRoot.toPath())
                    newDocsMoved = true
                }
                Files.deleteIfExists(File(dbFile.path + "-wal").toPath())
                Files.deleteIfExists(File(dbFile.path + "-shm").toPath())
                Files.move(dbCandidate.toPath(), dbFile.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (error: Exception) {
                try {
                    if (newDocsMoved) Files.move(documentsRoot.toPath(), requireNotNull(docsDir).toPath())
                    if (previousDocsMoved) Files.move(previousDocs.toPath(), documentsRoot.toPath())
                } catch (rollbackError: Exception) {
                    keepStaging = true
                    error.addSuppressed(rollbackError)
                }
                throw error
            }
        } finally {
            // Keep the previous documents available if their rollback could not be completed.
            if (!keepStaging) staging.deleteRecursively()
        }
    }

    private suspend fun validateCandidate(file: File, liveSettings: SettingsEntity?) {
        val candidate = RentDatabase.create(context, file.absolutePath)
        try {
            val database = candidate.openHelper.writableDatabase
            database.query("PRAGMA quick_check").use {
                if (!it.moveToFirst() || it.getString(0) != "ok") throw RentException("That backup is damaged")
            }
            database.query("PRAGMA foreign_key_check").use {
                if (it.moveToFirst()) throw RentException("That backup contains incomplete records")
            }
            val settingsDao = candidate.settingsDao()
            val restored = settingsDao.get() ?: SettingsEntity()
            if (liveSettings != null && (liveSettings.receiptYear > restored.receiptYear ||
                    (liveSettings.receiptYear == restored.receiptYear && liveSettings.receiptSequence > restored.receiptSequence))) {
                settingsDao.upsert(restored.copy(receiptYear = liveSettings.receiptYear, receiptSequence = liveSettings.receiptSequence))
            }
            database.query("PRAGMA wal_checkpoint(TRUNCATE)").use {
                if (!it.moveToFirst() || it.getInt(0) != 0) throw RentException("That backup could not be prepared")
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: RentException) {
            throw error
        } catch (_: Exception) {
            throw RentException("That backup is damaged or from an unsupported version")
        } finally {
            candidate.close()
        }
    }

    private fun unzipSafely(zipFile: File, target: File) {
        val root = target.canonicalPath + File.separator
        ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && BackupFormat.isSafeEntry(entry.name)) {
                    val out = File(target, entry.name)
                    if (!out.canonicalPath.startsWith(root)) throw RentException("That backup file is damaged")
                    out.parentFile?.mkdirs()
                    out.outputStream().use { zip.copyTo(it) }
                }
                entry = zip.nextEntry
            }
        }
    }

    private fun appVersion(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "?"

    private class CountingStream(private val inner: OutputStream) : OutputStream() {
        var count = 0L
        override fun write(b: Int) { inner.write(b); count++ }
        override fun write(b: ByteArray, off: Int, len: Int) { inner.write(b, off, len); count += len }
        override fun flush() = inner.flush()
        override fun close() = inner.close()
    }

    companion object {
        private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

        fun looksLikeSqlite(file: File): Boolean {
            if (file.length() < SQLITE_HEADER.size) return false
            val header = ByteArray(SQLITE_HEADER.size)
            file.inputStream().use { it.read(header) }
            return header.contentEquals(SQLITE_HEADER)
        }
    }
}

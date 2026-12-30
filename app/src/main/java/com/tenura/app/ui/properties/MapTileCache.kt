package com.tenura.app.ui.properties

import android.content.Context
import android.graphics.BitmapFactory
import android.util.AtomicFile
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Properties

internal data class MapTile(val zoom: Int, val x: Int, val y: Int)

internal class MapTileCache(context: Context) {
    private val directory = File(context.cacheDir, "property-map-tiles")
    private val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName

    fun load(tile: MapTile): ImageBitmap? =
        synchronized(tileLocks[Math.floorMod(tile.hashCode(), tileLocks.size)]) { loadTile(tile) }

    private fun loadTile(tile: MapTile): ImageBitmap? = runCatching {
        directory.mkdirs()
        val prefix = "${tile.zoom}-${tile.x}-${tile.y}"
        val image = File(directory, "$prefix.png")
        val headersFile = File(directory, "$prefix.headers")
        val headers = Properties()
        if (headersFile.isFile) headersFile.inputStream().use(headers::load)
        val expires = headers.getProperty("expires")?.toLongOrNull() ?: 0
        if (image.isFile && expires > System.currentTimeMillis()) {
            BitmapFactory.decodeFile(image.path)?.let { return it.asImageBitmap() }
        }
        val connection = (URL("https://tile.openstreetmap.org/${tile.zoom}/${tile.x}/${tile.y}.png")
            .openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000
            readTimeout = 6_000
            setRequestProperty("User-Agent", "Tenura/$version (Android; com.tenura.app)")
            if (image.isFile) {
                headers.getProperty("etag")?.let { setRequestProperty("If-None-Match", it) }
                headers.getProperty("modified")?.let { setRequestProperty("If-Modified-Since", it) }
            }
        }
        try {
            when (connection.responseCode) {
                HttpURLConnection.HTTP_NOT_MODIFIED -> {
                    storeHeaders(connection, headersFile, headers)
                    BitmapFactory.decodeFile(image.path)?.asImageBitmap()
                }
                HttpURLConnection.HTTP_OK -> {
                    val bytes = connection.inputStream.use { it.readBytes() }
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                    if (!connection.getHeaderField("Cache-Control").orEmpty().contains("no-store", ignoreCase = true)) {
                        save(image, bytes)
                        storeHeaders(connection, headersFile, Properties())
                        trimCache()
                    }
                    bitmap.asImageBitmap()
                }
                else -> null
            }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    private fun storeHeaders(connection: HttpURLConnection, target: File, headers: Properties) {
        val now = System.currentTimeMillis()
        val control = connection.getHeaderField("Cache-Control") ?: headers.getProperty("control").orEmpty()
        val maxAgeSeconds = MAX_AGE.find(control)?.groupValues?.get(1)?.toLongOrNull()
        val expires = when {
            control.contains("no-cache", ignoreCase = true) -> now
            maxAgeSeconds != null -> {
                val age = connection.getHeaderFieldInt("Age", 0).coerceAtLeast(0)
                now + (maxAgeSeconds - age).coerceIn(0, 31_536_000) * 1000
            }
            else -> connection.getHeaderFieldDate("Expires", now + 7 * 86_400_000L)
        }
        headers.setProperty("control", control)
        headers.setProperty("expires", expires.toString())
        connection.getHeaderField("ETag")?.let { headers.setProperty("etag", it) }
        connection.getHeaderField("Last-Modified")?.let { headers.setProperty("modified", it) }
        val bytes = java.io.ByteArrayOutputStream().use { out ->
            headers.store(out, null)
            out.toByteArray()
        }
        save(target, bytes)
    }

    private fun save(file: File, bytes: ByteArray) {
        val atomic = AtomicFile(file)
        val out = atomic.startWrite()
        try {
            out.write(bytes)
            atomic.finishWrite(out)
        } catch (e: java.io.IOException) {
            atomic.failWrite(out)
            throw e
        }
    }

    private fun trimCache() {
        val tiles = directory.listFiles { file -> file.extension == "png" } ?: return
        if (tiles.size <= 512) return
        tiles.sortedBy(File::lastModified).take(tiles.size - 512).forEach { file ->
            file.delete()
            File(directory, file.nameWithoutExtension + ".headers").delete()
        }
    }

    private companion object {
        val tileLocks = Array(32) { Any() }
        val MAX_AGE = Regex("(?:^|,)\\s*max-age=(\\d+)", RegexOption.IGNORE_CASE)
    }
}

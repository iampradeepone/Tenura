package com.tenura.app.data.drive

import com.tenura.app.domain.RemoteBackup
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant

/** A Drive request that failed. [code] is the HTTP status (401 = sign-in expired, 0 = no connection). */
class DriveException(message: String, val code: Int = 0) : Exception(message)

/**
 * The few Google Drive v3 calls the backup needs, over plain HTTPS. Everything lives in the app's private
 * "appDataFolder": hidden from the Drive file list, readable only by this app, counted in the owner's Drive storage.
 * Blocking calls: run on Dispatchers.IO.
 */
class DriveApi(private val accessToken: String) {
    private val base = "https://www.googleapis.com/drive/v3"
    private val uploadBase = "https://www.googleapis.com/upload/drive/v3"
    private val fields = "id,name,size,modifiedTime,md5Checksum,appProperties"

    /** The Google account the backups go to, e.g. "owner@gmail.com". */
    fun accountEmail(): String =
        JSONObject(request("GET", "$base/about?fields=" + enc("user(emailAddress)"))).optJSONObject("user")?.optString("emailAddress").orEmpty()

    /** Every file in the app folder, newest first. */
    fun list(): List<RemoteBackup> {
        val url = "$base/files?spaces=appDataFolder&pageSize=100&orderBy=" + enc("modifiedTime desc") + "&fields=" + enc("files($fields)")
        val files = JSONObject(request("GET", url)).optJSONArray("files") ?: return emptyList()
        return (0 until files.length()).map { parse(files.getJSONObject(it)) }
    }

    /** Fresh metadata for one file, straight from Drive (used to verify an upload). */
    fun get(id: String): RemoteBackup = parse(JSONObject(request("GET", "$base/files/$id?fields=" + enc(fields))))

    /**
     * Uploads [file] with a resumable session (reliable on mobile data). Returns Drive's metadata for the stored file,
     * including the MD5 checksum Drive computed from the bytes it received.
     */
    fun upload(file: File, name: String, properties: Map<String, String>): RemoteBackup {
        val metadata = JSONObject()
            .put("name", name)
            .put("mimeType", "application/zip")
            .put("parents", org.json.JSONArray().put("appDataFolder"))
            .put("appProperties", JSONObject(properties as Map<*, *>))
        val start = open("POST", "$uploadBase/files?uploadType=resumable&fields=" + enc(fields))
        start.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        start.setRequestProperty("X-Upload-Content-Type", "application/zip")
        start.setRequestProperty("X-Upload-Content-Length", file.length().toString())
        start.doOutput = true
        start.outputStream.use { it.write(metadata.toString().toByteArray()) }
        check(start)
        val session = start.getHeaderField("Location") ?: throw DriveException("Google Drive didn't accept the upload")
        start.disconnect()

        val put = (URL(session).openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            doOutput = true
            connectTimeout = 30_000
            readTimeout = 120_000
            setFixedLengthStreamingMode(file.length())
            setRequestProperty("Content-Type", "application/zip")
        }
        file.inputStream().use { input -> put.outputStream.use { input.copyTo(it, 64 * 1024) } }
        val body = check(put)
        return parse(JSONObject(body))
    }

    fun download(id: String, target: File) {
        val c = open("GET", "$base/files/$id?alt=media")
        check(c, readBody = false)
        c.inputStream.use { input -> target.outputStream().use { input.copyTo(it, 64 * 1024) } }
        c.disconnect()
    }

    fun delete(id: String) {
        request("DELETE", "$base/files/$id")
    }

    // ------------------------------------------------------------------ plumbing

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun open(method: String, url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("Authorization", "Bearer $accessToken")
        }

    private fun request(method: String, url: String): String {
        val c = open(method, url)
        return try { check(c) } finally { c.disconnect() }
    }

    /** Throws a readable [DriveException] for non-2xx answers; returns the body otherwise. */
    private fun check(c: HttpURLConnection, readBody: Boolean = true): String {
        val code = try { c.responseCode } catch (e: IOException) { throw DriveException("No internet connection", 0) }
        if (code !in 200..299) {
            val detail = runCatching { c.errorStream?.bufferedReader()?.readText() }.getOrNull().orEmpty()
            throw DriveException(
                when (code) {
                    401 -> "Google sign-in expired. Connect Google Drive again."
                    403 -> if (detail.contains("storageQuotaExceeded")) "Your Google Drive is full" else "Google Drive refused access"
                    404 -> "Backup not found on Google Drive"
                    else -> "Google Drive error ($code)"
                },
                code,
            )
        }
        return if (readBody) c.inputStream.bufferedReader().use { it.readText() } else ""
    }

    private fun parse(o: JSONObject): RemoteBackup {
        val props = o.optJSONObject("appProperties")
        return RemoteBackup(
            id = o.optString("id"),
            name = o.optString("name"),
            sizeBytes = o.optString("size", "0").toLongOrNull() ?: 0L,
            modifiedMillis = runCatching { Instant.parse(o.optString("modifiedTime")).toEpochMilli() }.getOrDefault(0L),
            md5 = o.optString("md5Checksum"),
            device = props?.optString("device").orEmpty(),
            appVersion = props?.optString("appVersion").orEmpty(),
            schemaVersion = props?.optString("schema")?.toIntOrNull() ?: 0,
            tenants = props?.optString("tenants")?.toIntOrNull() ?: -1,
            documents = props?.optString("documents")?.toIntOrNull() ?: -1,
        )
    }
}

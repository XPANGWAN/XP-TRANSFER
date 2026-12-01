package com.xp.transfer.data.downloads

import android.content.Context
import android.net.Uri
import com.xp.transfer.data.files.PackageFile
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLConnection
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale

class DirectPackageDownloader(private val context: Context) {
    fun download(rawUrl: String, onProgress: (Long, Long?) -> Unit): PackageFile {
        val initialUrl = URL(rawUrl.trim())
        require(initialUrl.protocol.equals("https", true) || initialUrl.protocol.equals("http", true)) {
            "Only HTTP and HTTPS download links are supported."
        }
        require(initialUrl.userInfo == null) { "Links containing embedded credentials are not supported." }

        val directory = File(context.getExternalFilesDir(null) ?: context.filesDir, "packages")
        if (!directory.exists() && !directory.mkdirs()) error("Unable to create the package download folder.")

        var connection: HttpURLConnection? = null
        var temporary: File? = null
        try {
            connection = (initialUrl.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("User-Agent", "XP-TRANSFER/0.1")
                setRequestProperty("Accept", "application/vnd.playstation.package, application/octet-stream, */*")
            }
            val status = connection.responseCode
            require(status in 200..299) { "Download server returned HTTP $status." }
            require(connection.url.protocol.equals("http", true) || connection.url.protocol.equals("https", true)) {
                "The download redirected to an unsupported protocol."
            }

            val disposition = connection.getHeaderField("Content-Disposition").orEmpty()
            val headerName = Regex("""filename\*\s*=\s*UTF-8''([^;]+)""", RegexOption.IGNORE_CASE)
                .find(disposition)?.groupValues?.getOrNull(1)
                ?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
                ?: Regex("""filename\s*=\s*"?([^";]+)""", RegexOption.IGNORE_CASE)
                    .find(disposition)?.groupValues?.getOrNull(1)
            val urlName = connection.url.path.substringAfterLast('/').takeIf { it.isNotBlank() }
            val fileName = (headerName ?: urlName ?: "download.pkg")
                .substringBefore('?').substringAfterLast('/')
            val mime = connection.contentType?.substringBefore(';')?.lowercase(Locale.US)
            val isPkg = fileName.endsWith(".pkg", true) ||
                mime == "application/vnd.playstation.package" || mime == "application/x-pkg"
            require(isPkg) { "The link did not identify a PKG file. Use a direct .pkg download URL." }

            val normalizedName = if (fileName.endsWith(".pkg", true)) {
                fileName
            } else {
                fileName.substringBeforeLast('.', fileName) + ".pkg"
            }
            val safeName = normalizedName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                .take(120).ifBlank { "download.pkg" }
            val target = File(directory, safeName)
            temporary = File.createTempFile("xp-transfer-", ".part", directory)
            val total = connection.contentLengthLong.takeIf { it >= 0L }
            var downloaded = 0L
            connection.inputStream.buffered().use { input ->
                FileOutputStream(temporary).buffered().use { output ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        output.write(buffer, 0, count)
                        downloaded += count
                        onProgress(downloaded, total)
                    }
                    output.flush()
                }
            }
            require(downloaded > 0L) { "The server returned an empty file." }
            require(total == null || downloaded == total) {
                "The download was incomplete: received $downloaded of $total bytes."
            }

            try {
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            temporary = null
            return PackageFile(
                uri = Uri.fromFile(target),
                name = target.name,
                sizeBytes = target.length(),
                mimeType = URLConnection.guessContentTypeFromName(target.name)
            )
        } catch (error: Exception) {
            temporary?.delete()
            throw error
        } finally {
            connection?.disconnect()
        }
    }
}

package com.xp.transfer.data.downloads

import android.content.Context
import android.net.Uri
import com.xp.transfer.data.files.PackageFile
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLConnection
import java.util.Locale

class DirectPackageDownloader(private val context: Context) {
    fun download(rawUrl: String, onProgress: (Long, Long?) -> Unit): PackageFile {
        val parsed = URL(rawUrl.trim())
        require(parsed.protocol.equals("https", true) || parsed.protocol.equals("http", true)) {
            "Only HTTP and HTTPS download links are supported."
        }
        require(parsed.userInfo == null) { "Links containing embedded credentials are not supported." }

        val directory = File(context.getExternalFilesDir(null) ?: context.filesDir, "packages")
        if (!directory.exists() && !directory.mkdirs()) error("Unable to create the package download folder.")

        var connection: HttpURLConnection? = null
        var temporary: File? = null
        try {
            connection = (URL(rawUrl.trim()).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("User-Agent", "XP-TRANSFER/0.1")
            }
            val status = connection.responseCode
            require(status in 200..299) { "Download server returned HTTP $status." }

            val disposition = connection.getHeaderField("Content-Disposition").orEmpty()
            val headerName = Regex("""filename\\*=UTF-8''([^;]+)""", RegexOption.IGNORE_CASE)
                .find(disposition)?.groupValues?.getOrNull(1)
                ?: Regex("""filename="?([^";]+)""", RegexOption.IGNORE_CASE)
                    .find(disposition)?.groupValues?.getOrNull(1)
            val urlName = connection.url.path.substringAfterLast('/').takeIf { it.isNotBlank() }
            val fileName = (headerName ?: urlName ?: "download.pkg")
                .substringBefore('?').substringAfterLast('/')
            val mime = connection.contentType?.substringBefore(';')?.lowercase(Locale.US)
            val isPkg = fileName.endsWith(".pkg", true) ||
                mime == "application/vnd.playstation.package" || mime == "application/x-pkg"
            require(isPkg) { "The link did not identify a PKG file. Use a direct .pkg download URL." }

            val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                .take(120).ifBlank { "download.pkg" }
            val target = File(directory, safeName)
            temporary = File(directory, "${safeName}.${System.nanoTime()}.part")
            val total = connection.contentLengthLong.takeIf { it >= 0L }
            var downloaded = 0L
            connection.inputStream.buffered().use { input ->
                FileOutputStream(temporary).buffered().use { output ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        downloaded += count
                        onProgress(downloaded, total)
                    }
                }
            }
            require(downloaded > 0L) { "The server returned an empty file." }
            if (target.exists() && !target.delete()) error("Unable to replace the previous download.")
            if (!temporary.renameTo(target)) error("Unable to finalize the downloaded package.")
            temporary = null
            return PackageFile(
                target.let(Uri::fromFile),
                target.name,
                target.length(),
                URLConnection.guessContentTypeFromName(target.name)
            )
        } catch (error: Exception) {
            temporary?.delete()
            throw error
        } finally {
            connection?.disconnect()
        }
    }
}

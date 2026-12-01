package com.xp.transfer.data.files

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.util.Locale

data class PackageFile(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long?,
    val mimeType: String?,
    val coverUri: Uri? = null,
    val titleId: String? = Regex("""(?i)CUSA\d{5}""").find(name)?.value?.uppercase(Locale.ROOT),
    val contentId: String? = Regex("""(?i)[A-Z]{2}\d{4}-CUSA\d{5}_00-[A-Z0-9_]+""").find(name)?.value?.uppercase(Locale.ROOT),
    val contentType: String = "PS4GD"
) {
    val displayTitle: String
        get() = name.substringBeforeLast('.', name)
            .replace(Regex("""(?i)[._-]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    val sizeLabel: String
        get() = sizeBytes?.let { bytes ->
            when {
                bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
                bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
                bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
                else -> "$bytes B"
            }
        } ?: "Size unavailable"
}

object PackageFileRepository {
    private val titleIdPattern = Regex("""(?i)CUSA\d{5}""")
    private val contentIdPattern = Regex("""(?i)[A-Z]{2}\d{4}-CUSA\d{5}_00-[A-Z0-9_]+""")

    fun inspect(context: Context, uri: Uri): PackageFile {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "package.pkg"
        var size: Long? = null
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) cursor.getString(nameIndex)?.let { name = it }
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex).takeIf { it >= 0L }
            }
        }
        require(name.substringAfterLast('.', "").equals("pkg", ignoreCase = true)) {
            "Please select a file with the .pkg extension."
        }
        val header = readHeaderMetadata(context, uri)
        val contentId = contentIdPattern.find(name)?.value?.uppercase(Locale.ROOT) ?: header.second
        val titleId = titleIdPattern.find(name)?.value?.uppercase(Locale.ROOT)
            ?: header.first
            ?: contentId?.let { titleIdPattern.find(it)?.value?.uppercase(Locale.ROOT) }
        return PackageFile(
            uri = uri, name = name, sizeBytes = size,
            mimeType = context.contentResolver.getType(uri),
            titleId = titleId, contentId = contentId
        )
    }

    /** Reads only the small PKG header area; never loads the full game into memory. */
    private fun readHeaderMetadata(context: Context, uri: Uri): Pair<String?, String?> = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val header = ByteArray(1024 * 1024)
            var offset = 0
            while (offset < header.size) {
                val count = input.read(header, offset, header.size - offset)
                if (count < 0) break
                if (count == 0) continue
                offset += count
            }
            val text = String(header, 0, offset, Charsets.US_ASCII)
            titleIdPattern.find(text)?.value?.uppercase(Locale.ROOT) to
                contentIdPattern.find(text)?.value?.uppercase(Locale.ROOT)
        }
    }.getOrNull() ?: (null to null)

    fun withCover(file: PackageFile, coverUri: Uri): PackageFile = file.copy(coverUri = coverUri)
}
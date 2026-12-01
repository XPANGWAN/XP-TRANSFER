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
    val titleId: String? = Regex("""(?i)CUSA\d{5}""").find(name)?.value?.uppercase(Locale.ROOT)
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

        val titleId = Regex("""(?i)CUSA\d{5}""").find(name)?.value?.uppercase(Locale.ROOT)
            ?: readTitleIdFromPkgHeader(context, uri)

        return PackageFile(
            uri = uri,
            name = name,
            sizeBytes = size,
            mimeType = context.contentResolver.getType(uri),
            titleId = titleId
        )
    }

    private fun readTitleIdFromPkgHeader(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            var skipped = 0L
            while (skipped < 0x40L) {
                val count = input.skip(0x40L - skipped)
                if (count <= 0L) return@use null
                skipped += count
            }
            val header = ByteArray(36)
            var offset = 0
            while (offset < header.size) {
                val count = input.read(header, offset, header.size - offset)
                if (count < 0) return@use null
                offset += count
            }
            Regex("""(?i)CUSA\d{5}""")
                .find(String(header, Charsets.US_ASCII))
                ?.value
                ?.uppercase(Locale.ROOT)
        }
    }.getOrNull()

    fun withCover(file: PackageFile, coverUri: Uri): PackageFile = file.copy(coverUri = coverUri)
}

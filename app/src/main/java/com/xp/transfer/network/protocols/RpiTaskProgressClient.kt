package com.xp.transfer.network.protocols

import java.net.HttpURLConnection
import java.net.URL

data class RpiTaskProgress(
    val transferredBytes: Long?,
    val totalBytes: Long?,
    val preparingPercent: Int?,
    val localCopyPercent: Int?,
    val errorCode: Long?
) {
    fun display(): String {
        if (totalBytes != null && totalBytes > 0L && transferredBytes != null) {
            val percent = (transferredBytes * 100L / totalBytes).coerceIn(0L, 100L)
            return "PS4 transfer: " + percent + "% (" +
                (transferredBytes / (1024L * 1024L)) + " / " +
                (totalBytes / (1024L * 1024L)) + " MB)"
        }
        if (localCopyPercent != null && localCopyPercent >= 0) return "PS4 local copy: " + localCopyPercent + "%"
        if (preparingPercent != null && preparingPercent >= 0) return "PS4 preparing package: " + preparingPercent + "%"
        return "PS4 task is active; detailed progress is not available yet."
    }
}

/** Reads the documented legacy RPI /api/get_task_progress response. */
class RpiTaskProgressClient(private val port: Int = 12800) {
    fun fetch(ps4Ip: String, taskId: Long): RpiTaskProgress {
        require(taskId >= 0L) { "Invalid PS4 task ID." }
        val connection = (URL("http://" + ps4Ip + ":" + port + "/api/get_task_progress")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 4000
            readTimeout = 5000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val body = "{\"task_id\":" + taskId + "}"
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            require(status in 200..299) { "PS4 progress request returned HTTP " + status + ": " + response }
            require(!response.contains("\"status\": \"fail\"") && !response.contains("\"status\":\"fail\"")) {
                "PS4 could not read task progress: " + response
            }
            fun number(field: String): Long? {
                val pattern = Regex("\"" + field + "\"\\s*:\\s*(0x[0-9A-Fa-f]+|[0-9]+)")
                val value = pattern.find(response)?.groupValues?.getOrNull(1) ?: return null
                return if (value.startsWith("0x", true)) value.substring(2).toLongOrNull(16) else value.toLongOrNull()
            }
            return RpiTaskProgress(
                transferredBytes = number("transferred_total"),
                totalBytes = number("length_total"),
                preparingPercent = number("preparing_percent")?.toInt(),
                localCopyPercent = number("local_copy_percent")?.toInt(),
                errorCode = number("error")
            )
        } finally {
            connection.disconnect()
        }
    }
}

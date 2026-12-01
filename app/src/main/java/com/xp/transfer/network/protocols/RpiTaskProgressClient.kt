package com.xp.transfer.network.protocols

import org.json.JSONObject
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
            val percent = (transferredBytes.coerceAtLeast(0L) * 100L / totalBytes).coerceIn(0L, 100L)
            return "PS4 transfer: $percent% (" +
                (transferredBytes / (1024L * 1024L)) + " / " +
                (totalBytes / (1024L * 1024L)) + " MB)"
        }
        if (localCopyPercent != null && localCopyPercent >= 0) return "PS4 local copy: " + localCopyPercent.coerceAtMost(100) + "%"
        if (preparingPercent != null && preparingPercent >= 0) return "PS4 preparing package: " + preparingPercent.coerceAtMost(100) + "%"
        return "PS4 task is active; detailed progress is not available yet."
    }
}

/** Reads the RPI task progress response without depending on JSON whitespace or field order. */
class RpiTaskProgressClient(private val port: Int = 12800) {
    fun fetch(ps4Ip: String, taskId: Long): RpiTaskProgress {
        require(taskId >= 0L) { "Invalid PS4 task ID." }
        val connection = (URL("http://$ps4Ip:$port/api/get_task_progress")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 5000
            readTimeout = 10000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val body = JSONObject().put("task_id", taskId).toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            require(status in 200..299) {
                "PS4 progress request returned HTTP $status" +
                    if (response.isNotBlank()) ": $response" else "."
            }
            val json = runCatching { JSONObject(response) }
                .getOrElse { throw IllegalStateException("PS4 returned an invalid progress response.", it) }
            val state = json.optString("status", "")
            require(!state.equals("fail", true) && !state.equals("error", true)) {
                "PS4 could not read task progress: $response"
            }

            fun number(field: String): Long? {
                val value = json.opt(field) ?: return null
                if (value == JSONObject.NULL) return null
                return when (value) {
                    is Number -> value.toLong()
                    is String -> {
                        val trimmed = value.trim()
                        if (trimmed.startsWith("0x", true)) trimmed.substring(2).toLongOrNull(16)
                        else trimmed.toLongOrNull()
                    }
                    else -> null
                }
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

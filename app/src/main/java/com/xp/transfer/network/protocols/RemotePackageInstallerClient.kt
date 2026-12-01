package com.xp.transfer.network.protocols

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL

data class InstallResponse(val accepted: Boolean, val message: String, val taskId: Long? = null)

class RemotePackageInstallerClient(private val port: Int = 12800) {
    fun validateIp(value: String): String {
        val candidate = value.trim()
        require(candidate.matches(Regex("^(?:[0-9]{1,3}\\.){3}[0-9]{1,3}$"))) {
            "Enter a valid PS4 IPv4 address."
        }
        val bytes = candidate.split('.').map { it.toInt() }
        require(bytes.all { it in 0..255 }) { "Enter a valid PS4 IPv4 address." }
        val address = InetAddress.getByName(candidate)
        require(address.isSiteLocalAddress && !address.isLoopbackAddress) {
            "The PS4 address must be on your local network."
        }
        return address.hostAddress ?: candidate
    }

    fun installDirect(ps4Ip: String, packageUrl: String): InstallResponse {
        val ip = validateIp(ps4Ip)
        val parsedPackageUrl = URL(packageUrl)
        require(parsedPackageUrl.protocol.equals("http", true) || parsedPackageUrl.protocol.equals("https", true)) {
            "The package URL must use HTTP or HTTPS."
        }
        require(parsedPackageUrl.host.isNotBlank() && parsedPackageUrl.userInfo == null) {
            "The package URL is invalid or contains embedded credentials."
        }
        val connection = (URL("http://$ip:$port/api/install").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 5000
            readTimeout = 60000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val body = JSONObject()
                .put("type", "direct")
                .put("packages", org.json.JSONArray().put(packageUrl))
                .toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) return InstallResponse(false, "PS4 returned HTTP $status: $response")
            val message = runCatching {
                val json = JSONObject(response)
                json.optString("message").ifBlank { json.optString("status").ifBlank { response.ifBlank { "Request accepted by PS4." } } }
            }.getOrDefault(response.ifBlank { "Request accepted by PS4." })
            val accepted = !message.contains("fail", true) && !message.contains("error", true)
            val taskId = runCatching { JSONObject(response).optLong("task_id", -1L).takeIf { it >= 0L } }.getOrNull()
            return InstallResponse(accepted, message, taskId)
        } finally {
            connection.disconnect()
        }
    }

    fun probe(ps4Ip: String): Boolean {
        val ip = validateIp(ps4Ip)
        val connection = (URL("http://$ip:$port/api/is_exists").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 2500
            readTimeout = 2500
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        return try {
            connection.outputStream.use {
                it.write("{\"title_id\":\"CUSA00000\"}".toByteArray(Charsets.UTF_8))
            }
            connection.responseCode in 200..299
        } finally {
            connection.disconnect()
        }
    }
}

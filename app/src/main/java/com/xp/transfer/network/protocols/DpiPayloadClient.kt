package com.xp.transfer.network.protocols

import android.content.Context
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.DataOutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

class DpiTransportException(message: String, val safeToFallback: Boolean, cause: Throwable? = null) : IllegalStateException(message, cause)

data class DpiTransferSession(
    val callbackSocket: Socket,
    val ps4Port: Int,
    private val onClosed: (() -> Unit)? = null
) : Closeable {
    private val closed = AtomicBoolean(false)

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        runCatching { callbackSocket.shutdownOutput() }
        runCatching { callbackSocket.close() }
        runCatching { onClosed?.invoke() }
    }
}

data class DpiTransferResult(
    val accepted: Boolean,
    val message: String,
    val session: DpiTransferSession? = null
)

/**
 * GoldHEN BinLoader adapter compatible with the DirectPackageInstaller v1 payload protocol.
 * A PKG is served over HTTP Range; the DPI payload is sent separately to BinLoader.
 */
class DpiPayloadClient(
    private val payloadPortCandidates: List<Int> = listOf(9090, 9021, 9020),
    private val callbackTimeoutMs: Int = 12_000
 ) {
    fun probe(ps4Ip: String): Boolean {
        val ip = runCatching { InetAddress.getByName(ps4Ip) }.getOrNull() ?: return false
        if (ip !is Inet4Address || ip.isLoopbackAddress) return false
        val statusReady = runCatching {
            val connection = (URL("http://$ps4Ip:9090/status").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 1_000
                readTimeout = 1_000
            }
            try {
                if (connection.responseCode !in 200..299) false
                else connection.inputStream.bufferedReader().use { it.readText() }
                    .replace(" ", "").replace("\n", "").contains("\"status\":\"ready\"")
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(false)
        if (statusReady) return true

        // Some compatible payload loaders expose only their raw TCP listener.
        return payloadPortCandidates.any { port ->
            runCatching {
                Socket().use { socket ->
                    socket.connect(java.net.InetSocketAddress(ip, port), 1_000)
                    true
                }
            }.getOrDefault(false)
        }
    }

    fun sendPackage(
        context: Context,
        ps4Ip: String,
        phoneHttpUrl: String,
        packageName: String,
        contentId: String,
        packageType: String,
        packageSize: Long,
        iconBytes: ByteArray? = null,
        onSessionClosed: (() -> Unit)? = null
    ): DpiTransferResult {
        require(packageSize > 0L) { "The PKG size is unknown or empty." }
        require(contentId.isNotBlank()) { "The PKG Content ID could not be detected. DPI needs package metadata." }
        require(packageType.matches(Regex("PS4[A-Z]{2,4}"))) { "Unsupported PS4 package type." }

        val httpUri = URI(phoneHttpUrl)
        require(httpUri.scheme.equals("http", true) && httpUri.host != null) {
            "The local package server URL is invalid."
        }
        val phoneAddress = InetAddress.getByName(httpUri.host)
        require(phoneAddress is Inet4Address && !phoneAddress.isLoopbackAddress) {
            "DPI requires a reachable phone IPv4 address on the PS4 LAN."
        }
        val ps4Address = InetAddress.getByName(ps4Ip)
        require(ps4Address is Inet4Address) { "The PS4 address must be IPv4." }

        val callbackServer = ServerSocket()
        callbackServer.reuseAddress = true
        callbackServer.bind(java.net.InetSocketAddress(phoneAddress, 0), 1)
        callbackServer.soTimeout = callbackTimeoutMs
        val callbackPort = callbackServer.localPort
        var payloadSocket: Socket? = null
        var payloadHandedOff = false
        try {
            val patchedPayload = loadAndPatchPayload(context, phoneAddress, callbackPort)
            var lastError: Exception? = null
            var selectedPort: Int? = null
            for (port in payloadPortCandidates) {
                val candidate = Socket()
                try {
                    candidate.connect(java.net.InetSocketAddress(ps4Address, port), 3_000)
                    candidate.soTimeout = 5_000
                    candidate.tcpNoDelay = true
                    payloadSocket = candidate
                    selectedPort = port
                    break
                } catch (error: Exception) {
                    lastError = error
                    runCatching { candidate.close() }
                }
            }
            val sender = payloadSocket ?: throw DpiTransportException(
                "GoldHEN BinLoader did not respond on ports ${payloadPortCandidates.joinToString()}. Enable Payload Server in GoldHEN.",
                safeToFallback = true,
                cause = lastError
            )

            sender.getOutputStream().use { output ->
                output.write(patchedPayload)
                output.flush()
            }
            payloadHandedOff = true
            runCatching { sender.close() }
            payloadSocket = null

            val callback = callbackServer.accept()
            if (!callback.inetAddress.address.contentEquals(ps4Address.address)) {
                runCatching { callback.close() }
                throw DpiTransportException("A different LAN device connected to the DPI callback port.", safeToFallback = false)
            }
            callback.tcpNoDelay = true
            callback.soTimeout = 30_000
            try {
                val packet = buildPackageMetadata(
                    phoneHttpUrl,
                    packageName,
                    contentId,
                    packageType,
                    packageSize,
                    iconBytes
                )
                callback.getOutputStream().apply {
                    write(packet)
                    flush()
                }
                callbackServer.close()
                return DpiTransferResult(
                    accepted = true,
                    message = "BinLoader callback connected and DPI package metadata was sent. Keep XP-TRANSFER open while the PS4 downloads the PKG.",
                    session = DpiTransferSession(callback, selectedPort ?: payloadPortCandidates.first(), onSessionClosed)
                )
            } catch (error: Exception) {
                runCatching { callback.close() }
                throw error
            }
        } catch (error: Exception) {
            runCatching { payloadSocket?.close() }
            runCatching { callbackServer.close() }
            if (error is DpiTransportException) throw error
            throw DpiTransportException(
                error.message ?: "DPI transfer failed.",
                safeToFallback = !payloadHandedOff,
                cause = error
            )
        }
    }

    private fun loadAndPatchPayload(
        context: Context,
        phoneAddress: InetAddress,
        callbackPort: Int
    ): ByteArray {
        val encoded = context.assets.open("dpi_payload.b64").bufferedReader(Charsets.US_ASCII).use { it.readText() }
        val bytes = Base64.decode(encoded, Base64.DEFAULT)
        val marker = byteArrayOf(0xB4.toByte(), 0xB4.toByte(), 0xB4.toByte(), 0xB4.toByte(), 0xB4.toByte(), 0xB4.toByte())
        val offset = bytes.indexOfSequence(marker)
        require(offset >= 0 && offset + 6 <= bytes.size) {
            "The bundled DPI installer payload is invalid (callback marker missing)."
        }
        val ipBytes = phoneAddress.address
        require(ipBytes.size == 4) { "DPI payload supports IPv4 callback addresses only." }
        ipBytes.copyInto(bytes, offset)
        if (callbackPort > 0) {
            bytes[offset + 4] = (callbackPort ushr 8).toByte()
            bytes[offset + 5] = callbackPort.toByte()
        }
        return bytes
    }

    private fun buildPackageMetadata(
        url: String,
        name: String,
        contentId: String,
        type: String,
        size: Long,
        icon: ByteArray?
    ): ByteArray {
        val output = ByteArrayOutputStream()
        val data = DataOutputStream(output)
        fun writeIntLE(value: Int) = data.writeInt(Integer.reverseBytes(value))
        fun writeString(value: String) {
            val bytes = value.toByteArray(Charsets.UTF_8)
            writeIntLE(bytes.size)
            data.write(bytes)
        }

        writeIntLE(1) // New package command
        writeString(url)
        writeString(name)
        writeString(contentId)
        writeString(type)
        data.writeLong(java.lang.Long.reverseBytes(size))
        val iconData = icon?.takeIf { it.isNotEmpty() } ?: ByteArray(0)
        writeIntLE(iconData.size)
        if (iconData.isNotEmpty()) data.write(iconData)
        data.flush()
        return output.toByteArray()
    }

    private fun ByteArray.indexOfSequence(sequence: ByteArray): Int {
        if (sequence.isEmpty() || sequence.size > size) return -1
        for (i in 0..(size - sequence.size)) {
            var match = true
            for (j in sequence.indices) {
                if (this[i + j] != sequence[j]) {
                    match = false
                    break
                }
            }
            if (match) return i
        }
        return -1
    }
}

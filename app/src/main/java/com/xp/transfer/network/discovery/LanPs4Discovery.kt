package com.xp.transfer.network.discovery

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class DiscoveredPs4(val address: String, val port: Int = 12800, val apiResponded: Boolean)

object LanPs4Discovery {
    suspend fun scan(port: Int = 12800, timeoutMs: Int = 350): List<DiscoveredPs4> = withContext(Dispatchers.IO) {
        val targets = subnetHosts()
        val pool = Executors.newFixedThreadPool(32)
        try {
            val tasks = targets.map { host ->
                pool.submit<DiscoveredPs4?> {
                    try {
                        Socket().use { socket ->
                            socket.connect(java.net.InetSocketAddress(host, port), timeoutMs)
                            socket.soTimeout = timeoutMs
                            val body = "{\"title_id\":\"CUSA00000\"}"
                            val request = "POST /api/is_exists HTTP/1.1\r\nHost: $host:$port\r\nContent-Type: application/json\r\nContent-Length: ${body.toByteArray().size}\r\nConnection: close\r\n\r\n$body"
                            socket.getOutputStream().apply { write(request.toByteArray(Charsets.US_ASCII)); flush() }
                            val response = socket.getInputStream().bufferedReader().readLine().orEmpty()
                            val apiAnswered = response.contains("200") || response.contains("400") || response.contains("404")
                            DiscoveredPs4(host, port, apiAnswered)
                        }
                    } catch (_: Exception) { null }
                }
            }
            tasks.mapNotNull { runCatching { it.get(timeoutMs.toLong() + 500, TimeUnit.MILLISECONDS) }.getOrNull() }
                .sortedByDescending { it.apiResponded }
        } finally { pool.shutdownNow() }
    }

    private fun subnetHosts(): List<String> {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
        for (network in Collections.list(interfaces)) {
            if (!network.isUp || network.isLoopback) continue
            for (entry in Collections.list(network.interfaceAddresses)) {
                val address = entry.address
                if (address !is Inet4Address || address.isLoopbackAddress || !address.isSiteLocalAddress) continue
                val prefix = entry.networkPrefixLength.toInt().coerceIn(1, 30)
                val ip = address.address.fold(0L) { acc, byte -> (acc shl 8) or (byte.toLong() and 0xff) }
                val mask = (0xffffffffL shl (32 - prefix)) and 0xffffffffL
                val networkId = ip and mask
                val broadcast = networkId or (mask.inv() and 0xffffffffL)
                if (broadcast - networkId > 512L) {
                    val base = ip and 0xffffff00L
                    return (1L..254L).map { n ->
                        InetAddress.getByAddress(byteArrayOf((base shr 24).toByte(), (base shr 16).toByte(), (base shr 8).toByte(), n.toByte())).hostAddress
                    }.filter { it != address.hostAddress }
                }
                return (networkId + 1 until broadcast).map { value ->
                    InetAddress.getByAddress(byteArrayOf((value shr 24).toByte(), (value shr 16).toByte(), (value shr 8).toByte(), value.toByte())).hostAddress
                }.filter { it != address.hostAddress }
            }
        }
        emptyList()
    }
}

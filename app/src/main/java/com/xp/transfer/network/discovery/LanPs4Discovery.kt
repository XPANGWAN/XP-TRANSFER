package com.xp.transfer.network.discovery

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class DiscoveredPs4(
    val address: String,
    val port: Int = DEFAULT_RPI_PORT,
    val apiResponded: Boolean
)

object LanPs4Discovery {
    private const val DEFAULT_RPI_PORT = 12800
    private const val MAX_HOSTS_PER_INTERFACE = 512
    private const val WORKER_COUNT = 32

    suspend fun scan(
        port: Int = DEFAULT_RPI_PORT,
        timeoutMs: Int = 500
    ): List<DiscoveredPs4> = withContext(Dispatchers.IO) {
        require(port in 1..65535) { "Invalid RPI port." }
        val hosts = subnetHosts()
        if (hosts.isEmpty()) return@withContext emptyList()

        val executor = Executors.newFixedThreadPool(WORKER_COUNT)
        try {
            val futures = hosts.map { host ->
                executor.submit<DiscoveredPs4?> {
                    probeHost(host, port, timeoutMs.coerceAtLeast(100))
                }
            }
            futures.mapNotNull { future ->
                runCatching {
                    future.get(timeoutMs.toLong().coerceAtLeast(100) + 1_000L, TimeUnit.MILLISECONDS)
                }.getOrNull()
            }.sortedWith(
                compareByDescending<DiscoveredPs4> { it.apiResponded }
                    .thenBy { it.address }
            )
        } finally {
            executor.shutdownNow()
        }
    }

    private fun probeHost(host: String, port: Int, timeoutMs: Int): DiscoveredPs4? {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                socket.soTimeout = timeoutMs
                val body = """{"title_id":"CUSA00000"}"""
                val bodyBytes = body.toByteArray(Charsets.UTF_8)
                val request = buildString {
                    append("POST /api/is_exists HTTP/1.1\r\n")
                    append("Host: ").append(host).append(':').append(port).append("\r\n")
                    append("Content-Type: application/json\r\n")
                    append("Content-Length: ").append(bodyBytes.size).append("\r\n")
                    append("Connection: close\r\n\r\n")
                }.toByteArray(Charsets.US_ASCII)
                socket.getOutputStream().apply {
                    write(request)
                    write(bodyBytes)
                    flush()
                }
                val statusLine = socket.getInputStream()
                    .bufferedReader(Charsets.US_ASCII)
                    .use { it.readLine().orEmpty() }
                DiscoveredPs4(host, port, statusLine.contains(" 200 "))
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun subnetHosts(): List<String> {
        val interfaces = NetworkInterface.getNetworkInterfaces()
            ?: return emptyList()
        val localAddresses = mutableSetOf<String>()
        val candidates = linkedSetOf<String>()

        for (networkInterface in Collections.list(interfaces)) {
            val usable = runCatching {
                networkInterface.isUp && !networkInterface.isLoopback
            }.getOrDefault(false)
            if (!usable) continue

            for (interfaceAddress in networkInterface.interfaceAddresses) {
                val address = interfaceAddress.address
                if (address !is Inet4Address ||
                    address.isLoopbackAddress ||
                    !address.isSiteLocalAddress
                ) continue

                val localIp = address.hostAddress ?: continue
                localAddresses.add(localIp)
                val prefix = interfaceAddress.networkPrefixLength.toInt()
                if (prefix !in 1..30) continue

                val ipValue = address.address.fold(0L) { value, octet ->
                    (value shl 8) or (octet.toLong() and 0xffL)
                }
                val mask = (0xffff_ffffL shl (32 - prefix)) and 0xffff_ffffL
                val networkId = ipValue and mask
                val broadcast = networkId or (mask.inv() and 0xffff_ffffL)
                val hostCount = broadcast - networkId - 1L
                if (hostCount <= 0L) continue

                // Avoid scanning huge VPN/corporate subnets; a /24 around the
                // device is a practical and bounded discovery fallback.
                val start: Long
                val end: Long
                if (hostCount > MAX_HOSTS_PER_INTERFACE) {
                    val base = ipValue and 0xffff_ff00L
                    start = base + 1L
                    end = base + 254L
                } else {
                    start = networkId + 1L
                    end = broadcast - 1L
                }

                var candidate = start
                while (candidate <= end) {
                    val bytes = byteArrayOf(
                        (candidate shr 24).toByte(),
                        (candidate shr 16).toByte(),
                        (candidate shr 8).toByte(),
                        candidate.toByte()
                    )
                    val host = InetAddress.getByAddress(bytes).hostAddress
                    if (host != null && host != localIp) candidates.add(host)
                    candidate++
                }
            }
        }
        candidates.removeAll(localAddresses)
        return candidates.toList()
    }
}

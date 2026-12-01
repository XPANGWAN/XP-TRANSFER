package com.xp.transfer.network.discovery

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URL
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

private const val DEFAULT_RPI_PORT = 12800
private const val DEFAULT_BINLOADER_PORT = 9090

data class DiscoveredPs4(
    val address: String,
    val port: Int = DEFAULT_RPI_PORT,
    val rpiResponded: Boolean,
    val binLoaderResponded: Boolean
) {
    val apiResponded: Boolean get() = rpiResponded
    val hasInstallService: Boolean get() = rpiResponded || binLoaderResponded
}

object LanPs4Discovery {
    private const val MAX_HOSTS_PER_INTERFACE = 512
    private const val WORKER_COUNT = 48

    suspend fun scan(
        port: Int = DEFAULT_RPI_PORT,
        timeoutMs: Int = 650
    ): List<DiscoveredPs4> = withContext(Dispatchers.IO) {
        require(port in 1..65535) { "Invalid RPI port." }
        val hosts = subnetHosts()
        if (hosts.isEmpty()) return@withContext emptyList()

        val executor = Executors.newFixedThreadPool(WORKER_COUNT)
        try {
            val futures = hosts.map { host ->
                executor.submit<DiscoveredPs4?> {
                    val rpi = probeRpi(host, port, timeoutMs.coerceAtLeast(100))
                    val binLoader = probeBinLoader(host, timeoutMs.coerceAtLeast(100))
                    if (rpi || binLoader) DiscoveredPs4(host, port, rpi, binLoader) else null
                }
            }
            futures.mapNotNull { future ->
                runCatching {
                    future.get((timeoutMs * 2L) + 1_500L, TimeUnit.MILLISECONDS)
                }.getOrNull()
            }.sortedWith(
                compareByDescending<DiscoveredPs4> { it.binLoaderResponded }
                    .thenByDescending { it.rpiResponded }
                    .thenBy { it.address }
            )
        } finally {
            executor.shutdownNow()
        }
    }

    private fun probeRpi(host: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                socket.soTimeout = timeoutMs
                val body = """{"title_id":"CUSA00000"}"""
                val bytes = body.toByteArray(Charsets.UTF_8)
                val request = buildString {
                    append("POST /api/is_exists HTTP/1.1\r\n")
                    append("Host: ").append(host).append(':').append(port).append("\r\n")
                    append("Content-Type: application/json\r\n")
                    append("Content-Length: ").append(bytes.size).append("\r\n")
                    append("Connection: close\r\n\r\n")
                }.toByteArray(Charsets.US_ASCII)
                socket.getOutputStream().apply {
                    write(request)
                    write(bytes)
                    flush()
                }
                socket.getInputStream().bufferedReader(Charsets.US_ASCII).use { it.readLine().orEmpty() }
                    .contains(" 200 ")
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun probeBinLoader(host: String, timeoutMs: Int): Boolean {
        val statusReady = runCatching {
            val connection = (URL("http://$host:$DEFAULT_BINLOADER_PORT/status").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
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
        return listOf(DEFAULT_BINLOADER_PORT, 9021, 9020).any { port ->
            runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, port), timeoutMs)
                    true
                }
            }.getOrDefault(false)
        }
    }

    private fun subnetHosts(): List<String> {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
        val localAddresses = mutableSetOf<String>()
        val candidates = linkedSetOf<String>()
        for (networkInterface in Collections.list(interfaces)) {
            val usable = runCatching { networkInterface.isUp && !networkInterface.isLoopback }.getOrDefault(false)
            if (!usable) continue
            for (interfaceAddress in networkInterface.interfaceAddresses) {
                val address = interfaceAddress.address
                if (address !is Inet4Address || address.isLoopbackAddress || !address.isSiteLocalAddress) continue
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

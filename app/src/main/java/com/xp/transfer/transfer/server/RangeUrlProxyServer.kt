package com.xp.transfer.transfer.server

import android.net.Uri
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URL
import java.util.Collections
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class RemotePkgInfo(
    val finalUrl: String,
    val fileName: String,
    val sizeBytes: Long,
    val contentId: String,
    val contentType: String = "PS4GD"
)

/** Streams remote PKG byte ranges through the phone without staging the package to disk. */
class RangeUrlProxyServer(
    private val info: RemotePkgInfo,
    private val port: Int = 8788
) : AutoCloseable {
    private val running = AtomicBoolean(false)
    private val workers = Executors.newFixedThreadPool(6)
    private var listener: ServerSocket? = null
    private val token = UUID.randomUUID().toString().replace("-", "")
    @Volatile private var lastRequestAtMs: Long = 0L
    private val idleTimeoutMs = 5 * 60 * 1000L

    fun start(): String {
        check(running.compareAndSet(false, true)) { "URL proxy is already running." }
        try {
            val ip = findLanIpv4() ?: error("No local Wi-Fi IPv4 address was found.")
            val socket = ServerSocket(port, 24, java.net.InetAddress.getByName("0.0.0.0"))
            socket.soTimeout = 1000
            listener = socket
            lastRequestAtMs = System.currentTimeMillis()
            Thread({
                while (running.get()) {
                    try {
                        val client = socket.accept()
                        workers.execute { handle(client) }
                    } catch (_: java.net.SocketTimeoutException) {
                        val last = lastRequestAtMs
                        if (last > 0L && System.currentTimeMillis() - last >= idleTimeoutMs) close()
                    } catch (_: SocketException) {
                        if (running.get()) close()
                    } catch (_: Exception) {
                    }
                }
            }, "xp-transfer-url-proxy").apply { isDaemon = true; start() }
            return "http://" + ip + ":" + port + "/pkg/" + token + "/" + Uri.encode(info.fileName)
        } catch (error: Exception) {
            close()
            throw error
        }
    }

    private fun handle(client: Socket) {
        client.use { socket ->
            socket.soTimeout = 90_000
            val input = BufferedInputStream(socket.getInputStream())
            val output = BufferedOutputStream(socket.getOutputStream())
            val request = readLine(input)?.split(' ') ?: return
            if (request.size < 2) return
            val method = request[0].uppercase()
            val path = request[1].substringBefore('?')
            var rangeHeader: String? = null
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0 && line.substring(0, colon).equals("Range", true)) rangeHeader = line.substring(colon + 1).trim()
            }
            val expectedPath = "/pkg/" + token + "/" + Uri.encode(info.fileName)
            if (path != expectedPath || (method != "GET" && method != "HEAD")) {
                respond(output, 404, "Not Found", 0L)
                return
            }
            val requested = if (rangeHeader == null) null else parseRequestedRange(rangeHeader)
            if (rangeHeader != null && requested == null) {
                output.write(("HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */" +
                    info.sizeBytes + "\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").toByteArray(Charsets.US_ASCII))
                output.flush()
                return
            }
            lastRequestAtMs = System.currentTimeMillis()
            val upstream = (URL(info.finalUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 90_000
                instanceFollowRedirects = true
                requestMethod = method
                setRequestProperty("User-Agent", "XP-TRANSFER/0.1")
                setRequestProperty("Accept", "application/vnd.playstation.package, application/octet-stream, */*")
                if (rangeHeader != null) setRequestProperty("Range", rangeHeader)
            }
            try {
                val status = upstream.responseCode
                val upstreamRange = upstream.getHeaderField("Content-Range")
                val upstreamLength = upstream.getHeaderField("Content-Length")?.toLongOrNull()
                val responseLength: Long
                if (requested != null) {
                    if (status != HttpURLConnection.HTTP_PARTIAL) {
                        respond(output, 502, "Upstream Range Unsupported", 0L)
                        return
                    }
                    val match = contentRangePattern.matchEntire(upstreamRange.orEmpty())
                    val actualStart = match?.groupValues?.getOrNull(1)?.toLongOrNull()
                    val actualEnd = match?.groupValues?.getOrNull(2)?.toLongOrNull()
                    val actualTotal = match?.groupValues?.getOrNull(3)?.toLongOrNull()
                    if (actualStart == null || actualEnd == null || actualTotal == null ||
                        actualStart != requested.first || actualEnd != requested.second ||
                        actualTotal != info.sizeBytes || actualEnd < actualStart) {
                        respond(output, 502, "Upstream Range Mismatch", 0L)
                        return
                    }
                    responseLength = requested.second - requested.first + 1L
                    if (upstreamLength != null && upstreamLength != responseLength) {
                        respond(output, 502, "Upstream Length Mismatch", 0L)
                        return
                    }
                } else {
                    if (status != HttpURLConnection.HTTP_OK) {
                        respond(output, 502, "Unexpected Upstream Status", 0L)
                        return
                    }
                    responseLength = info.sizeBytes
                    if (upstreamLength != null && upstreamLength != responseLength) {
                        respond(output, 502, "Upstream File Size Mismatch", 0L)
                        return
                    }
                }
                val contentType = upstream.contentType?.substringBefore(';') ?: "application/octet-stream"
                val statusLine = if (requested != null) "206 Partial Content" else "200 OK"
                output.write(("HTTP/1.1 " + statusLine + "\r\n").toByteArray(Charsets.US_ASCII))
                output.write(("Content-Type: " + contentType + "\r\n").toByteArray(Charsets.US_ASCII))
                output.write("Accept-Ranges: bytes\r\n".toByteArray(Charsets.US_ASCII))
                output.write(("Content-Length: " + responseLength + "\r\n").toByteArray(Charsets.US_ASCII))
                if (requested != null) output.write(("Content-Range: bytes " + requested.first + "-" +
                    requested.second + "/" + info.sizeBytes + "\r\n").toByteArray(Charsets.US_ASCII))
                output.write("Connection: close\r\n\r\n".toByteArray(Charsets.US_ASCII))
                output.flush()
                if (method == "GET") {
                    upstream.inputStream.use { remote ->
                        val buffer = ByteArray(128 * 1024)
                        var remaining = responseLength
                        while (remaining > 0L && running.get()) {
                            val count = remote.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                            if (count < 0) throw java.io.EOFException("The hosting server ended the PKG range early.")
                            if (count > 0) {
                                lastRequestAtMs = System.currentTimeMillis()
                                output.write(buffer, 0, count)
                                remaining -= count.toLong()
                            }
                        }
                        if (remaining != 0L) throw java.io.EOFException("The local proxy stopped before the requested PKG range was complete.")
                        output.flush()
                    }
                }
            } catch (_: Exception) {
                // Isolate a failed request; the PS4 may retry the range.
            } finally {
                upstream.disconnect()
            }
        }
    }

    private fun parseRequestedRange(header: String): Pair<Long, Long>? {
        if (!header.startsWith("bytes=", true) || header.contains(',')) return null
        val value = header.substringAfter('=').trim()
        val match = Regex("^(\\d+)-(\\d*)$").matchEntire(value) ?: return null
        val start = match.groupValues[1].toLongOrNull() ?: return null
        val end = match.groupValues[2].takeIf { it.isNotEmpty() }?.toLongOrNull() ?: (info.sizeBytes - 1L)
        if (start < 0L || end < start || start >= info.sizeBytes || end >= info.sizeBytes) return null
        return start to end
    }

    private fun respond(output: BufferedOutputStream, code: Int, reason: String, length: Long) {
        output.write(("HTTP/1.1 " + code + " " + reason + "\r\nContent-Type: text/plain\r\nContent-Length: " + length + "\r\nConnection: close\r\n\r\n")
            .toByteArray(Charsets.US_ASCII))
        output.flush()
    }

    private fun readLine(input: BufferedInputStream): String? {
        val bytes = ArrayList<Byte>()
        while (bytes.size < 8192) {
            val value = input.read()
            if (value < 0) return if (bytes.isEmpty()) null else bytes.toByteArray().toString(Charsets.US_ASCII).trimEnd('\r')
            if (value == 10) break
            bytes.add(value.toByte())
        }
        require(bytes.size < 8192) { "HTTP request header line is too long." }
        return bytes.toByteArray().toString(Charsets.US_ASCII).trimEnd('\r')
    }

    private fun findLanIpv4(): String? {
        val interfaces = java.net.NetworkInterface.getNetworkInterfaces() ?: return null
        val candidates = Collections.list(interfaces)
            .filter { runCatching { it.isUp && !it.isLoopback }.getOrDefault(false) }
            .sortedBy {
                when {
                    it.name.startsWith("wlan", true) || it.name.contains("wifi", true) -> 0
                    it.name.startsWith("eth", true) -> 1
                    else -> 2
                }
            }
        for (network in candidates) {
            for (address in Collections.list(network.inetAddresses)) {
                if (address is Inet4Address && !address.isLoopbackAddress &&
                    !address.isLinkLocalAddress && address.isSiteLocalAddress) {
                    return address.hostAddress
                }
            }
        }
        return null
    }

    override fun close() {
        running.set(false)
        runCatching { listener?.close() }
        listener = null
        workers.shutdownNow()
    }

    companion object {
        private val contentRangePattern = Regex("""(?i)^bytes\s+(\d+)-(\d+)/(\d+)$""")
        private val contentIdPattern = Regex("""(?i)[A-Z]{2}\d{4}-CUSA\d{5}_00-[A-Z0-9_]+""")

        /** Reads only the first 1 MiB and requires a valid HTTP 206 Range response. */
        fun inspect(rawUrl: String): RemotePkgInfo {
            val parsed = URL(rawUrl.trim())
            require(parsed.protocol.equals("http", true) || parsed.protocol.equals("https", true)) {
                "Only HTTP and HTTPS PKG links are supported."
            }
            require(parsed.host.isNotBlank() && parsed.userInfo == null) { "The PKG URL is invalid." }
            val connection = (parsed.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("Range", "bytes=0-1048575")
                setRequestProperty("User-Agent", "XP-TRANSFER/0.1")
                setRequestProperty("Accept", "application/vnd.playstation.package, application/octet-stream, */*")
            }
            return try {
                val status = connection.responseCode
                require(status == HttpURLConnection.HTTP_PARTIAL) {
                    "This host does not support HTTP Range requests (HTTP " + status + "). Use a direct PKG host that supports byte ranges."
                }
                val contentRange = connection.getHeaderField("Content-Range")
                    ?: error("The host did not return Content-Range metadata.")
                val rangeMatch = contentRangePattern.matchEntire(contentRange)
                    ?: error("The host returned invalid Content-Range metadata.")
                val rangeStart = rangeMatch.groupValues[1].toLongOrNull()
                val rangeEnd = rangeMatch.groupValues[2].toLongOrNull()
                val total = rangeMatch.groupValues[3].toLongOrNull()
                    ?: error("The host returned invalid file-size metadata.")
                require(rangeStart == 0L && rangeEnd != null && total > 0L && rangeEnd < total) {
                    "The host returned an invalid initial PKG byte range."
                }
                val expectedFirstLength = minOf(1024L * 1024L, total)
                require(rangeEnd + 1L == expectedFirstLength) {
                    "The host returned an incomplete initial byte range."
                }
                val firstBytes = connection.inputStream.use { input ->
                    val buffer = ByteArray(1024 * 1024)
                    var offset = 0
                    while (offset < buffer.size) {
                        val count = input.read(buffer, offset, buffer.size - offset)
                        if (count < 0) break
                        if (count == 0) continue
                        offset += count
                    }
                    buffer.copyOf(offset)
                }
                require(firstBytes.size.toLong() == expectedFirstLength) {
                    "The host returned fewer bytes than its Content-Range header promised."
                }
                val contentId = contentIdPattern.find(String(firstBytes, Charsets.ISO_8859_1))?.value?.uppercase()
                    ?: error("Could not find a PS4 Content ID in the first 1 MiB. This PKG cannot be sent through DPI.")
                val disposition = connection.getHeaderField("Content-Disposition").orEmpty()
                val headerName = Regex("""filename\*?\s*=\s*(?:UTF-8'')?["']?([^;"']+)""", RegexOption.IGNORE_CASE)
                    .find(disposition)?.groupValues?.getOrNull(1)?.trim()
                val pathName = connection.url.path.substringAfterLast('/').takeIf { it.isNotBlank() }
                val rawName = (headerName ?: pathName ?: "remote-package.pkg")
                    .substringBefore('?').substringAfterLast('/')
                val name = (if (rawName.endsWith(".pkg", true)) rawName else rawName + ".pkg")
                    .replace(Regex("[^A-Za-z0-9._-]"), "_").take(120).ifBlank { "remote-package.pkg" }
                RemotePkgInfo(
                    finalUrl = connection.url.toString(),
                    fileName = name,
                    sizeBytes = total,
                    contentId = contentId
                )
            } finally {
                connection.disconnect()
            }
        }
    }
}

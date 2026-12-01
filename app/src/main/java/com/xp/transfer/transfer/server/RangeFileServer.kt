package com.xp.transfer.transfer.server

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.StatFs
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** LAN HTTP server for RPI. Non-seekable SAF sources are staged to cache for reliable Range reads. */
class RangeFileServer(
    private val context: Context,
    private val uri: Uri,
    private val displayName: String,
    private val port: Int = 8787,
    private val expectedSize: Long? = null
) : AutoCloseable {
    private val running = AtomicBoolean(false)
    private val workers = Executors.newFixedThreadPool(4)
    private var listener: ServerSocket? = null
    private var servedUri: Uri = uri
    private var stagedFile: File? = null
    private val token = UUID.randomUUID().toString().replace("-", "")

    fun start(): String {
        check(running.compareAndSet(false, true)) { "File server is already running." }
        try {
            prepareSeekableSource()
            val ip = findLanIpv4() ?: error("No local Wi-Fi IPv4 address was found.")
            val socket = ServerSocket(port, 16, java.net.InetAddress.getByName("0.0.0.0"))
            socket.soTimeout = 1000
            listener = socket
            Thread({
                while (running.get()) {
                    try {
                        val client = socket.accept()
                        workers.execute { handle(client) }
                    } catch (_: java.net.SocketTimeoutException) {
                        // Poll the running flag.
                    } catch (_: SocketException) {
                        if (running.get()) close()
                    } catch (_: Exception) {
                        // Keep serving after an individual client failure.
                    }
                }
            }, "xp-transfer-http-accept").apply { isDaemon = true; start() }
            return "http://$ip:$port/pkg/$token/${Uri.encode(displayName)}"
        } catch (error: Exception) {
            close()
            throw error
        }
    }

    private fun prepareSeekableSource() {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("Android could not open the selected package.")
        descriptor.use { source ->
            val duplicate = ParcelFileDescriptor.dup(source.fileDescriptor)
            val seekable = try {
                FileInputStream(duplicate.fileDescriptor).use { input ->
                    input.channel.position(0L)
                }
                true
            } catch (_: Exception) {
                false
            } finally {
                runCatching { duplicate.close() }
            }
            if (seekable) {
                servedUri = uri
                return
            }

            val knownSize = source.statSize.takeIf { it > 0L } ?: expectedSize?.takeIf { it > 0L }
            if (knownSize != null) {
                val stats = StatFs(context.cacheDir.absolutePath)
                if (stats.availableBytes < knownSize) {
                    throw IllegalStateException("Not enough free cache space to prepare this document for reliable transfer.")
                }
            }
            val directory = File(context.cacheDir, "xp-transfer")
            if (!directory.exists() && !directory.mkdirs()) {
                throw IllegalStateException("Unable to prepare a temporary package file.")
            }
            val staged = File.createTempFile("pkg-", ".cache", directory)
            try {
                val copyDescriptor = ParcelFileDescriptor.dup(source.fileDescriptor)
                var copied = 0L
                FileInputStream(copyDescriptor.fileDescriptor).use { input ->
                    FileOutputStream(staged).buffered().use { output ->
                        val buffer = ByteArray(256 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue
                            output.write(buffer, 0, count)
                            copied += count
                        }
                    }
                }
                runCatching { copyDescriptor.close() }
                if (copied <= 0L) throw IllegalStateException("The selected package is empty.")
                if (knownSize != null && copied != knownSize) {
                    throw IllegalStateException("The selected document changed while it was being prepared.")
                }
                stagedFile = staged
                servedUri = Uri.fromFile(staged)
            } catch (error: Exception) {
                staged.delete()
                throw error
            }
        }
    }

    private fun handle(client: Socket) {
        client.use { socket ->
            socket.soTimeout = 15000
            val input = BufferedInputStream(socket.getInputStream())
            val output = BufferedOutputStream(socket.getOutputStream())
            val requestLine = readLine(input) ?: return
            val parts = requestLine.split(' ')
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val path = parts[1].substringBefore('?')
            var rangeHeader: String? = null
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
                val split = line.indexOf(':')
                if (split > 0 && line.substring(0, split).equals("Range", true)) {
                    rangeHeader = line.substring(split + 1).trim()
                }
            }
            if (path != "/pkg/$token/${Uri.encode(displayName)}" || (method != "GET" && method != "HEAD")) {
                respond(output, 404, "Not Found", "text/plain", 0)
                return
            }
            val descriptor = context.contentResolver.openFileDescriptor(servedUri, "r")
                ?: throw IllegalStateException("Android could not open the prepared package.")
            descriptor.use { pfd ->
                val length = pfd.statSize.takeIf { it > 0L } ?: expectedSize ?: stagedFile?.length() ?: -1L
                if (length <= 0L) throw IllegalStateException("The selected package has an unknown or empty size.")
                val range = parseRange(rangeHeader, length)
                if (rangeHeader != null && range == null) {
                    output.write("HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */$length\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.US_ASCII))
                    output.flush()
                    return
                }
                if (range == null) {
                    respond(output, 200, "OK", "application/octet-stream", length)
                    if (method == "HEAD") return
                    stream(pfd, output, 0L, length)
                } else {
                    val (start, end) = range
                    val count = end - start + 1L
                    val headers = "HTTP/1.1 206 Partial Content\r\nContent-Type: application/octet-stream\r\nAccept-Ranges: bytes\r\nContent-Length: $count\r\nContent-Range: bytes $start-$end/$length\r\nConnection: close\r\n\r\n"
                    output.write(headers.toByteArray(Charsets.US_ASCII))
                    output.flush()
                    if (method != "HEAD") stream(pfd, output, start, count)
                }
            }
        }
    }

    private fun stream(pfd: ParcelFileDescriptor, output: BufferedOutputStream, start: Long, count: Long) {
        val duplicate = ParcelFileDescriptor.dup(pfd.fileDescriptor)
        try {
            FileInputStream(duplicate.fileDescriptor).use { file ->
                file.channel.position(start)
                val buffer = ByteArray(128 * 1024)
                var remaining = count
                while (remaining > 0L) {
                    val read = file.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    if (read < 0) throw IllegalStateException("The package source ended before the requested byte range.")
                    if (read == 0) continue
                    output.write(buffer, 0, read)
                    remaining -= read
                }
                output.flush()
            }
        } finally {
            runCatching { duplicate.close() }
        }
    }

    private fun parseRange(header: String?, length: Long): Pair<Long, Long>? {
        if (header == null) return null
        if (!header.startsWith("bytes=", true)) return null
        val raw = header.substringAfter('=')
        if (raw.contains(',')) return null // Multipart ranges are intentionally rejected, never mis-served as one range.
        val pieces = raw.split('-', limit = 2)
        if (pieces.size != 2) return null
        val start: Long
        val end: Long
        if (pieces[0].isBlank()) {
            val suffixLength = pieces[1].toLongOrNull() ?: return null
            if (suffixLength <= 0L) return null
            start = (length - suffixLength).coerceAtLeast(0L)
            end = length - 1L
        } else {
            start = pieces[0].toLongOrNull() ?: return null
            end = pieces[1].toLongOrNull() ?: (length - 1L)
        }
        if (start < 0L || start >= length || end < start) return null
        return start to minOf(end, length - 1L)
    }

    private fun respond(output: BufferedOutputStream, code: Int, reason: String, mime: String, length: Long) {
        val headers = "HTTP/1.1 $code $reason\r\nContent-Type: $mime\r\nAccept-Ranges: bytes\r\nContent-Length: $length\r\nConnection: close\r\n\r\n"
        output.write(headers.toByteArray(Charsets.US_ASCII))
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
        if (bytes.size >= 8192) throw IllegalArgumentException("HTTP request header line is too long.")
        return bytes.toByteArray().toString(Charsets.US_ASCII).trimEnd('\r')
    }

    private fun findLanIpv4(): String? {
        val interfaces = java.net.NetworkInterface.getNetworkInterfaces() ?: return null
        val candidates = java.util.Collections.list(interfaces)
            .filter { runCatching { it.isUp && !it.isLoopback }.getOrDefault(false) }
            .sortedBy {
                when {
                    it.name.startsWith("wlan", true) || it.name.contains("wifi", true) -> 0
                    it.name.startsWith("eth", true) -> 1
                    else -> 2
                }
            }
        for (network in candidates) {
            for (address in java.util.Collections.list(network.inetAddresses)) {
                if (address is java.net.Inet4Address &&
                    !address.isLoopbackAddress &&
                    !address.isLinkLocalAddress &&
                    address.isSiteLocalAddress
                ) return address.hostAddress
            }
        }
        return null
    }

    override fun close() {
        running.set(false)
        runCatching { listener?.close() }
        listener = null
        workers.shutdownNow()
        stagedFile?.let { runCatching { it.delete() } }
        stagedFile = null
        servedUri = uri
    }
}

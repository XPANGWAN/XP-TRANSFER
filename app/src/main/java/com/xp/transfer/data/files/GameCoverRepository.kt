package com.xp.transfer.data.files

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Resolves official PS4 icon0 artwork from the public PlayStation title database.
 * No API key or user-supplied image is required.
 */
object GameCoverRepository {
    private const val HMAC_KEY = "F5DE66D2680E255B2DF79E74F890EBF349262F618BCAE2A9ACCDEE5156CE8DF2CDF2D48C71173CDC2594465B87405D197CF1AED3B7E9671EEB56CA6753C2E6B0"

    fun fetch(context: Context, titleId: String): Uri? {
        require(titleId.matches(Regex("(?i)CUSA\\d{5}"))) { "Invalid PS4 title ID." }
        val npTitleId = titleId.uppercase() + "_00"
        val digest = Mac.getInstance("HmacSHA1").run {
            init(SecretKeySpec(HMAC_KEY.toByteArray(Charsets.US_ASCII), "HmacSHA1"))
            doFinal(npTitleId.toByteArray(Charsets.US_ASCII)).joinToString("") { "%02X".format(it) }
        }
        val metadataUrl = "https://tmdb.np.dl.playstation.net/tmdb2/${npTitleId}_${digest}/${npTitleId}.json"
        val metadataConnection = request(metadataUrl)
        val metadata = try {
            JSONObject(metadataConnection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            metadataConnection.disconnect()
        }
        val iconUrl = metadata.optJSONArray("icons")?.optJSONObject(0)?.optString("icon").orEmpty()
        if (!iconUrl.startsWith("https://")) return null

        val connection = request(iconUrl)
        try {
            val type = connection.contentType.orEmpty()
            if (!type.startsWith("image/")) return null
            val target = File(context.cacheDir, "game-covers/${titleId.uppercase()}.png")
            target.parentFile?.mkdirs()
            connection.inputStream.use { input -> target.outputStream().use { output -> input.copyTo(output) } }
            if (!target.exists() || target.length() < 128L) {
                target.delete()
                return null
            }
            return Uri.fromFile(target)
        } finally {
            connection.disconnect()
        }
    }

    private fun request(rawUrl: String): HttpURLConnection {
        val connection = URL(rawUrl).openConnection() as HttpURLConnection
        connection.connectTimeout = 12000
        connection.readTimeout = 15000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", "XP-TRANSFER/1.0 Android")
        connection.connect()
        if (connection.responseCode !in 200..299) {
            val code = connection.responseCode
            connection.disconnect()
            throw IllegalStateException("Artwork server returned HTTP $code")
        }
        return connection
    }
}

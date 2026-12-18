package com.linktoqr.app

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.IOException
import java.net.IDN
import java.net.URI

private const val QrImageSize = 1024

internal data class GeneratedQr(val url: String, val bitmap: Bitmap)

internal fun normalizeWebLink(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    if (webAddress(trimmed) != null) return trimmed

    val bare = trimmed.removePrefix("//")
    val absolute = "https://$bare"
    val address = webAddress(absolute) ?: return null
    return absolute.takeIf { '.' in address.host && address.rawUserInfo == null }
}

internal fun isWebLink(value: String): Boolean = webAddress(value) != null

private fun webAddress(value: String): URI? {
    val uri = runCatching { URI(value) }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", ignoreCase = true) && !uri.scheme.equals("http", ignoreCase = true)) {
        return null
    }
    val authority = uri.rawAuthority ?: return null
    // URI validates ASCII servers. Convert international domain names for validation,
    // while preserving the link as entered in the QR payload.
    val server = if (uri.host != null) uri else validateInternationalHost(uri.scheme, authority)
    return server?.takeIf { it.host != null && it.port in -1..65535 }
}

private fun validateInternationalHost(scheme: String, authority: String): URI? {
    val hostAndPort = authority.substringAfterLast('@')
    val host = hostAndPort.substringBefore(':')
    if (host.none { it.code > 127 }) return null

    return runCatching {
        val ascii = IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES)
        val credentials = authority.removeSuffix(hostAndPort)
        val port = hostAndPort.removePrefix(host)
        URI("$scheme://$credentials$ascii$port").parseServerAuthority()
    }.getOrNull()
}

internal fun encodeQr(value: String): Bitmap {
    val matrix = QRCodeWriter().encode(
        value,
        BarcodeFormat.QR_CODE,
        QrImageSize,
        QrImageSize,
        mapOf(
            EncodeHintType.CHARACTER_SET to Charsets.UTF_8.name(),
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 4,
        ),
    )
    val pixels = IntArray(matrix.width * matrix.height)
    for (y in 0 until matrix.height) {
        for (x in 0 until matrix.width) {
            pixels[y * matrix.width + x] = if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
    }
    return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
}

internal fun makeImageShareIntent(context: Context, image: Bitmap): Intent {
    val directory = File(context.cacheDir, "qr-share")
    if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot prepare QR share directory")
    val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
    directory.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }

    val file = File.createTempFile("zipp-", ".png", directory)
    try {
        file.outputStream().use {
            if (!image.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException("Cannot write QR image")
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.qrfiles", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, "QR code", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } catch (error: Exception) {
        file.delete()
        throw error
    }
}

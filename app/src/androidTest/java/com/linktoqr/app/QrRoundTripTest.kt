package com.linktoqr.app

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.core.content.IntentCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QrRoundTripTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun exportedPngDecodesToOriginalLink() = runBlocking {
        val url = "https://example.com/a%20b?first=1&second=A%2BB#details"
        val bitmap = encodeQr(url)
        val uri = shareUri(bitmap)
        val png = context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) }
        assertNotNull(png)
        val pixels = IntArray(png.width * png.height)
        png.getPixels(pixels, 0, png.width, 0, 0, png.width, png.height)
        assertEquals(Color.WHITE, png.getPixel(0, 0))
        val source = RGBLuminanceSource(png.width, png.height, pixels)
        assertEquals(url, QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text)
        assertEquals(url, decodePhoto(context, uri)?.text)
    }

    @Test
    fun galleryDecoderReadsTextAndReportsNoMatchForBlankPhoto() = runBlocking {
        val note = "QR for the gallery · café"
        assertEquals(note, decodePhoto(context, shareUri(encodeQr(note)))?.text)
        val blank = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        assertNull(decodePhoto(context, shareUri(blank)))
        assertEquals(note, decodePhoto(context, shareUri(encodeQr(note)))?.text)
    }

    private fun shareUri(bitmap: Bitmap): Uri {
        val intent = makeImageShareIntent(context, bitmap)
        assertEquals("image/png", intent.type)
        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION, intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return requireNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
    }
}

package io.github.kamrul3288.networkinspector

import io.github.kamrul3288.networkinspector.capture.BodyCapture
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyCaptureTest {

    @Test
    fun `captures a json request body as text`() {
        val body = """{"a":"ভাড়া"}""".toRequestBody("application/json; charset=utf-8".toMediaType())
        val captured = BodyCapture.request(body, maxBytes = 1024)!!
        assertEquals("""{"a":"ভাড়া"}""", captured.text)
        assertFalse(captured.truncated)
    }

    @Test
    fun `truncates text over the limit`() {
        val body = "x".repeat(100).toRequestBody("text/plain".toMediaType())
        val captured = BodyCapture.request(body, maxBytes = 10)!!
        assertEquals("x".repeat(10), captured.text)
        assertEquals(100L, captured.size)
        assertTrue(captured.truncated)
    }

    @Test
    fun `does not read image uploads`() {
        val body = ByteArray(2048).toRequestBody("image/jpeg".toMediaType())
        val captured = BodyCapture.request(body, maxBytes = 1024)!!
        assertNull(captured.text)
        assertEquals("[binary body · image/jpeg · 2.0 KB — not captured]", captured.note)
    }

    @Test
    fun `detects binary content without a content type`() {
        val buffer = Buffer().write(byteArrayOf(0x00, 0x01, 0x02, 0x7F))
        assertFalse(BodyCapture.isProbablyUtf8(buffer))
        assertTrue(BodyCapture.isProbablyUtf8(Buffer().writeUtf8("plain text")))
    }
}

package io.github.kamrul3288.networkinspector.capture

import okhttp3.MediaType
import okhttp3.RequestBody
import okhttp3.Response
import okio.Buffer
import java.io.EOFException
import java.nio.charset.Charset

/** A body as stored: [text] when it is readable text, otherwise a short [note] describing it. */
internal data class CapturedBody(
    val text: String? = null,
    val note: String? = null,
    /** Full size in bytes, -1 when unknown. */
    val size: Long = 0,
    val truncated: Boolean = false,
)

internal object BodyCapture {

    fun request(body: RequestBody?, maxBytes: Long): CapturedBody? {
        if (body == null) return null
        val contentType = body.contentType()
        val size = runCatching { body.contentLength() }.getOrDefault(-1L)
        if (body.isDuplex() || body.isOneShot()) return CapturedBody(note = describe("one-shot body", contentType, size), size = size)
        if (!isTextual(contentType)) return CapturedBody(note = describe("binary body", contentType, size), size = size)

        val buffer = Buffer()
        body.writeTo(buffer)
        return fromBuffer(buffer, totalSize = buffer.size, contentType = contentType, maxBytes = maxBytes)
    }

    /** Reads without consuming: Retrofit still gets the full body afterwards. */
    fun response(response: Response, maxBytes: Long): CapturedBody {
        // Nullable on OkHttp 4, never null on OkHttp 5: handle both.
        val body = response.body ?: return CapturedBody(text = "", size = 0)
        val contentType = body.contentType()
        val declaredSize = body.contentLength()
        if (!isTextual(contentType)) return CapturedBody(note = describe("binary body", contentType, declaredSize), size = declaredSize)

        val peeked = response.peekBody(maxBytes)
        val buffer = Buffer().apply { writeAll(peeked.source()) }
        val truncated = when {
            declaredSize >= 0 -> declaredSize > buffer.size
            else -> buffer.size >= maxBytes
        }
        val total = if (declaredSize >= 0) declaredSize else if (truncated) -1 else buffer.size
        return fromBuffer(buffer, totalSize = total, contentType = contentType, maxBytes = maxBytes, knownTruncated = truncated)
    }

    internal fun fromBuffer(
        buffer: Buffer,
        totalSize: Long,
        contentType: MediaType?,
        maxBytes: Long,
        knownTruncated: Boolean = false,
    ): CapturedBody {
        if (buffer.size == 0L) return CapturedBody(text = "", size = 0)
        if (!isProbablyUtf8(buffer)) return CapturedBody(note = describe("binary body", contentType, totalSize), size = totalSize)
        val charset: Charset = contentType?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
        val keep = minOf(buffer.size, maxBytes)
        val text = buffer.readString(keep, charset)
        return CapturedBody(text = text, size = totalSize, truncated = knownTruncated || totalSize > keep)
    }

    internal fun isTextual(contentType: MediaType?): Boolean {
        if (contentType == null) return true // decided by isProbablyUtf8 once read
        if (contentType.type == "text") return true
        val subtype = contentType.subtype.lowercase()
        return listOf("json", "xml", "x-www-form-urlencoded", "javascript", "graphql", "html", "plain")
            .any { subtype.contains(it) }
    }

    /** Same heuristic as OkHttp's logging interceptor: the first code points contain no control characters. */
    internal fun isProbablyUtf8(buffer: Buffer): Boolean = try {
        val prefix = Buffer()
        buffer.copyTo(prefix, 0, minOf(buffer.size, 64))
        var probablyText = true
        for (i in 0 until 16) {
            if (prefix.exhausted()) break
            val codePoint = prefix.readUtf8CodePoint()
            if (Character.isISOControl(codePoint) && !Character.isWhitespace(codePoint)) {
                probablyText = false
                break
            }
        }
        probablyText
    } catch (_: EOFException) {
        false
    }

    private fun describe(kind: String, contentType: MediaType?, size: Long): String {
        val type = contentType?.let { "${it.type}/${it.subtype}" } ?: "unknown type"
        val sizeText = if (size >= 0) Formatting.bytes(size) else "unknown size"
        return "[$kind · $type · $sizeText — not captured]"
    }
}

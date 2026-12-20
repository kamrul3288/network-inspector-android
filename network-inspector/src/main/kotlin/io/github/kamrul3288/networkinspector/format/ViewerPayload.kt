package io.github.kamrul3288.networkinspector.format

import io.github.kamrul3288.networkinspector.capture.Formatting
import io.github.kamrul3288.networkinspector.data.HttpTransaction

/**
 * Data for assets/network_inspector/viewer.html, which renders the detail screen (cards + JSON tree).
 * The page is loaded with this payload inlined into a <script>, so every string is escaped for that
 * context (see [jsString]) — a body containing "</script>" or U+2028 cannot break out of it.
 */
internal object ViewerPayload {

    private const val PLACEHOLDER = "/*__DATA__*/"

    fun html(template: String, transaction: HttpTransaction, tab: String): String =
        template.replace(PLACEHOLDER, "window.NI_DATA = ${build(transaction, tab)};")

    /** JavaScript that re-renders an already loaded page with the call's new state. */
    fun update(transaction: HttpTransaction): String = "NI.update(${build(transaction, "overview")})"

    fun build(t: HttpTransaction, tab: String): String = obj(
        "tab" to jsString(tab),
        "method" to jsString(t.method),
        "url" to jsString(t.url),
        "host" to jsString(t.host),
        "path" to jsString(t.path),
        "screen" to jsString(t.screen),
        "time" to jsString(TransactionText.timestamp(t.requestTime)),
        "duration" to jsString(t.durationMs?.let { Formatting.duration(it) }),
        "code" to (t.responseCode?.toString() ?: "null"),
        "message" to jsString(t.responseMessage?.takeIf { it.isNotBlank() }),
        "error" to jsString(t.error),
        "prior" to (t.priorResponseCode?.toString() ?: "null"),
        "protocol" to jsString(t.protocol),
        "pending" to t.isPending.toString(),
        "request" to obj(
            "headers" to headers(t.requestHeaders),
            "body" to body(t.requestBody, t.requestBodyNote, t.requestContentType, t.requestBodySize, t.requestBodyTruncated),
        ),
        "response" to obj(
            "headers" to headers(t.responseHeaders),
            "body" to body(t.responseBody, t.responseBodyNote, t.responseContentType, t.responseBodySize, t.responseBodyTruncated),
        ),
    )

    private fun headers(text: String?): String =
        HeaderCodec.decode(text).joinToString(",", "[", "]") { (name, value) -> "[${jsString(name)},${jsString(value)}]" }

    private fun body(text: String?, note: String?, contentType: String?, size: Long?, truncated: Boolean): String = obj(
        "text" to jsString(text),
        "note" to jsString(note),
        "contentType" to jsString(contentType),
        "size" to jsString(size?.takeIf { it > 0 }?.let { Formatting.bytes(it) }),
        "truncated" to truncated.toString(),
    )

    private fun obj(vararg fields: Pair<String, String>): String =
        fields.joinToString(",", "{", "}") { (key, value) -> "${jsString(key)}:$value" }

    /** A JSON string literal that is also safe inside an HTML <script> element. */
    internal fun jsString(value: String?): String {
        if (value == null) return "null"
        val out = StringBuilder(value.length + 2).append('"')
        for (c in value) {
            when (c) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                '<', '>', '&', '\u2028', '\u2029' -> out.append(String.format("\\u%04x", c.code))
                else -> if (c < ' ') out.append(String.format("\\u%04x", c.code)) else out.append(c)
            }
        }
        return out.append('"').toString()
    }
}

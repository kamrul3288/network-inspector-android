package io.github.kamrul3288.networkinspector.format

import io.github.kamrul3288.networkinspector.data.HttpTransaction

/** Builds a cURL command that replays the request (as finally sent, after any token refresh). */
internal object CurlBuilder {

    fun build(transaction: HttpTransaction, redactor: Redactor? = null): String {
        val lines = mutableListOf("curl -X ${transaction.method} ${quote(redactor?.url(transaction.url) ?: transaction.url)}")

        var headers = HeaderCodec.decode(transaction.requestHeaders)
        if (redactor != null) headers = redactor.headers(headers)
        headers.forEach { (name, value) -> lines += "-H ${quote("$name: $value")}" }

        val contentType = transaction.requestContentType
        if (contentType != null && headers.none { it.first.equals("Content-Type", ignoreCase = true) }) {
            lines += "-H ${quote("Content-Type: $contentType")}"
        }

        val body = transaction.requestBody
        when {
            transaction.requestBodyNote != null -> lines += "# ${transaction.requestBodyNote}"
            !body.isNullOrEmpty() -> {
                lines += "--data-raw ${quote(redactor?.body(body) ?: body)}"
                if (transaction.requestBodyTruncated) lines += "# body truncated — replay will not match"
            }
        }
        return lines.joinToString(" \\\n  ")
    }

    /** POSIX shell single quotes: ' becomes '\'' */
    internal fun quote(value: String): String = "'" + value.replace("'", "'\\''") + "'"
}

package io.github.kamrul3288.networkinspector.format

import io.github.kamrul3288.networkinspector.capture.Formatting
import io.github.kamrul3288.networkinspector.data.HttpTransaction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Text for the detail tabs and for Share. */
internal object TransactionText {

    fun status(t: HttpTransaction): String = when {
        t.error != null -> "FAILED"
        t.responseCode == null -> "In flight…"
        else -> listOfNotNull(t.responseCode.toString(), t.responseMessage?.takeIf { it.isNotBlank() }).joinToString(" ")
    }

    /** "GET …/get-profile": the end of the path says which call this is. The full URL is in Overview. */
    fun title(t: HttpTransaction): String {
        val segments = t.path.substringBefore('?').split('/').filter { it.isNotEmpty() }
        return if (segments.size < 2) "${t.method} ${t.path.substringBefore('?')}" else "${t.method} …/${segments.last()}"
    }

    fun shareSubject(t: HttpTransaction, redactor: Redactor): String = "${t.method} ${redactor.url(t.path)} — ${status(t)}"

    fun overview(t: HttpTransaction, redactor: Redactor? = null): String = buildString {
        row("URL", redactor?.url(t.url) ?: t.url)
        row("Method", t.method)
        row("Status", status(t))
        t.priorResponseCode?.let { row("Follow-up", "after a $it (e.g. token refreshed and retried)") }
        t.error?.let { row("Error", it) }
        t.protocol?.let { row("Protocol", it) }
        row("Screen", t.screen ?: "—")
        row("Time", timestamp(t.requestTime))
        row("Duration", Formatting.duration(t.durationMs))
        row("Request", bodySize(t.requestBodySize, t.requestBodyTruncated))
        t.responseBodySize?.let { row("Response", bodySize(it, t.responseBodyTruncated)) }
    }.trimEnd()

    fun request(t: HttpTransaction, redactor: Redactor? = null): String =
        section(t.requestHeaders, t.requestBody, t.requestBodyNote, t.requestBodyTruncated, redactor)

    fun response(t: HttpTransaction, redactor: Redactor? = null): String =
        if (t.isPending) "In flight…"
        else if (t.responseCode == null) "No response — ${t.error}"
        else section(t.responseHeaders, t.responseBody, t.responseBodyNote, t.responseBodyTruncated, redactor)

    /** Plain-text report for Slack/Jira. Credentials are always redacted here. */
    fun shareReport(t: HttpTransaction, redactor: Redactor): String = buildString {
        appendLine("${t.method} ${redactor.url(t.url)}")
        appendLine(overview(t, redactor))
        appendLine()
        appendLine("──── REQUEST ────")
        appendLine(request(t, redactor))
        appendLine()
        appendLine("──── RESPONSE ────")
        appendLine(response(t, redactor))
    }.trimEnd()

    private fun section(headersText: String?, body: String?, note: String?, truncated: Boolean, redactor: Redactor?): String = buildString {
        var headers = HeaderCodec.decode(headersText)
        if (redactor != null) headers = redactor.headers(headers)
        if (headers.isEmpty()) appendLine("(no headers)") else headers.forEach { (n, v) -> appendLine("$n: $v") }
        appendLine()
        when {
            note != null -> appendLine(note)
            body.isNullOrEmpty() -> appendLine("(empty body)")
            else -> {
                val shown = redactor?.body(body) ?: body
                appendLine(JsonPretty.format(shown))
                if (truncated) appendLine("\n… truncated")
            }
        }
    }.trimEnd()

    private fun StringBuilder.row(label: String, value: String) {
        append(label.padEnd(11)).append(value).append('\n')
    }

    private fun bodySize(size: Long, truncated: Boolean) = Formatting.bytes(size) + if (truncated) " (truncated)" else ""

    fun timestamp(millis: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(millis))

    fun time(millis: Long): String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(millis))
}

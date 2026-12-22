package io.github.kamrul3288.networkinspector.format

import io.github.kamrul3288.networkinspector.InspectorConfig

/**
 * Hides credentials in what leaves the device (Share, redacted cURL). The screens always show everything.
 *
 * A header is masked when its name is in [headers] or contains one of [words]. JSON fields, form fields and URL
 * query parameters are masked when their name contains one of [words] ("token" covers accessToken and
 * X-Auth-Token). Everything is case-insensitive.
 */
internal class Redactor(headers: Set<String>, words: Set<String>) {

    private val headers = headers.map { it.lowercase() }.toSet()
    private val words = words.map { it.lowercase() }
    private val jsonField: Regex?
    private val escapedJsonField: Regex?
    private val formField: Regex?

    init {
        if (words.isEmpty()) {
            jsonField = null
            escapedJsonField = null
            formField = null
        } else {
            val name = "[^\"\\\\&=?#]*(?:${words.joinToString("|") { Regex.escape(it) }})[^\"\\\\&=?#]*"
            // Possessive quantifiers: a value of any length must not overflow the stack. A stored body can be cut
            // off inside a value, so a string may also end at the end of the text.
            val string = "\"[^\"\\\\]*+(?:\\\\.[^\"\\\\]*+)*+(?:\"|\\\\?$)"
            val number = "-?[0-9][0-9.eE+-]*+"
            val flatArray = "\\[[^\\[\\]{}]*+(?:]|$)"
            jsonField = Regex("(\"(?i:$name)\"\\s*:\\s*)(?:$string|$number|$flatArray)")
            // JSON sent as a string inside JSON: {"log":"{\"token\":\"…\"}"}
            escapedJsonField = Regex("(\\\\+\"(?i:$name)\\\\+\"\\s*:\\s*)(?:\\\\+\"[^\"\\\\]*+(?:\\\\+\"|\\\\*$)|$number)")
            formField = Regex("(^|&)((?i:$name))=[^&#]*")
        }
    }

    fun isSensitiveHeader(name: String): Boolean =
        name.lowercase().let { lower -> lower in headers || words.any { it in lower } }

    fun headers(headers: List<Pair<String, String>>): List<Pair<String, String>> =
        headers.map { (name, value) -> name to if (isSensitiveHeader(name)) MASK else url(value) }

    fun body(body: String?): String? {
        if (body.isNullOrEmpty()) return body
        val trimmed = body.trimStart()
        return if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val masked = jsonField?.replace(body) { "${it.groupValues[1]}\"$MASK\"" } ?: body
            escapedJsonField?.replace(masked) { "${it.groupValues[1]}\\\"$MASK\\\"" } ?: masked
        } else {
            form(body)
        }
    }

    /** Masks query parameters (and any user:password@) of a URL or path; text without them is unchanged. */
    fun url(url: String): String {
        val start = url.indexOf('?')
        val address = if (start < 0) url else url.substring(0, start)
        val masked = if (words.isEmpty()) address else USER_INFO.replace(address) { "${it.groupValues[1]}$MASK@" }
        return if (start < 0) masked else masked + "?" + form(url.substring(start + 1))
    }

    private fun form(text: String): String =
        formField?.replace(text) { "${it.groupValues[1]}${it.groupValues[2]}=$MASK" } ?: text

    companion object {
        const val MASK = "<redacted>"
        private val USER_INFO = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*://)[^/@]*@")

        fun from(config: InspectorConfig) =
            Redactor(config.redactedHeaders, config.redactedKeys)
    }
}

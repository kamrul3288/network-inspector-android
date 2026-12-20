package io.github.kamrul3288.networkinspector.format

import io.github.kamrul3288.networkinspector.InspectorConfig

/**
 * Hides credentials in what leaves the device (Share, redacted cURL). The screens always show everything.
 * Headers are matched by name, case-insensitively. Body fields — JSON string values and form fields — are
 * matched when their name contains one of [bodyKeys], case-insensitively (e.g. "token" covers accessToken).
 */
internal class Redactor(headers: Set<String>, bodyKeys: Set<String>) {

    private val headers = headers.map { it.lowercase() }.toSet()
    private val jsonString: Regex?
    private val formField: Regex?

    init {
        if (bodyKeys.isEmpty()) {
            jsonString = null
            formField = null
        } else {
            val name = "[^\"&=]*(?:${bodyKeys.joinToString("|") { Regex.escape(it) }})[^\"&=]*"
            jsonString = Regex("(\"(?i:$name)\"\\s*:\\s*)\"(?:[^\"\\\\]|\\\\.)*\"")
            formField = Regex("(^|&)((?i:$name))=[^&]*")
        }
    }

    fun isSensitiveHeader(name: String): Boolean = name.lowercase() in headers

    fun headers(headers: List<Pair<String, String>>): List<Pair<String, String>> =
        headers.map { (name, value) -> name to if (isSensitiveHeader(name)) MASK else value }

    fun body(body: String?): String? {
        if (body.isNullOrEmpty()) return body
        val trimmed = body.trimStart()
        return if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            jsonString?.replace(body) { "${it.groupValues[1]}\"$MASK\"" } ?: body
        } else {
            formField?.replace(body) { "${it.groupValues[1]}${it.groupValues[2]}=$MASK" } ?: body
        }
    }

    companion object {
        const val MASK = "<redacted>"

        fun from(config: InspectorConfig) =
            Redactor(config.redactedHeaders, config.redactedBodyKeys)
    }
}

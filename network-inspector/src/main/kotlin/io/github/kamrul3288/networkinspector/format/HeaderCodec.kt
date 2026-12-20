package io.github.kamrul3288.networkinspector.format

import okhttp3.Headers

/** Headers are stored as "Name: value" lines, in the order OkHttp holds them. */
internal object HeaderCodec {

    fun encode(headers: Headers): String = encode(headers.toList())

    fun encode(headers: List<Pair<String, String>>): String =
        headers.joinToString("\n") { (name, value) -> "$name: $value" }

    fun decode(text: String?): List<Pair<String, String>> =
        text.orEmpty().lineSequence()
            .filter { it.isNotBlank() }
            .map { line ->
                val colon = line.indexOf(':')
                if (colon < 0) line to "" else line.substring(0, colon).trim() to line.substring(colon + 1).trim()
            }
            .toList()
}

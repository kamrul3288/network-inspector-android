package io.github.kamrul3288.networkinspector.format

/**
 * Indents JSON text without parsing it into objects (keeps key order, number formatting and Bangla text
 * exactly as the server sent them). Anything that does not start with { or [ is returned unchanged.
 */
internal object JsonPretty {

    fun format(text: String?, indent: String = "  "): String? {
        if (text == null) return null
        val trimmed = text.trim()
        if (!(trimmed.startsWith("{") || trimmed.startsWith("["))) return text

        val out = StringBuilder(trimmed.length + trimmed.length / 4)
        var depth = 0
        var inString = false
        var escaped = false
        var i = 0
        while (i < trimmed.length) {
            val c = trimmed[i]
            if (inString) {
                out.append(c)
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                i++
                continue
            }
            when (c) {
                '"' -> {
                    inString = true
                    out.append(c)
                }
                '{', '[' -> {
                    val close = if (c == '{') '}' else ']'
                    val next = nextNonWhitespace(trimmed, i + 1)
                    if (next < trimmed.length && trimmed[next] == close) {
                        out.append(c).append(close)
                        i = next
                    } else {
                        depth++
                        out.append(c).append('\n')
                        repeat(depth) { out.append(indent) }
                    }
                }
                '}', ']' -> {
                    depth = maxOf(0, depth - 1)
                    out.append('\n')
                    repeat(depth) { out.append(indent) }
                    out.append(c)
                }
                ',' -> {
                    out.append(c).append('\n')
                    repeat(depth) { out.append(indent) }
                }
                ':' -> out.append(": ")
                ' ', '\n', '\r', '\t' -> Unit
                else -> out.append(c)
            }
            i++
        }
        return out.toString()
    }

    private fun nextNonWhitespace(text: String, from: Int): Int {
        var j = from
        while (j < text.length && text[j].isWhitespace()) j++
        return j
    }
}

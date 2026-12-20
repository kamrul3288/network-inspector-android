package io.github.kamrul3288.networkinspector.capture

import java.util.Locale

internal object Formatting {
    fun bytes(size: Long): String = when {
        size < 0 -> "?"
        size < 1024 -> "$size B"
        size < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", size / 1024.0)
        else -> String.format(Locale.US, "%.1f MB", size / (1024.0 * 1024.0))
    }

    fun duration(ms: Long?): String = when {
        ms == null -> "…"
        ms < 1000 -> "$ms ms"
        else -> String.format(Locale.US, "%.2f s", ms / 1000.0)
    }
}

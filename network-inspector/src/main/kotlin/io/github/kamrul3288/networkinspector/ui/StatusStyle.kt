package io.github.kamrul3288.networkinspector.ui

import io.github.kamrul3288.networkinspector.R

internal object StatusStyle {

    fun label(code: Int?, error: String?): String = when {
        error != null -> "ERR"
        code == null -> "…"
        else -> code.toString()
    }

    fun color(code: Int?, error: String?): Int = when {
        error != null -> R.color.ni_status_error
        code == null -> R.color.ni_status_pending
        code >= 500 -> R.color.ni_status_error
        code >= 400 -> R.color.ni_status_client_error
        code >= 300 -> R.color.ni_status_redirect
        else -> R.color.ni_status_success
    }
}

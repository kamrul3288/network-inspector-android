package io.github.kamrul3288.networkinspector.ui

import android.os.Build
import android.view.View
import android.view.WindowInsets

/**
 * Apps targeting SDK 35+ draw behind the system bars on Android 15+. Pad the root by the bar and cutout
 * insets so the toolbar and content never sit under them (a no-op where the system already does it).
 */
internal fun View.padForSystemBars() {
    setOnApplyWindowInsetsListener { view, insets ->
        if (Build.VERSION.SDK_INT >= 30) {
            val bars = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime(),
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        } else {
            @Suppress("DEPRECATION")
            view.setPadding(
                insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                insets.systemWindowInsetRight, insets.systemWindowInsetBottom,
            )
            @Suppress("DEPRECATION")
            insets.consumeSystemWindowInsets()
        }
    }
    requestApplyInsets()
}

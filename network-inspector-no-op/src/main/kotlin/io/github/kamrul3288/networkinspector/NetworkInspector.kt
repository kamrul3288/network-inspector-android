package io.github.kamrul3288.networkinspector

import android.content.Context
import okhttp3.Interceptor

/**
 * No-op twin of `network-inspector`: the same public API, records nothing, shows nothing, adds no
 * screens, permissions or providers. Use it in the builds you ship so the same code compiles everywhere:
 *
 * ```
 * debugImplementation("io.github.kamrul3288:network-inspector:<version>")
 * releaseImplementation("io.github.kamrul3288:network-inspector-no-op:<version>")
 * ```
 */
public object NetworkInspector {

    private val passThrough = Interceptor { chain -> chain.proceed(chain.request()) }

    /** Returns an interceptor that only passes each call on. */
    @JvmStatic
    @JvmOverloads
    @Suppress("UNUSED_PARAMETER")
    public fun interceptor(context: Context, config: InspectorConfig = InspectorConfig.DEFAULT): Interceptor = passThrough

    /** Does nothing. */
    @JvmStatic
    @Suppress("UNUSED_PARAMETER")
    public fun open(context: Context) {
    }
}

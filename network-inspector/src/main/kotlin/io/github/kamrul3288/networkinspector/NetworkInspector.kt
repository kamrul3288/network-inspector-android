package io.github.kamrul3288.networkinspector

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.util.Log
import io.github.kamrul3288.networkinspector.capture.InspectorInterceptor
import io.github.kamrul3288.networkinspector.data.TransactionStore
import io.github.kamrul3288.networkinspector.notification.InspectorNotifier
import io.github.kamrul3288.networkinspector.ui.TransactionListActivity
import okhttp3.Interceptor

/**
 * Records every call made through an OkHttpClient and shows it in the inspector's own screens.
 *
 * ```
 * OkHttpClient.Builder()
 *     .addInterceptor(authInterceptor)
 *     .addInterceptor(NetworkInspector.interceptor(context)) // last: sees the final headers
 *     .build()
 * ```
 *
 * Calls are kept in the inspector's own database, which is deleted on every cold start. The recorded data
 * includes auth headers and full bodies: depend on this artifact only from a debug/dev configuration and
 * use `network-inspector-no-op` (same API, does nothing) everywhere else.
 */
public object NetworkInspector {

    private const val TAG = "NetworkInspector"

    // Holds only the application context.
    @SuppressLint("StaticFieldLeak")
    @Volatile private var store: TransactionStore? = null
    @Volatile internal var config: InspectorConfig = InspectorConfig.DEFAULT
        private set

    /**
     * An application interceptor that records each call. Add it after the interceptors that set headers.
     * Creating an interceptor also applies [config] to the whole inspector (one inspector per process).
     */
    @JvmStatic
    @JvmOverloads
    public fun interceptor(context: Context, config: InspectorConfig = InspectorConfig.DEFAULT): Interceptor {
        val appContext = context.applicationContext
        this.config = config
        warnIfReleaseBuild(appContext)
        val store = store(appContext).also { it.maxTransactions = config.maxTransactions }
        return InspectorInterceptor(store, config)
    }

    /** Opens the inspector, e.g. from your own debug menu. It also opens from the launcher shortcut. */
    @JvmStatic
    public fun open(context: Context) {
        context.startActivity(launchIntent(context))
    }

    internal fun launchIntent(context: Context): Intent =
        Intent(context, TransactionListActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    internal fun store(context: Context): TransactionStore =
        store ?: synchronized(this) {
            store ?: TransactionStore(context.applicationContext).also {
                store = it
                InspectorNotifier(context.applicationContext, it).attach()
            }
        }

    @Volatile private var warned = false

    private fun warnIfReleaseBuild(context: Context) {
        if (warned) return
        warned = true
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) {
            Log.w(
                TAG,
                "network-inspector is recording in a non-debuggable build. It stores auth headers and bodies " +
                    "on the device — use network-inspector-no-op for builds you ship.",
            )
        }
    }
}

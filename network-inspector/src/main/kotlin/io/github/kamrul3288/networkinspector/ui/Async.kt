package io.github.kamrul3288.networkinspector.ui

import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

/** One background thread for every database read the screens do, and the main-thread handler. */
internal object Async {
    private val io = Executors.newSingleThreadExecutor { Thread(it, "network-inspector-ui").apply { isDaemon = true } }
    val main = Handler(Looper.getMainLooper())

    fun <T> load(work: () -> T, then: (T) -> Unit) {
        io.execute {
            val result = runCatching(work)
            main.post { result.onSuccess(then) }
        }
    }

    fun run(work: () -> Unit) {
        io.execute { runCatching(work) }
    }
}

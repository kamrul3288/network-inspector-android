package io.github.kamrul3288.networkinspector

import android.app.Activity
import android.app.Application
import android.os.Looper
import android.webkit.WebView
import android.widget.ListView
import android.widget.TextView
import android.widget.Toolbar
import io.github.kamrul3288.networkinspector.data.HttpTransaction
import io.github.kamrul3288.networkinspector.ui.TransactionDetailActivity
import io.github.kamrul3288.networkinspector.ui.TransactionListActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Opens the real screens on the oldest Android that Robolectric still runs and on versions where the APIs they use
 * changed. Android 6 (API 23) has to be checked on an emulator: the sample takes
 * `--es base http://10.0.2.2:<port>` to call a local server.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [25, 28, 30, 34])
class ScreensTest {

    private val context: Application = RuntimeEnvironment.getApplication()

    private fun record(path: String, code: Int) = NetworkInspector.store(context).insert(
        HttpTransaction(
            requestTime = 0, method = "GET", url = "https://api.test$path", host = "api.test", path = path,
            responseCode = code, responseMessage = "Status", responseBody = """{"ok":true}""",
        ),
    )

    /** The screens read on a background thread and post the result to the main thread. */
    private fun waitUntil(what: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 5_000_000_000
        while (!condition()) {
            assertTrue("timed out waiting for $what", System.nanoTime() < deadline)
            Thread.sleep(10)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `list shows the recorded calls and its menu`() {
        NetworkInspector.store(context).clear()
        record("/v1/ok", 200)
        record("/v1/missing", 404)

        val activity: Activity = Robolectric.buildActivity(TransactionListActivity::class.java).setup().get()
        val list = activity.findViewById<ListView>(R.id.ni_list)
        waitUntil("two rows") { list.adapter.count == 2 }

        assertEquals("2 calls · 1 failed", activity.findViewById<Toolbar>(R.id.ni_toolbar).subtitle.toString())
        val row = list.adapter.getView(0, null, list)
        assertEquals("404", row.findViewById<TextView>(R.id.ni_status).text.toString())
        assertEquals("GET /v1/missing", row.findViewById<TextView>(R.id.ni_title_line).text.toString())
        val menu = activity.findViewById<Toolbar>(R.id.ni_toolbar).menu
        assertTrue(menu.findItem(R.id.ni_action_search) != null && menu.findItem(R.id.ni_action_clear) != null)
    }

    @Test
    fun `detail loads the viewer with the call`() {
        val id = record("/v1/partner/profile?x=1", 200)
        val intent = TransactionDetailActivity.intent(context, id)

        val activity: Activity = Robolectric.buildActivity(TransactionDetailActivity::class.java, intent).setup().get()
        val web = shadowOf(activity.findViewById<WebView>(R.id.ni_web))
        waitUntil("the page") { web.lastLoadDataWithBaseURL != null }

        assertEquals("GET …/profile", activity.findViewById<Toolbar>(R.id.ni_toolbar).title.toString())
        assertTrue("window.NI_DATA = {" in web.lastLoadDataWithBaseURL.data)
    }
}

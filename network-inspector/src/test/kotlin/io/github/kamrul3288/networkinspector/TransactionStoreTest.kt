package io.github.kamrul3288.networkinspector

import android.app.Application
import io.github.kamrul3288.networkinspector.data.HttpTransaction
import io.github.kamrul3288.networkinspector.data.TransactionStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TransactionStoreTest {

    private val context: Application = RuntimeEnvironment.getApplication()
    private val stores = mutableListOf<TransactionStore>()

    private fun TransactionStore(context: Application) =
        io.github.kamrul3288.networkinspector.data.TransactionStore(context).also { stores += it }

    @After
    fun closeStores() = stores.forEach { it.close() }

    private fun call(path: String, code: Int? = 200, error: String? = null) = HttpTransaction(
        requestTime = 1_000,
        method = "GET",
        url = "https://api.example.com$path",
        host = "api.example.com",
        path = path,
        requestHeaders = "Accept: application/json",
        responseCode = code,
        error = error,
    )

    @Test
    fun `stores and reads back every field`() {
        val store = TransactionStore(context)
        val full = call("/a").copy(
            screen = "HomeFragment", requestContentType = "application/json", requestBody = "{\"q\":1}",
            requestBodySize = 7, requestBodyTruncated = true, responseMessage = "OK", protocol = "h2",
            responseHeaders = "Content-Type: application/json", responseContentType = "application/json",
            responseBody = "{\"ok\":true}", responseBodyNote = null, responseBodySize = 11,
            responseBodyTruncated = false, durationMs = 42, priorResponseCode = 401,
            requestBodyNote = "note",
        )
        val id = store.insert(full)
        assertEquals(full.copy(id = id), store.get(id))
        assertNull(store.get(id + 100))
    }

    @Test
    fun `summaries are newest first and failed calls are counted`() {
        val store = TransactionStore(context)
        store.insert(call("/ok"))
        store.insert(call("/missing", code = 404))
        store.insert(call("/offline", code = null, error = "java.net.UnknownHostException"))
        store.insert(call("/pending", code = null))

        assertEquals(listOf("/pending", "/offline", "/missing", "/ok"), store.summaries().map { it.path })
        assertEquals(listOf("/pending", "/offline"), store.summaries(limit = 2).map { it.path })
        assertEquals(4, store.count())
        assertEquals(2, store.failedCount())
    }

    @Test
    fun `a new process starts with an empty database`() {
        TransactionStore(context).insert(call("/before-restart"))
        // A fresh store is what the next cold start gets.
        assertEquals(0, TransactionStore(context).count())
    }

    @Test
    fun `old calls are trimmed to the configured maximum`() {
        val store = TransactionStore(context).apply { maxTransactions = 10 }
        repeat(25) { store.insert(call("/$it")) } // trimming runs every 25 inserts
        assertEquals(10, store.count())
        assertEquals("/24", store.summaries().first().path)
        assertEquals("/15", store.summaries().last().path)
    }

    @Test
    fun `listeners hear inserts updates and clears`() {
        val store = TransactionStore(context)
        var changes = 0
        val listener = { changes++; Unit }
        store.addListener(listener)
        val id = store.insert(call("/a"))
        store.update(call("/a").copy(id = id, responseCode = 500))
        store.clear()
        store.removeListener(listener)
        store.insert(call("/b"))
        assertEquals(3, changes)
        assertEquals(1, store.count())
    }
}

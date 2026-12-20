package io.github.kamrul3288.networkinspector

import android.app.Application
import io.github.kamrul3288.networkinspector.capture.InspectorInterceptor
import io.github.kamrul3288.networkinspector.data.HttpTransaction
import io.github.kamrul3288.networkinspector.data.TransactionStore
import io.github.kamrul3288.networkinspector.format.HeaderCodec
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import okio.GzipSink
import okio.buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Real HTTP calls through OkHttp (4.12 by default, 5.x with -PokhttpTestVersion) into MockWebServer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InspectorInterceptorTest {

    private val context: Application = RuntimeEnvironment.getApplication()
    private lateinit var server: MockWebServer
    private lateinit var store: TransactionStore

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        store = TransactionStore(context)
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
        store.close()
    }

    private fun client(
        config: InspectorConfig = InspectorConfig.DEFAULT,
        configure: OkHttpClient.Builder.() -> Unit = {},
    ) = OkHttpClient.Builder()
        .addInterceptor { it.proceed(it.request().newBuilder().header("Authorization", "Bearer old").build()) }
        .addInterceptor(InspectorInterceptor(store, config))
        .apply(configure)
        .build()

    private fun only(): HttpTransaction = store.summaries().single().let { store.get(it.id)!! }

    private fun headers(text: String?) = HeaderCodec.decode(text).toMap()

    @Test
    fun `records the request as sent and the full response`() {
        server.enqueue(MockResponse().setResponseCode(201).addHeader("X-Request-Id", "r-1").setBody("""{"id":7}"""))
        val body = """{"name":"ঢাকা"}""".toRequestBody("application/json; charset=utf-8".toMediaType())

        val response = client().newCall(Request.Builder().url(server.url("/trips?page=2")).post(body).build()).execute()
        assertEquals("""{"id":7}""", response.body!!.string())

        val t = only()
        assertEquals("POST", t.method)
        assertEquals("/trips?page=2", t.path)
        assertEquals(server.hostName, t.host)
        assertEquals("Bearer old", headers(t.requestHeaders)["Authorization"]) // set by an earlier interceptor
        assertEquals("""{"name":"ঢাকা"}""", t.requestBody)
        assertEquals("application/json; charset=utf-8", t.requestContentType)
        assertEquals(201, t.responseCode)
        assertEquals("r-1", headers(t.responseHeaders)["X-Request-Id"])
        assertEquals("""{"id":7}""", t.responseBody)
        assertNotNull(t.durationMs)
        assertNull(t.error)
    }

    @Test
    fun `gzip responses are stored decompressed`() {
        val gzipped = Buffer().also { sink -> GzipSink(sink).buffer().use { it.writeUtf8("""{"zipped":true}""") } }
        server.enqueue(MockResponse().addHeader("Content-Encoding", "gzip").addHeader("Content-Type", "application/json").setBody(gzipped))

        val response = client().newCall(Request.Builder().url(server.url("/z")).build()).execute()
        assertEquals("""{"zipped":true}""", response.body!!.string())
        assertEquals("""{"zipped":true}""", only().responseBody)
    }

    @Test
    fun `large bodies are truncated in the record but reach the app whole`() {
        val big = "x".repeat(5_000)
        server.enqueue(MockResponse().addHeader("Content-Type", "text/plain").setBody(big))
        val config = InspectorConfig.Builder().maxBodyBytes(1_000).build()

        val response = client(config).newCall(Request.Builder().url(server.url("/big")).build()).execute()
        assertEquals(big, response.body!!.string())

        val t = only()
        assertEquals(1_000, t.responseBody!!.length)
        assertTrue(t.responseBodyTruncated)
        assertEquals(5_000L, t.responseBodySize)
    }

    @Test
    fun `binary responses and multipart uploads are described, not stored`() {
        val png = Buffer().write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x00, 0x01))
        server.enqueue(MockResponse().addHeader("Content-Type", "image/png").setBody(png))
        val upload = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", "a.jpg", ByteArray(2048).toRequestBody("image/jpeg".toMediaType()))
            .build()

        val response = client().newCall(Request.Builder().url(server.url("/upload")).post(upload).build()).execute()
        assertEquals(6, response.body!!.bytes().size)

        val t = only()
        assertNull(t.requestBody)
        assertTrue(t.requestBodyNote!!.startsWith("[binary body · multipart/form-data"))
        assertNull(t.responseBody)
        assertTrue(t.responseBodyNote!!.startsWith("[binary body · image/png"))
    }

    @Test
    fun `a follow-up after 401 is recorded with the final request`() {
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setBody("ok"))
        val refresh = Authenticator { _, response ->
            response.request.newBuilder().header("Authorization", "Bearer new").build()
        }

        client { authenticator(refresh) }.newCall(Request.Builder().url(server.url("/me")).build()).execute().close()

        val t = only()
        assertEquals(200, t.responseCode)
        assertEquals(401, t.priorResponseCode)
        assertEquals("Bearer new", headers(t.requestHeaders)["Authorization"])
    }

    @Test
    fun `connection failures are recorded and still thrown`() {
        val url = server.url("/down")
        server.shutdown()

        try {
            client().newCall(Request.Builder().url(url).build()).execute()
            fail("expected an IOException")
        } catch (expected: IOException) {
            // the app sees the same failure
        }
        val t = only()
        assertNull(t.responseCode)
        assertTrue(t.error!!.isNotBlank())
        assertFalse(t.isPending)
    }

    @Test
    fun `timeouts are recorded as failures`() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))

        try {
            client { readTimeout(300, TimeUnit.MILLISECONDS) }
                .newCall(Request.Builder().url(server.url("/slow")).build()).execute()
            fail("expected a timeout")
        } catch (expected: IOException) {
            // SocketTimeoutException
        }
        assertTrue(only().error!!.contains("timeout", ignoreCase = true))
    }
}

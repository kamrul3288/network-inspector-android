package io.github.kamrul3288.networkinspector

import io.github.kamrul3288.networkinspector.data.HttpTransaction
import io.github.kamrul3288.networkinspector.format.CurlBuilder
import io.github.kamrul3288.networkinspector.format.Redactor
import io.github.kamrul3288.networkinspector.format.TransactionText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionTextTest {

    private val secret = "LEAK-ME"
    private val redactor = Redactor.from(InspectorConfig.DEFAULT)
    private val call = HttpTransaction(
        requestTime = 0,
        method = "POST",
        url = "https://api.test/v1/partner/profile?deviceToken=$secret&page=1",
        host = "api.test",
        path = "/v1/partner/profile?deviceToken=$secret&page=1",
        requestHeaders = "token: $secret\nAuthorization: Bearer $secret\nAccept: */*",
        requestBody = "password=$secret&phone=017",
        requestContentType = "application/x-www-form-urlencoded",
        responseCode = 200,
        responseHeaders = "Set-Cookie: sid=$secret",
        responseBody = """{"accessToken":"$secret","name":"ok"}""",
    )

    @Test
    fun `nothing shared contains a secret from any part of the call`() {
        val shared = listOf(
            TransactionText.shareReport(call, redactor),
            TransactionText.shareSubject(call, redactor),
            CurlBuilder.build(call, redactor),
        )
        shared.forEach { assertFalse(it, secret in it) }
        assertTrue("page=1" in shared[0] && "phone=017" in shared[0] && "\"ok\"" in shared[0])
        assertTrue("the plain cURL replays the call", secret in CurlBuilder.build(call))
    }

    @Test
    fun `title keeps the end of the path`() {
        assertEquals("POST …/profile", TransactionText.title(call))
        assertEquals("GET /health", TransactionText.title(call.copy(method = "GET", path = "/health?x=1")))
        assertEquals("GET /", TransactionText.title(call.copy(method = "GET", path = "/")))
    }
}

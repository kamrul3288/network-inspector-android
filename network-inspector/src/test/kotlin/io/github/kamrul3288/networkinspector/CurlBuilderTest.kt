package io.github.kamrul3288.networkinspector

import io.github.kamrul3288.networkinspector.data.HttpTransaction
import io.github.kamrul3288.networkinspector.format.CurlBuilder
import io.github.kamrul3288.networkinspector.format.Redactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurlBuilderTest {

    private val transaction = HttpTransaction(
        requestTime = 0,
        method = "POST",
        url = "https://api.example.com/v1/bid?x=1",
        host = "api.example.com",
        path = "/v1/bid?x=1",
        requestHeaders = "Accept: application/json\nAuthorization: Bearer abc",
        requestContentType = "application/json; charset=utf-8",
        requestBody = """{"note":"it's"}""",
    )

    @Test
    fun `builds a replayable command with escaped quotes`() {
        assertEquals(
            listOf(
                "curl -X POST 'https://api.example.com/v1/bid?x=1'",
                "-H 'Accept: application/json'",
                "-H 'Authorization: Bearer abc'",
                "-H 'Content-Type: application/json; charset=utf-8'",
                "--data-raw '{\"note\":\"it'\\''s\"}'",
            ).joinToString(" \\\n  "),
            CurlBuilder.build(transaction),
        )
    }

    @Test
    fun `redacted command hides the token`() {
        val curl = CurlBuilder.build(transaction, Redactor.from(InspectorConfig.DEFAULT))
        assertTrue("Bearer abc" !in curl)
        assertTrue("-H 'Authorization: <redacted>'" in curl)
    }

    @Test
    fun `body that was not captured becomes a comment`() {
        val multipart = transaction.copy(requestBody = null, requestBodyNote = "[binary body · multipart/form-data · 2.0 MB — not captured]")
        assertTrue(CurlBuilder.build(multipart).endsWith("# [binary body · multipart/form-data · 2.0 MB — not captured]"))
    }
}

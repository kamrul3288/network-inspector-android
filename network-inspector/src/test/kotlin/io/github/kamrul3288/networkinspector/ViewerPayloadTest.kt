package io.github.kamrul3288.networkinspector

import io.github.kamrul3288.networkinspector.data.HttpTransaction
import io.github.kamrul3288.networkinspector.format.ViewerPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerPayloadTest {

    @Test
    fun `escapes strings for a script element`() {
        assertEquals("\"a\\\"b\\\\c\\n\"", ViewerPayload.jsString("a\"b\\c\n"))
        assertEquals("\"\\u003c/script\\u003e\"", ViewerPayload.jsString("</script>"))
        assertEquals("\"\\u2028\\u0001\"", ViewerPayload.jsString("\u2028\u0001"))
        assertEquals("\"ভাড়া\"", ViewerPayload.jsString("ভাড়া"))
        assertEquals("null", ViewerPayload.jsString(null))
    }

    @Test
    fun `a hostile body cannot close the script`() {
        val t = HttpTransaction(
            requestTime = 0, method = "GET", url = "https://x.test/a", host = "x.test", path = "/a",
            responseCode = 200, responseBody = """{"html":"</script><script>alert(1)</script>"}""",
        )
        val html = ViewerPayload.html("<script>/*__DATA__*/</script>", t, "response")
        assertTrue(html.startsWith("<script>window.NI_DATA = {"))
        assertTrue(html.endsWith("};</script>"))
        assertFalse(html.removePrefix("<script>").removeSuffix("</script>").contains("<"))
    }
}

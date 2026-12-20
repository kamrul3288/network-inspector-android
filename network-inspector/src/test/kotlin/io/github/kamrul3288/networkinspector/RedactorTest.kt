package io.github.kamrul3288.networkinspector

import io.github.kamrul3288.networkinspector.format.Redactor
import org.junit.Assert.assertEquals
import org.junit.Test

class RedactorTest {

    private val redactor = Redactor.from(InspectorConfig.DEFAULT)

    @Test
    fun `masks credential headers only`() {
        val result = redactor.headers(listOf("Authorization" to "Bearer abc", "Accept" to "application/json"))
        assertEquals(listOf("Authorization" to Redactor.MASK, "Accept" to "application/json"), result)
    }

    @Test
    fun `masks token password and secret fields in json`() {
        val body = """{"phone":"017","password":"p\"w","data":{"accessToken":"a","refreshToken":"r"},"jatriToken":"s"}"""
        assertEquals(
            """{"phone":"017","password":"<redacted>","data":{"accessToken":"<redacted>","refreshToken":"<redacted>"},"jatriToken":"<redacted>"}""",
            redactor.body(body),
        )
    }

    @Test
    fun `masks token fields in form bodies`() {
        assertEquals("refreshToken=<redacted>&lang=bn", redactor.body("refreshToken=abc.def&lang=bn"))
    }

    @Test
    fun `header names match case-insensitively and custom rules add to the defaults`() {
        val custom = Redactor.from(InspectorConfig.Builder().redactHeaders("X-Session").redactBodyKeys("pin").build())
        assertEquals(
            listOf("authorization" to Redactor.MASK, "x-session" to Redactor.MASK),
            custom.headers(listOf("authorization" to "a", "x-session" to "b")),
        )
        assertEquals("pinCode=<redacted>&ok=1", custom.body("pinCode=1234&ok=1"))
    }

    @Test
    fun `cleared rules leave everything as is`() {
        val none = Redactor.from(InspectorConfig.Builder().clearRedactions().build())
        assertEquals(listOf("Authorization" to "Bearer a"), none.headers(listOf("Authorization" to "Bearer a")))
        assertEquals("{\"token\":\"t\"}", none.body("{\"token\":\"t\"}"))
    }
}

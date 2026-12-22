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
        val custom = Redactor.from(InspectorConfig.Builder().redactHeaders("X-Session").redactKeys("pin").build())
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

    @Test
    fun `masks headers whose name contains a secret word`() {
        val names = listOf("token", "jatriToken", "X-CSRF-Token", "client-secret", "apikey", "X-Goog-Api-Key")
        assertEquals(names.map { it to Redactor.MASK }, redactor.headers(names.map { it to "s3cr3t" }))
        assertEquals(listOf("ETag" to "abc", "Content-Type" to "a/b"), redactor.headers(listOf("ETag" to "abc", "Content-Type" to "a/b")))
    }

    @Test
    fun `masks query parameters and user info in urls`() {
        assertEquals("https://x.test/p?deviceToken=<redacted>&page=2#top", redactor.url("https://x.test/p?deviceToken=abc%3D&page=2#top"))
        assertEquals("https://<redacted>@x.test/p", redactor.url("https://me:pw@x.test/p"))
        assertEquals("https://x.test/token/list", redactor.url("https://x.test/token/list"))
        assertEquals(listOf("Location" to "/cb?access_token=<redacted>"), redactor.headers(listOf("Location" to "/cb?access_token=abc")))
    }

    @Test
    fun `masks numbers, flat arrays and values cut off by truncation`() {
        assertEquals("""{"secretPin":"<redacted>","n":12}""", redactor.body("""{"secretPin":-1234.5,"n":12}"""))
        assertEquals("""{"tokens":"<redacted>","ok":[1]}""", redactor.body("""{"tokens":["a","b"],"ok":[1]}"""))
        assertEquals("""{"a":1,"accessToken":"<redacted>"""" , redactor.body("""{"a":1,"accessToken":"eyJhbGciOi"""))
        assertEquals("""{"token":null,"tokenData":{"password":"<redacted>"}}""", redactor.body("""{"token":null,"tokenData":{"password":"x"}}"""))
    }

    @Test
    fun `a very long secret does not overflow the stack`() {
        val long = "a\\\"".repeat(100_000)
        assertEquals("""{"token":"<redacted>","z":1}""", redactor.body("{\"token\":\"$long\",\"z\":1}"))
    }

    @Test
    fun `masks json carried inside a string`() {
        assertEquals(
            """{"log":"{\"password\":\"<redacted>\",\"pinToken\": \"<redacted>\",\"ok\":\"yes\"}","n":1}""",
            redactor.body("""{"log":"{\"password\":\"hunter2\",\"pinToken\": 1234,\"ok\":\"yes\"}","n":1}"""),
        )
    }
}

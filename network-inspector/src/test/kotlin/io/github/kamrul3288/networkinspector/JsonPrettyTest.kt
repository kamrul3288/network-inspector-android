package io.github.kamrul3288.networkinspector

import io.github.kamrul3288.networkinspector.format.JsonPretty
import org.junit.Assert.assertEquals
import org.junit.Test

class JsonPrettyTest {

    @Test
    fun `indents objects and arrays and keeps key order`() {
        val pretty = JsonPretty.format("""{"b":1,"a":[true,null],"c":{}}""")
        assertEquals(
            """
            {
              "b": 1,
              "a": [
                true,
                null
              ],
              "c": {}
            }
            """.trimIndent(),
            pretty,
        )
    }

    @Test
    fun `leaves structural characters inside strings alone`() {
        val pretty = JsonPretty.format("""{"msg":"a, b: {c} [d] \"q\"","bn":"ভাড়া"}""")
        assertEquals(
            """
            {
              "msg": "a, b: {c} [d] \"q\"",
              "bn": "ভাড়া"
            }
            """.trimIndent(),
            pretty,
        )
    }

    @Test
    fun `returns non json unchanged`() {
        assertEquals("refreshToken=abc", JsonPretty.format("refreshToken=abc"))
        assertEquals(null, JsonPretty.format(null))
    }
}

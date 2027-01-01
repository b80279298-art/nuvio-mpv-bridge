package com.nuvio.mpvbridge.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeaderParserTest {

    @Test
    fun parsesNameValuePairsFromAioStreamsStyleArray() {
        val result = HeaderParser.fromArray(arrayOf("Authorization", "Bearer abc", "User-Agent", "MyPlayer/1.0"))
        assertEquals("Bearer abc", result["Authorization"])
        assertEquals("MyPlayer/1.0", result["User-Agent"])
    }

    @Test
    fun parsesColonSeparatedLines() {
        val result = HeaderParser.fromArray(arrayOf("Referer: https://example.com", "Cookie: a=1; b=2"))
        assertEquals("https://example.com", result["Referer"])
        assertEquals("a=1; b=2", result["Cookie"])
    }

    @Test
    fun parsesSingleMultilineString() {
        val result = HeaderParser.fromSingle("X-Token: abc\n\nX-Test: 1")
        assertEquals("abc", result["X-Token"])
        assertEquals("1", result["X-Test"])
    }

    @Test
    fun ignoresInvalidEntries() {
        val result = HeaderParser.fromArray(arrayOf("", ": vazio", "sem-dois-pontos"))
        assertTrue(result.isEmpty())
    }

    @Test
    fun oddArrayFallsBackToLines() {
        val result = HeaderParser.fromArray(arrayOf("Authorization", "Bearer abc", "X-Extra: sim"))
        assertEquals("sim", result["X-Extra"])
    }
}

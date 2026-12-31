package com.nuvio.mpvbridge

import com.nuvio.mpvbridge.network.StreamAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamAnalyzerTest {

    @Test
    fun httpUrlIsParsedCorrectly() {
        val url = "http://127.0.0.1:36879/stream/457d5faab254632a6e23831002e89a58cea8ef30468b4c248aa02a22c712c72f"
        val analysis = StreamAnalyzer(url).analyze()

        assertTrue(analysis.isSupported)
        assertEquals("http", analysis.protocol)
        assertEquals("127.0.0.1", analysis.host)
        assertEquals(36879, analysis.port)
        assertEquals("/stream/457d5faab254632a6e23831002e89a58cea8ef30468b4c248aa02a22c712c72f", analysis.path)
        assertTrue(analysis.isLocalAddress)
        assertEquals(url, analysis.originalUrl)
    }

    @Test
    fun httpsUrlDefaultsToPort443() {
        val analysis = StreamAnalyzer("https://example.com/video").analyze()

        assertTrue(analysis.isSupported)
        assertEquals("https", analysis.protocol)
        assertEquals("example.com", analysis.host)
        assertEquals(443, analysis.port)
        assertFalse(analysis.isLocalAddress)
    }

    @Test
    fun httpUrlDefaultsToPort80() {
        val analysis = StreamAnalyzer("http://example.com/live").analyze()

        assertTrue(analysis.isSupported)
        assertEquals(80, analysis.port)
    }

    @Test
    fun queryParametersArePreservedAndAuthDetected() {
        val analysis = StreamAnalyzer("http://10.0.0.5:8080/live/index.m3u8?token=abc123&quality=1080&expires=999").analyze()

        assertTrue(analysis.isSupported)
        assertEquals("abc123", analysis.parameters["token"])
        assertEquals("1080", analysis.parameters["quality"])
        assertEquals("999", analysis.parameters["expires"])
        assertTrue(analysis.authParameters.contains("token"))
        assertFalse(analysis.authParameters.contains("quality"))
        assertFalse(analysis.isLocalAddress)
    }

    @Test
    fun localhostIsTreatedAsLocalAddress() {
        val analysis = StreamAnalyzer("http://localhost:9000/stream/abc").analyze()

        assertTrue(analysis.isSupported)
        assertTrue(analysis.isLocalAddress)
        assertEquals(9000, analysis.port)
    }

    @Test
    fun invalidUrlIsRejected() {
        val analysis = StreamAnalyzer("isto não é uma url").analyze()

        assertFalse(analysis.isSupported)
        assertTrue(analysis.error != null)
    }

    @Test
    fun unsupportedSchemeIsRejected() {
        val analysis = StreamAnalyzer("ftp://example.com/file.mp4").analyze()

        assertFalse(analysis.isSupported)
        assertEquals("ftp", analysis.protocol)
    }

    @Test
    fun emptyUrlIsRejected() {
        val analysis = StreamAnalyzer("   ").analyze()

        assertFalse(analysis.isSupported)
    }

    @Test
    fun maskUrlHidesTokensAndLongPathSegmentsButKeepsHost() {
        val url = "http://127.0.0.1:36879/stream/457d5faab254632a6e23831002e89a58cea8ef30468b4c248aa02a22c712c72f?token=segredo123"
        val masked = StreamAnalyzer.maskUrl(url)

        assertTrue(masked.contains("http://127.0.0.1:36879"))
        assertFalse(masked.contains("segredo123"))
        assertFalse(masked.contains("457d5faab254632a6e23831002e89a58cea8ef30468b4c248aa02a22c712c72f"))
        assertTrue(masked.contains("token=***"))
    }
}

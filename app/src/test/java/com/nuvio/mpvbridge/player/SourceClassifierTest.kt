package com.nuvio.mpvbridge.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceClassifierTest {

    @Test
    fun classifiesDirectAndHls() {
        assertEquals(SourceKind.DIRECT, SourceClassifier.classify("https://cdn.example.com/movie.mkv?token=abc"))
        assertEquals(SourceKind.HLS, SourceClassifier.classify("https://cdn.example.com/live/master.m3u8?token=abc"))
        assertEquals(SourceKind.HLS, SourceClassifier.classify("https://cdn.example.com/live/CHANNELS.M3U8"))
    }

    @Test
    fun classifiesLocalP2pAsPlayable() {
        val kind = SourceClassifier.classify("http://127.0.0.1:41234/stream/abc")
        assertEquals(SourceKind.P2P_LOCAL, kind)
        assertTrue(kind.playableByMpv)
        assertEquals(SourceKind.P2P_LOCAL, SourceClassifier.classify("http://localhost:9000/video.mp4"))
    }

    @Test
    fun classifiesMagnetAsUnsupported() {
        val kind = SourceClassifier.classify("magnet:?xt=urn:btih:abcdef&dn=Movie")
        assertEquals(SourceKind.MAGNET, kind)
        assertFalse(kind.playableByMpv)
    }

    @Test
    fun classifiesTcpAndLocalContent() {
        assertEquals(SourceKind.STREAM, SourceClassifier.classify("tcp://10.0.0.5:5000"))
        assertEquals(SourceKind.LOCAL, SourceClassifier.classify("content://media/external/video/media/1"))
        assertEquals(SourceKind.LOCAL, SourceClassifier.classify("file:///sdcard/movie.mp4"))
    }

    @Test
    fun extractsSchemeHostAndPath() {
        assertEquals("https", SourceClassifier.schemeOf("https://example.com/video.m3u8"))
        assertEquals("example.com", SourceClassifier.hostOf("https://user@example.com:8443/video.mp4"))
        assertEquals("/video.mp4", SourceClassifier.pathOf("https://example.com/video.mp4?token=1"))
        assertEquals("", SourceClassifier.schemeOf("sem-esquema"))
    }
}

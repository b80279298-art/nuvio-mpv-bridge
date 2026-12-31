package com.nuvio.mpvbridge

import com.nuvio.mpvbridge.network.HttpRangeTester
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.net.ServerSocket

class HttpRangeTesterTest {

    private var server: HttpServer? = null

    private fun startServer(handler: (HttpExchange) -> Unit): Int {
        val s = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        s.createContext("/") { exchange ->
            try {
                handler(exchange)
            } finally {
                exchange.close()
            }
        }
        s.start()
        server = s
        return s.address.port
    }

    @After
    fun tearDown() {
        server?.stop(0)
        server = null
    }

    @Test
    fun serverWithRangeSupportIsDetectedViaHead() {
        val port = startServer { exchange ->
            if (exchange.requestMethod.equals("HEAD", ignoreCase = true)) {
                exchange.responseHeaders.add("Accept-Ranges", "bytes")
                exchange.sendResponseHeaders(200, -1)
            } else {
                exchange.responseHeaders.add("Accept-Ranges", "bytes")
                exchange.sendResponseHeaders(206, -1)
            }
        }

        val result = HttpRangeTester("http://127.0.0.1:$port/stream/abc").test()

        assertTrue(result.supportsRange)
        assertEquals("HEAD", result.method)
        assertEquals(200, result.statusCode)
    }

    @Test
    fun serverWithoutRangeSupportIsDetected() {
        val port = startServer { exchange ->
            exchange.sendResponseHeaders(200, -1)
        }

        val result = HttpRangeTester("http://127.0.0.1:$port/stream/abc").test()

        assertFalse(result.supportsRange)
        assertEquals("GET", result.method)
        assertEquals(200, result.statusCode)
    }

    @Test
    fun headFailureFallsBackToGetRange() {
        val port = startServer { exchange ->
            if (exchange.requestMethod.equals("HEAD", ignoreCase = true)) {
                exchange.sendResponseHeaders(405, -1)
            } else {
                if (exchange.requestHeaders.getFirst("Range") == "bytes=0-1023") {
                    exchange.responseHeaders.add("Content-Range", "bytes 0-1023/5000")
                    exchange.sendResponseHeaders(206, -1)
                } else {
                    exchange.sendResponseHeaders(400, -1)
                }
            }
        }

        val result = HttpRangeTester("http://127.0.0.1:$port/stream/abc").test()

        assertTrue(result.supportsRange)
        assertEquals("GET", result.method)
        assertEquals(206, result.statusCode)
    }

    @Test
    fun headWithPositiveResponseButNoAcceptRangesFallsBackToGet() {
        val port = startServer { exchange ->
            if (exchange.requestMethod.equals("HEAD", ignoreCase = true)) {
                exchange.sendResponseHeaders(200, -1)
            } else {
                exchange.sendResponseHeaders(206, -1)
            }
        }

        val result = HttpRangeTester("http://127.0.0.1:$port/stream/abc").test()

        assertTrue(result.supportsRange)
        assertEquals("GET", result.method)
    }

    @Test
    fun unavailableServerIsReportedWithoutClaimingSupport() {
        val socket = ServerSocket(0)
        val port = socket.localPort
        socket.close()

        val result = HttpRangeTester("http://127.0.0.1:$port/stream/abc").test()

        assertFalse(result.supportsRange)
        assertNotNull(result.error)
    }

    @Test
    fun invalidUrlIsNotTested() {
        val result = HttpRangeTester("ftp://example.com/video").test()

        assertFalse(result.supportsRange)
        assertFalse(result.tested)
        assertNotNull(result.error)
    }
}

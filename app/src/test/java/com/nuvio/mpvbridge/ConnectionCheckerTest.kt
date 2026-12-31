package com.nuvio.mpvbridge

import com.nuvio.mpvbridge.network.ConnectionChecker
import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.net.ServerSocket

class ConnectionCheckerTest {

    private var server: HttpServer? = null

    private fun startServer(handler: (com.sun.net.httpserver.HttpExchange) -> Unit): Int {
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

    private fun closedPort(): Int {
        val socket = ServerSocket(0)
        val port = socket.localPort
        socket.close()
        return port
    }

    @After
    fun tearDown() {
        server?.stop(0)
        server = null
    }

    @Test
    fun accessibleLocalServerReturnsSuccess() {
        val port = startServer { exchange -> exchange.sendResponseHeaders(200, -1) }
        val result = ConnectionChecker("http://127.0.0.1:$port/stream/abc", maxAttempts = 1).check()

        assertTrue(result.success)
        assertEquals(200, result.httpCode)
        assertEquals(1, result.attempts)
    }

    @Test
    fun refusedConnectionIsDistinguished() {
        val port = closedPort()
        val result = ConnectionChecker("http://127.0.0.1:$port/stream/abc", maxAttempts = 1).check()

        assertFalse(result.success)
        assertEquals("connection_refused", result.errorType)
    }

    @Test
    fun serverStoppedDuringPreparationIsReported() {
        val port = startServer { exchange -> exchange.sendResponseHeaders(200, -1) }
        server?.stop(0)
        server = null

        val result = ConnectionChecker("http://127.0.0.1:$port/stream/abc", maxAttempts = 1).check()

        assertFalse(result.success)
        assertEquals("connection_refused", result.errorType)
    }

    @Test
    fun httpErrorIsReportedWithCode() {
        val port = startServer { exchange -> exchange.sendResponseHeaders(503, -1) }
        val result = ConnectionChecker("http://127.0.0.1:$port/stream/abc", maxAttempts = 1).check()

        assertFalse(result.success)
        assertEquals("http_error", result.errorType)
        assertEquals(503, result.httpCode)
    }

    @Test
    fun timeoutIsDistinguished() {
        val port = startServer { exchange ->
            try {
                Thread.sleep(1500)
                exchange.sendResponseHeaders(200, -1)
            } catch (_: Exception) {
            }
        }
        val result = ConnectionChecker(
            "http://127.0.0.1:$port/stream/abc",
            connectTimeoutMs = 1000,
            readTimeoutMs = 250,
            maxAttempts = 1
        ).check()

        assertFalse(result.success)
        assertEquals("timeout", result.errorType)
    }

    @Test
    fun invalidUrlIsRejectedBeforeConnecting() {
        val result = ConnectionChecker("não-é-url", maxAttempts = 1).check()

        assertFalse(result.success)
        assertEquals("invalid_url", result.errorType)
        assertEquals(0, result.attempts)
    }

    @Test
    fun limitedRetriesArePerformed() {
        val port = closedPort()
        val result = ConnectionChecker(
            "http://127.0.0.1:$port/stream/abc",
            maxAttempts = 2,
            retryDelayMs = 10
        ).check()

        assertFalse(result.success)
        assertEquals(2, result.attempts)
    }
}

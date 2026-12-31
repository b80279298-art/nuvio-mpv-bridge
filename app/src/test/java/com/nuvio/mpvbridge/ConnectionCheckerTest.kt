package com.nuvio.mpvbridge

import com.nuvio.mpvbridge.network.ConnectionChecker
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket
import java.util.concurrent.TimeUnit

class ConnectionCheckerTest {

    private var server: MockWebServer? = null

    private fun startServer(dispatcher: Dispatcher): Int {
        val s = MockWebServer()
        s.dispatcher = dispatcher
        s.start()
        server = s
        return s.port
    }

    private fun closedPort(): Int {
        val socket = ServerSocket(0)
        val port = socket.localPort
        socket.close()
        return port
    }

    @After
    fun tearDown() {
        try {
            server?.shutdown()
        } catch (_: Exception) {
        }
        server = null
    }

    @Test
    fun accessibleLocalServerReturnsSuccess() {
        val port = startServer(object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse().setResponseCode(200)
        })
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
        val port = startServer(object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse().setResponseCode(200)
        })
        server?.shutdown()
        server = null

        val result = ConnectionChecker("http://127.0.0.1:$port/stream/abc", maxAttempts = 1).check()

        assertFalse(result.success)
        assertEquals("connection_refused", result.errorType)
    }

    @Test
    fun httpErrorIsReportedWithCode() {
        val port = startServer(object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse().setResponseCode(503)
        })
        val result = ConnectionChecker("http://127.0.0.1:$port/stream/abc", maxAttempts = 1).check()

        assertFalse(result.success)
        assertEquals("http_error", result.errorType)
        assertEquals(503, result.httpCode)
    }

    @Test
    fun timeoutIsDistinguished() {
        val port = startServer(object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) =
                MockResponse().setResponseCode(200).setHeadersDelay(2, TimeUnit.SECONDS)
        })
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

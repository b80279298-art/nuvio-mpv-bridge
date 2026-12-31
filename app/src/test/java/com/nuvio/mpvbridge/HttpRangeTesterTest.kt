package com.nuvio.mpvbridge

import com.nuvio.mpvbridge.network.HttpRangeTester
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket

class HttpRangeTesterTest {

    private var server: MockWebServer? = null

    private fun startServer(dispatcher: Dispatcher): Int {
        val s = MockWebServer()
        s.dispatcher = dispatcher
        s.start()
        server = s
        return s.port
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
    fun serverWithRangeSupportIsDetectedViaHead() {
        val port = startServer(object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (request.method.equals("HEAD", ignoreCase = true)) {
                    MockResponse().setResponseCode(200).setHeader("Accept-Ranges", "bytes")
                } else {
                    MockResponse().setResponseCode(206)
                }
        })

        val result = HttpRangeTester("http://127.0.0.1:$port/stream/abc").test()

        assertTrue(result.supportsRange)
        assertEquals("HEAD", result.method)
        assertEquals(200, result.statusCode)
    }

    @Test
    fun serverWithoutRangeSupportIsDetected() {
        val port = startServer(object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse().setResponseCode(200)
        })

        val result = HttpRangeTester("http://127.0.0.1:$port/stream/abc").test()

        assertFalse(result.supportsRange)
        assertEquals("GET", result.method)
        assertEquals(200, result.statusCode)
    }

    @Test
    fun headFailureFallsBackToGetRange() {
        val port = startServer(object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (request.method.equals("HEAD", ignoreCase = true)) {
                    MockResponse().setResponseCode(405)
                } else if (request.getHeader("Range") == "bytes=0-1023") {
                    MockResponse().setResponseCode(206).setHeader("Content-Range", "bytes 0-1023/5000")
                } else {
                    MockResponse().setResponseCode(400)
                }
        })

        val result = HttpRangeTester("http://127.0.0.1:$port/stream/abc").test()

        assertTrue(result.supportsRange)
        assertEquals("GET", result.method)
        assertEquals(206, result.statusCode)
    }

    @Test
    fun headWithoutAcceptRangesFallsBackToGet() {
        val port = startServer(object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (request.method.equals("HEAD", ignoreCase = true)) {
                    MockResponse().setResponseCode(200)
                } else {
                    MockResponse().setResponseCode(206)
                }
        })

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

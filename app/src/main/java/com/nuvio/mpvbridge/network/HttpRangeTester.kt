package com.nuvio.mpvbridge.network

import java.net.HttpURLConnection
import java.net.URL

data class RangeTestResult(
    val supportsRange: Boolean = false,
    val method: String? = null,
    val statusCode: Int? = null,
    val error: String? = null,
    val tested: Boolean = true
)

class HttpRangeTester(
    private val urlString: String,
    private val connectTimeoutMs: Int = 3000,
    private val readTimeoutMs: Int = 5000,
    private val rangeEnd: Int = 1023
) {

    fun test(): RangeTestResult {
        val analysis = StreamAnalyzer(urlString).analyze()
        if (!analysis.isSupported) {
            return RangeTestResult(
                supportsRange = false,
                error = analysis.error ?: "Endereço inválido",
                tested = false
            )
        }

        val head = try {
            probe("HEAD", null)
        } catch (_: Exception) {
            null
        }

        if (head != null && head.first in 200..299) {
            val acceptRanges = head.second
            if (acceptRanges != null && acceptRanges.contains("bytes", ignoreCase = true)) {
                return RangeTestResult(true, "HEAD", head.first)
            }
        }

        val get = try {
            probe("GET", "bytes=0-$rangeEnd")
        } catch (e: Exception) {
            return RangeTestResult(false, "GET", null, e.message ?: e.javaClass.simpleName)
        }

        val code = get.first
        return when {
            code == 206 -> RangeTestResult(true, "GET", code)
            code == 200 -> RangeTestResult(false, "GET", code, "Servidor ignorou o cabeçalho Range (HTTP 200)")
            code == 416 -> RangeTestResult(true, "GET", code, "Servidor reconhece Range, mas rejeitou o intervalo")
            code in 400..499 -> RangeTestResult(false, "GET", code, "HTTP $code")
            else -> RangeTestResult(false, "GET", code, "HTTP $code")
        }
    }

    private fun probe(method: String, range: String?): Pair<Int, String?> {
        var connection: HttpURLConnection? = null
        try {
            connection = URL(urlString).openConnection() as HttpURLConnection
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.requestMethod = method
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "Nuvio-MPV-Bridge/1.0")
            if (range != null) {
                connection.setRequestProperty("Range", range)
            }
            connection.connect()
            val code = connection.responseCode
            val acceptRanges = connection.getHeaderField("Accept-Ranges")
            return code to acceptRanges
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Exception) {
            }
        }
    }
}

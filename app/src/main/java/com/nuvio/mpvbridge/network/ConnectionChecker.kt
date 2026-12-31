package com.nuvio.mpvbridge.network

import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

data class ConnectionResult(
    val success: Boolean,
    val errorType: String? = null,
    val detail: String? = null,
    val httpCode: Int? = null,
    val attempts: Int = 0
)

class ConnectionChecker(
    private val urlString: String,
    private val connectTimeoutMs: Int = 3000,
    private val readTimeoutMs: Int = 5000,
    private val maxAttempts: Int = 2,
    private val retryDelayMs: Long = 400
) {

    fun check(): ConnectionResult {
        val analysis = StreamAnalyzer(urlString).analyze()
        if (!analysis.isSupported) {
            return ConnectionResult(
                success = false,
                errorType = "invalid_url",
                detail = analysis.error ?: "Endereço inválido",
                attempts = 0
            )
        }

        val attempts = maxAttempts.coerceAtLeast(1)
        var last = ConnectionResult(false, "unknown", "Sem tentativas", attempts = 0)

        for (attempt in 1..attempts) {
            last = tryOnce(attempt)
            if (last.success) return last
            if (last.errorType == "invalid_url") return last
            if (attempt < attempts && retryDelayMs > 0) {
                try {
                    Thread.sleep(retryDelayMs)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return last
                }
            }
        }
        return last
    }

    private fun tryOnce(attempt: Int): ConnectionResult {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.requestMethod = "GET"
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "Nuvio-MPV-Bridge/1.0")
            connection.setRequestProperty("Range", "bytes=0-0")
            connection.connect()

            val code = connection.responseCode
            when {
                code in 200..299 || code == 416 ->
                    ConnectionResult(true, null, "HTTP $code", code, attempt)
                code == 401 || code == 403 ->
                    ConnectionResult(false, "http_error", "HTTP $code (autenticação pode ser necessária)", code, attempt)
                else ->
                    ConnectionResult(false, "http_error", "HTTP $code", code, attempt)
            }
        } catch (e: MalformedURLException) {
            ConnectionResult(false, "invalid_url", e.message ?: "URL inválida", attempts = attempt)
        } catch (e: ConnectException) {
            ConnectionResult(false, "connection_refused", e.message ?: "Conexão recusada", attempts = attempt)
        } catch (e: SocketTimeoutException) {
            ConnectionResult(false, "timeout", e.message ?: "Tempo de conexão esgotado", attempts = attempt)
        } catch (e: UnknownHostException) {
            ConnectionResult(false, "unknown_host", e.message ?: "Host desconhecido", attempts = attempt)
        } catch (e: Exception) {
            ConnectionResult(false, "unknown", e.message ?: e.javaClass.simpleName, attempts = attempt)
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Exception) {
            }
        }
    }
}

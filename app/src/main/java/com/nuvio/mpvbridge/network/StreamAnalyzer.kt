package com.nuvio.mpvbridge.network

import java.net.URI
import java.net.URLDecoder

data class StreamAnalysis(
    val originalUrl: String,
    val isSupported: Boolean,
    val error: String? = null,
    val protocol: String = "",
    val host: String = "",
    val port: Int = -1,
    val path: String = "",
    val query: String? = null,
    val isLocalAddress: Boolean = false,
    val parameters: Map<String, String> = emptyMap(),
    val authParameters: Set<String> = emptySet()
)

class StreamAnalyzer(private val urlString: String) {

    fun analyze(): StreamAnalysis {
        val trimmed = urlString.trim()
        if (trimmed.isEmpty()) {
            return StreamAnalysis(trimmed, false, "Endereço vazio")
        }
        val uri: URI = try {
            URI(trimmed)
        } catch (e: Exception) {
            return StreamAnalysis(trimmed, false, "Endereço inválido: ${e.message}")
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme.isNullOrEmpty()) {
            return StreamAnalysis(trimmed, false, "Protocolo ausente ou endereço sem esquema")
        }
        if (scheme != "http" && scheme != "https") {
            return StreamAnalysis(
                originalUrl = trimmed,
                isSupported = false,
                error = "Protocolo não suportado: $scheme",
                protocol = scheme
            )
        }
        val rawHost = uri.host
        if (rawHost.isNullOrBlank()) {
            return StreamAnalysis(
                originalUrl = trimmed,
                isSupported = false,
                error = "Host ausente ou inválido",
                protocol = scheme
            )
        }
        val host = rawHost.lowercase()
        val port = when {
            uri.port > 0 -> uri.port
            scheme == "https" -> 443
            else -> 80
        }
        val isLocal = host == "127.0.0.1" || host == "localhost" || host == "::1" || host == "[::1]" || host == "0.0.0.0"
        val parameters = parseQuery(uri.rawQuery)
        val authKeys = parameters.keys.filter { key ->
            val k = key.lowercase()
            AUTH_HINTS.any { k.contains(it) }
        }.toSet()
        val path = uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/"

        return StreamAnalysis(
            originalUrl = trimmed,
            isSupported = true,
            error = null,
            protocol = scheme,
            host = host,
            port = port,
            path = path,
            query = uri.rawQuery,
            isLocalAddress = isLocal,
            parameters = parameters,
            authParameters = authKeys
        )
    }

    companion object {
        private val AUTH_HINTS = listOf(
            "token", "key", "auth", "pass", "sig", "secret", "session",
            "ticket", "expire", "policy", "signature", "credential"
        )

        fun parseQuery(query: String?): Map<String, String> {
            if (query.isNullOrEmpty()) return emptyMap()
            return query.split("&").mapNotNull { part ->
                if (part.isEmpty()) return@mapNotNull null
                val idx = part.indexOf('=')
                val rawKey = if (idx >= 0) part.substring(0, idx) else part
                val rawValue = if (idx >= 0) part.substring(idx + 1) else ""
                decode(rawKey) to decode(rawValue)
            }.toMap()
        }

        private fun decode(value: String): String = try {
            URLDecoder.decode(value, "UTF-8")
        } catch (e: Exception) {
            value
        }

        fun maskUrl(url: String): String {
            val uri = try {
                URI(url.trim())
            } catch (e: Exception) {
                return "***"
            }
            val scheme = uri.scheme ?: return "***"
            val host = uri.host ?: return "***"
            val portPart = if (uri.port > 0) ":${uri.port}" else ""
            val rawPath = uri.rawPath ?: ""
            val maskedPath = rawPath.split("/").joinToString("/") { segment ->
                if (segment.length >= 16) "***" else segment
            }
            val rawQuery = uri.rawQuery
            val maskedQuery = if (rawQuery.isNullOrEmpty()) {
                ""
            } else {
                "?" + rawQuery.split("&").joinToString("&") { part ->
                    if (part.isEmpty()) part
                    else {
                        val idx = part.indexOf('=')
                        if (idx >= 0) part.substring(0, idx) + "=***" else "***"
                    }
                }
            }
            return "$scheme://$host$portPart$maskedPath$maskedQuery"
        }
    }
}

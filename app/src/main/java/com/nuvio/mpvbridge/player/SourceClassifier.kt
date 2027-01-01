package com.nuvio.mpvbridge.player

enum class SourceKind(val label: String, val playableByMpv: Boolean) {
    HLS("HLS", true),
    DIRECT("HTTP/HTTPS", true),
    P2P_LOCAL("P2P local", true),
    STREAM("TCP/streaming", true),
    LOCAL("Arquivo local", true),
    MAGNET("Magnet/torrent", false),
    OTHER("Outro", false)
}

object SourceClassifier {

    private val streamSchemes = setOf("tcp", "udp", "rtp", "rtsp", "rtmp", "rtmps", "mms", "mmsh", "mmst", "srt", "rist")
    private val localSchemes = setOf("content", "file", "fdclose")
    private val localHosts = setOf("127.0.0.1", "localhost", "::1", "[::1]", "0.0.0.0")

    fun classify(url: String): SourceKind {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return SourceKind.OTHER
        val scheme = schemeOf(trimmed)
        return when (scheme) {
            "magnet" -> SourceKind.MAGNET
            "http", "https" -> classifyHttp(trimmed)
            in localSchemes -> SourceKind.LOCAL
            in streamSchemes -> SourceKind.STREAM
            else -> SourceKind.OTHER
        }
    }

    fun schemeOf(url: String): String {
        val trimmed = url.trim()
        val colon = trimmed.indexOf(':')
        if (colon <= 0) return ""
        val scheme = trimmed.substring(0, colon)
        if (!scheme[0].isLetter()) return ""
        if (!scheme.all { it.isLetterOrDigit() || it == '+' || it == '-' || it == '.' }) return ""
        return scheme.lowercase()
    }

    fun hostOf(url: String): String {
        val scheme = schemeOf(url)
        if (scheme.isEmpty()) return ""
        val rest = url.trim().substringAfter(':', "")
        if (!rest.startsWith("//")) return ""
        val authority = rest.removePrefix("//").substringBefore('/').substringBefore('?').substringBefore('#')
        val withoutUser = authority.substringAfterLast('@')
        if (withoutUser.startsWith("[")) return withoutUser.substringBefore(']') + "]"
        return withoutUser.substringBefore(':').lowercase()
    }

    fun pathOf(url: String): String {
        val scheme = schemeOf(url)
        if (scheme.isEmpty()) return ""
        val rest = url.trim().substringAfter(':', "")
        val afterAuthority = if (rest.startsWith("//")) {
            rest.removePrefix("//").substringAfter('/', "")
        } else {
            rest
        }
        return "/" + afterAuthority.substringBefore('?').substringBefore('#')
    }

    private fun classifyHttp(url: String): SourceKind {
        val host = hostOf(url)
        if (host in localHosts) return SourceKind.P2P_LOCAL
        val path = pathOf(url).lowercase()
        if (path.endsWith(".m3u8") || path.contains(".m3u8")) return SourceKind.HLS
        return SourceKind.DIRECT
    }
}

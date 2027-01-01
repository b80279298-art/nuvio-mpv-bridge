package com.nuvio.mpvbridge

import android.content.Intent
import android.os.Bundle
import com.nuvio.mpvbridge.network.HeaderParser
import com.nuvio.mpvbridge.network.StreamAnalyzer

data class ReceivedStream(
    val url: String,
    val title: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val sourceAction: String? = null,
    val startMs: Long = 0L
)

object IntentReceiver {

    fun parse(intent: Intent?): ReceivedStream? {
        if (intent == null) return null
        val action = intent.action

        var url: String? = intent.data?.toString()
        if (url.isNullOrBlank() && (action == Intent.ACTION_SEND || action == Intent.ACTION_VIEW)) {
            url = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
        }
        if (url.isNullOrBlank()) return null
        url = url.trim()

        val title = firstNonBlank(
            intent.getStringExtra("title"),
            intent.getStringExtra("stream_title"),
            intent.getStringExtra("filename"),
            intent.getStringExtra(Intent.EXTRA_TITLE),
            intent.getStringExtra(Intent.EXTRA_SUBJECT)
        )
        val headers = extractHeaders(intent)
        val startMs = extractStartMs(intent)
        return ReceivedStream(
            url = url,
            title = title,
            headers = headers,
            sourceAction = action,
            startMs = startMs
        )
    }

    fun maskUrl(url: String): String = StreamAnalyzer.maskUrl(url)

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }?.trim()

    private fun extractStartMs(intent: Intent): Long {
        if (intent.extras == null) return 0L
        for (key in listOf("position", "start", "start_position", "resume_position")) {
            val value = intent.extras?.get(key) as? Number ?: continue
            val millis = value.toLong()
            if (millis > 0) return millis
        }
        return 0L
    }

    private fun extractHeaders(intent: Intent): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        val extras = intent.extras ?: return emptyMap()
        for (key in listOf("headers", "http_headers", "headers_array")) {
            when (val raw = extras.get(key)) {
                is Array<*> -> {
                    val strings = raw.filterIsInstance<String>().toTypedArray()
                    result.putAll(HeaderParser.fromArray(strings))
                }
                is String -> result.putAll(HeaderParser.fromSingle(raw))
                is Bundle -> {
                    for (k in raw.keySet()) {
                        val v = raw.getString(k)
                        if (k.isNotBlank() && !v.isNullOrBlank()) result[k] = v
                    }
                }
            }
        }
        return result
    }
}

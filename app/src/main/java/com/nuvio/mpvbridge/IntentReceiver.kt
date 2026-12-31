package com.nuvio.mpvbridge

import android.content.Intent
import android.os.Bundle
import com.nuvio.mpvbridge.network.StreamAnalyzer

data class ReceivedStream(
    val url: String,
    val title: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val sourceAction: String? = null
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
        return ReceivedStream(url = url, title = title, headers = headers, sourceAction = action)
    }

    fun maskUrl(url: String): String = StreamAnalyzer.maskUrl(url)

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }?.trim()

    private fun extractHeaders(intent: Intent): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        for (key in listOf("headers", "http_headers", "headers_array")) {
            val array = intent.getStringArrayExtra(key)
            if (array != null) {
                for (entry in array) addHeaderLine(result, entry)
            }
            val bundle = intent.getBundleExtra(key)
            if (bundle != null) {
                for (k in bundle.keySet()) {
                    val v = bundle.getString(k)
                    if (!v.isNullOrBlank()) result[k] = v
                }
            }
            val single = intent.getStringExtra(key)
            if (single != null && array == null && intent.getBundleExtra(key) == null) {
                addHeaderLine(result, single)
            }
        }
        return result
    }

    private fun addHeaderLine(target: MutableMap<String, String>, line: String) {
        val idx = line.indexOf(':')
        if (idx > 0) {
            val name = line.substring(0, idx).trim()
            val value = line.substring(idx + 1).trim()
            if (name.isNotEmpty() && value.isNotEmpty()) target[name] = value
        }
    }
}

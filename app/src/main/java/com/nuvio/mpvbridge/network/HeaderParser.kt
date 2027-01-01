package com.nuvio.mpvbridge.network

object HeaderParser {

    fun fromArray(values: Array<String>?): Map<String, String> {
        if (values == null) return emptyMap()
        val entries = values.map { it.trim() }.filter { it.isNotEmpty() }
        if (entries.isEmpty()) return emptyMap()

        val looksLikePairs = entries.size % 2 == 0 &&
            entries.indices.step(2).all { !entries[it].contains(':') }
        if (looksLikePairs) {
            val result = LinkedHashMap<String, String>()
            for (i in entries.indices step 2) {
                val name = entries[i]
                val value = entries[i + 1]
                if (name.isNotEmpty() && value.isNotEmpty()) result[name] = value
            }
            if (result.isNotEmpty()) return result
        }
        return fromLines(entries)
    }

    fun fromLines(lines: List<String>): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        for (line in lines) {
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            val name = line.substring(0, idx).trim()
            val value = line.substring(idx + 1).trim()
            if (name.isNotEmpty() && value.isNotEmpty()) result[name] = value
        }
        return result
    }

    fun fromSingle(value: String): Map<String, String> =
        fromLines(value.lines().map { it.trim() }.filter { it.isNotEmpty() })

    fun merge(first: Map<String, String>, second: Map<String, String>): Map<String, String> {
        if (first.isEmpty()) return second
        if (second.isEmpty()) return first
        val result = LinkedHashMap(first)
        result.putAll(second)
        return result
    }
}

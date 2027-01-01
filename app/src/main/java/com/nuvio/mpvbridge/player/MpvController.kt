package com.nuvio.mpvbridge.player

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.view.Surface
import com.nuvio.mpvbridge.ReceivedStream
import `is`.xyz.mpv.MPV
import `is`.xyz.mpv.MPVNode
import java.io.File
import java.security.KeyStore
import java.security.cert.X509Certificate
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class MediaTrack(
    val id: Int,
    val type: String,
    val title: String?,
    val lang: String?,
    val selected: Boolean,
    val external: Boolean
) {
    val label: String
        get() = buildString {
            append(title?.takeIf { it.isNotBlank() } ?: lang?.takeIf { it.isNotBlank() } ?: "Faixa $id")
            if (!lang.isNullOrBlank() && !title.isNullOrBlank()) append(" ($lang)")
            if (external) append(" - externa")
        }
}

data class LogLine(val level: Int, val prefix: String, val text: String)

data class PlayerUiState(
    val url: String = "",
    val title: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val sourceKind: String = "",
    val loaded: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val paused: Boolean = true,
    val buffering: Boolean = false,
    val ended: Boolean = false,
    val failed: String? = null,
    val unsupported: String? = null,
    val audioTracks: List<MediaTrack> = emptyList(),
    val subtitleTracks: List<MediaTrack> = emptyList(),
    val mpvVersion: String = "",
    val ffmpegVersion: String = "",
    val logs: List<LogLine> = emptyList()
)

class MpvController(context: Context) {

    private val appContext = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "mpv-calls").apply { isDaemon = true }
    }
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val released = AtomicBoolean(false)
    private val mpvDir = File(appContext.filesDir, "mpv").apply { mkdirs() }
    private val logs = ArrayDeque<LogLine>()
    private var mpv: MPV? = null
    @Volatile private var surfaceReady = false
    @Volatile private var pendingStream: ReceivedStream? = null
    private var lastStream: ReceivedStream? = null

    private val caFile: File by lazy { writeCaBundle() }

    private val observer = object : MPV.EventObserver {
        override fun eventProperty(property: String) = Unit

        override fun eventProperty(property: String, value: Long) = Unit

        override fun eventProperty(property: String, value: Boolean) {
            when (property) {
                "pause" -> _state.update { it.copy(paused = value) }
                "paused-for-cache" -> _state.update { it.copy(buffering = value) }
                "eof-reached" -> if (value) _state.update { it.copy(ended = true) }
            }
        }

        override fun eventProperty(property: String, value: String) = Unit

        override fun eventProperty(property: String, value: Double) {
            when (property) {
                "time-pos" -> _state.update {
                    it.copy(
                        positionMs = (value * 1000.0).toLong().coerceAtLeast(0L),
                        loaded = true,
                        buffering = if (value > 0.0) false else it.buffering
                    )
                }
                "duration" -> _state.update {
                    it.copy(durationMs = (value * 1000.0).toLong().coerceAtLeast(0L))
                }
            }
        }

        override fun eventProperty(property: String, value: MPVNode) {
            if (property == "track-list") parseTracks(value)
        }

        override fun event(eventId: Int, data: MPVNode) {
            when (eventId) {
                MPV.mpvEvent.MPV_EVENT_START_FILE -> _state.update {
                    it.copy(
                        loaded = false,
                        ended = false,
                        failed = null,
                        buffering = true,
                        positionMs = 0L,
                        durationMs = 0L,
                        audioTracks = emptyList(),
                        subtitleTracks = emptyList()
                    )
                }
                MPV.mpvEvent.MPV_EVENT_FILE_LOADED -> _state.update {
                    it.copy(loaded = true, buffering = false, ended = false, failed = null)
                }
                MPV.mpvEvent.MPV_EVENT_END_FILE -> {
                    val reason = runCatching { data.get("reason")?.asString() }.getOrNull()
                    val error = runCatching { data.get("error")?.asString() }.getOrNull()
                    if (reason == "error" || !error.isNullOrBlank()) {
                        val message = error?.takeIf { it.isNotBlank() } ?: "Falha ao reproduzir a transmissão"
                        _state.update { it.copy(failed = message, buffering = false) }
                    } else if (reason == "eof") {
                        _state.update { it.copy(ended = true, buffering = false) }
                    }
                }
            }
        }
    }

    private val logObserver = object : MPV.LogObserver {
        override fun logMessage(prefix: String, level: Int, text: String) {
            if (level > 20) return
            val line = LogLine(level, prefix, text.trimEnd())
            val snapshot: List<LogLine>
            synchronized(logs) {
                if (logs.size >= 60) logs.removeFirst()
                logs.addLast(line)
                snapshot = logs.toList()
            }
            _state.update { it.copy(logs = snapshot) }
        }
    }

    init {
        try {
            val options = mutableMapOf(
                "config" to "no",
                "config-dir" to mpvDir.path,
                "gpu-shader-cache-dir" to appContext.cacheDir.path,
                "icc-cache-dir" to appContext.cacheDir.path,
                "vo" to "gpu",
                "gpu-context" to "android",
                "hwdec" to "mediacodec,mediacodec-copy",
                "tls-verify" to "yes",
                "keep-open" to "no",
                "force-window" to "no",
                "input-default-bindings" to "no",
                "input-vo-keyboard" to "no",
                "osc" to "no",
                "osd-bar" to "no",
                "osd-level" to "0",
                "ytdl" to "no",
                "idle" to "yes",
                "cache" to "yes",
                "demuxer-max-bytes" to "128MiB",
                "demuxer-max-back-bytes" to "32MiB",
                "demuxer-readahead-secs" to "30"
            )
            val bundle = caFile
            if (bundle.exists() && bundle.length() > 0L) {
                options["tls-ca-file"] = bundle.path
            }
            val created = MPV(appContext) { instance ->
                for ((name, value) in options) instance.setOptionString(name, value)
            }
            mpv = created
            created.setOptionString("idle", "yes")
            created.setPropertyBoolean("pause", true)
            created.addObserver(observer)
            created.addLogObserver(logObserver)
            created.observeProperty("time-pos", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
            created.observeProperty("duration", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
            created.observeProperty("pause", MPV.mpvFormat.MPV_FORMAT_FLAG)
            created.observeProperty("paused-for-cache", MPV.mpvFormat.MPV_FORMAT_FLAG)
            created.observeProperty("eof-reached", MPV.mpvFormat.MPV_FORMAT_FLAG)
            created.observeProperty("track-list", MPV.mpvFormat.MPV_FORMAT_NODE)
            val mpvVersion = created.getPropertyString("mpv-version").orEmpty()
            val ffmpegVersion = created.getPropertyString("ffmpeg-version").orEmpty()
            _state.update {
                it.copy(
                    mpvVersion = mpvVersion,
                    ffmpegVersion = ffmpegVersion
                )
            }
        } catch (error: Throwable) {
            _state.update {
                it.copy(failed = "Falha ao carregar o libmpv: ${error.message ?: error.javaClass.simpleName}")
            }
        }
    }

    fun load(stream: ReceivedStream) {
        lastStream = stream
        val kind = SourceClassifier.classify(stream.url)
        val unsupported = when {
            stream.url.isBlank() -> "Endereço vazio."
            kind == SourceKind.MAGNET ->
                "Links magnet/torrent ainda não são reproduzidos pelo player integrado. Use um app de torrent ou o player externo."
            !kind.playableByMpv ->
                "Esquema não suportado pelo player integrado (${SourceClassifier.schemeOf(stream.url).ifBlank { "desconhecido" }})."
            else -> null
        }
        _state.update {
            it.copy(
                url = stream.url,
                title = stream.title,
                headers = stream.headers,
                sourceKind = kind.label,
                unsupported = unsupported,
                failed = null,
                ended = false,
                loaded = false,
                positionMs = 0L,
                durationMs = 0L,
                buffering = unsupported == null,
                audioTracks = emptyList(),
                subtitleTracks = emptyList()
            )
        }
        if (unsupported != null) {
            pendingStream = null
            return
        }
        pendingStream = stream
        if (surfaceReady) executor.execute { startPendingLocked() }
    }

    private fun startPendingLocked() {
        if (!surfaceReady) return
        val stream = pendingStream ?: return
        val m = mpv ?: return
        pendingStream = null
        val target = playable(stream.url)
        val options = buildList {
            val headerList = headerFields(stream.headers)
            if (headerList != null) add(headerList)
            if (stream.startMs > 0L) add("start=${seconds(stream.startMs)}")
        }
        val args = buildList {
            add("loadfile")
            add(target)
            add("replace")
            add("-1")
            if (options.isNotEmpty()) add(options.joinToString(","))
        }
        m.command(*args.toTypedArray())
        m.setPropertyBoolean("pause", false)
    }

    fun restart() {
        lastStream?.let { load(it) }
    }

    fun togglePause() {
        executor.execute {
            val m = mpv ?: return@execute
            m.setPropertyBoolean("pause", !_state.value.paused)
        }
    }

    fun pause() {
        executor.execute { mpv?.setPropertyBoolean("pause", true) }
    }

    fun seekBy(deltaMs: Long) {
        val current = _state.value.positionMs
        val target = (current + deltaMs).coerceAtLeast(0L)
        seekTo(target)
    }

    fun seekTo(positionMs: Long) {
        executor.execute {
            val m = mpv ?: return@execute
            m.command("seek", seconds(positionMs.coerceAtLeast(0L)), "absolute")
        }
    }

    fun setAudioTrack(id: Int?) {
        executor.execute {
            mpv?.setPropertyString("aid", id?.toString() ?: "auto")
        }
    }

    fun setSubtitleTrack(id: Int?) {
        executor.execute {
            mpv?.setPropertyString("sid", id?.toString() ?: "no")
        }
    }

    fun onSurfaceCreated(surface: Surface, width: Int, height: Int) {
        executor.execute {
            val m = mpv ?: return@execute
            val attached = runCatching {
                m.attachSurface(surface)
                if (width > 0 && height > 0) m.setPropertyString("android-surface-size", "${width}x$height")
            }.isSuccess
            if (attached) {
                surfaceReady = true
                startPendingLocked()
            }
        }
    }

    fun onSurfaceChanged(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        executor.execute {
            val m = mpv ?: return@execute
            if (surfaceReady) runCatching { m.setPropertyString("android-surface-size", "${width}x$height") }
        }
    }

    fun onSurfaceDestroyed() {
        executor.execute {
            if (!surfaceReady) return@execute
            surfaceReady = false
            val m = mpv ?: return@execute
            runCatching {
                m.setPropertyBoolean("pause", true)
                m.detachSurface()
            }
        }
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        executor.execute {
            val m = mpv ?: return@execute
            runCatching {
                m.removeObserver(observer)
                m.removeLogObserver(logObserver)
                if (surfaceReady) {
                    surfaceReady = false
                    m.detachSurface()
                }
                m.close()
            }
            mpv = null
        }
        executor.shutdown()
    }

    private fun parseTracks(node: MPVNode) {
        val array = runCatching { node.asArray() }.getOrNull() ?: return
        val audio = mutableListOf<MediaTrack>()
        val subtitles = mutableListOf<MediaTrack>()
        for (item in array) {
            val type = runCatching { item.get("type")?.asString() }.getOrNull() ?: continue
            if (type != "audio" && type != "sub") continue
            val id = runCatching { item.get("id")?.asInt()?.toInt() }.getOrNull() ?: continue
            val title = runCatching { item.get("title")?.asString() }.getOrNull()
            val lang = runCatching { item.get("lang")?.asString() }.getOrNull()
            val selected = runCatching { item.get("selected")?.asBoolean() ?: false }.getOrDefault(false)
            val external = runCatching { item.get("external")?.asBoolean() ?: false }.getOrDefault(false)
            val track = MediaTrack(id, type, title, lang, selected, external)
            if (type == "audio") audio.add(track) else subtitles.add(track)
        }
        _state.update { it.copy(audioTracks = audio, subtitleTracks = subtitles) }
    }

    private fun writeCaBundle(): File {
        val file = File(mpvDir, "ca-bundle.crt")
        return try {
            val keyStore = KeyStore.getInstance("AndroidCAStore").apply { load(null) }
            val builder = StringBuilder()
            for (alias in keyStore.aliases()) {
                val certificate = keyStore.getCertificate(alias) as? X509Certificate ?: continue
                val encoded = Base64.encodeToString(certificate.encoded, Base64.NO_WRAP)
                builder.append("-----BEGIN CERTIFICATE-----\n")
                encoded.chunked(64).forEach { builder.append(it).append('\n') }
                builder.append("-----END CERTIFICATE-----\n")
            }
            if (builder.isNotEmpty()) file.writeText(builder.toString())
            file
        } catch (_: Throwable) {
            file
        }
    }

    private fun playable(url: String): String {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return url
        if (!uri.scheme.equals("content", ignoreCase = true)) return url
        val fd = runCatching { appContext.contentResolver.openFileDescriptor(uri, "r")?.detachFd() }.getOrNull()
        return if (fd != null) "fdclose://$fd" else url
    }

    private fun headerFields(headers: Map<String, String>): String? {
        if (headers.isEmpty()) return null
        val list = headers.entries.joinToString(",") { (name, value) ->
            "$name: ${value.replace(",", "\\,")}"
        }
        return "http-header-fields=%${list.length}%$list"
    }

    private fun seconds(millis: Long): String =
        String.format(Locale.ROOT, "%.3f", millis / 1000.0)

    companion object {
        private const val VO = "gpu"
    }
}

package com.nuvio.mpvbridge.ui

import android.os.Build
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nuvio.mpvbridge.IntentReceiver
import com.nuvio.mpvbridge.ReceivedStream
import com.nuvio.mpvbridge.network.ConnectionChecker
import com.nuvio.mpvbridge.network.HttpRangeTester
import com.nuvio.mpvbridge.player.MediaTrack
import com.nuvio.mpvbridge.player.MpvController
import com.nuvio.mpvbridge.player.MpvSurfaceView
import com.nuvio.mpvbridge.player.PlayerUiState
import com.nuvio.mpvbridge.players.LaunchResult
import com.nuvio.mpvbridge.players.PlayerDiscovery
import com.nuvio.mpvbridge.players.PlayerInfo
import com.nuvio.mpvbridge.players.PlayerLauncher
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PlayerScreen(
    stream: ReceivedStream,
    sessionId: Long,
    controller: MpvController,
    onExit: () -> Unit
) {
    val state by controller.state.collectAsState()
    var showControls by remember { mutableStateOf(true) }
    var audioDialog by remember { mutableStateOf(false) }
    var subtitleDialog by remember { mutableStateOf(false) }
    var externalDialog by remember { mutableStateOf(false) }
    var diagnosticsDialog by remember { mutableStateOf(false) }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(sessionId, stream.url) {
        showControls = true
        controller.load(stream)
    }

    LaunchedEffect(showControls, state.paused, state.buffering, state.loaded, state.ended, state.failed, state.unsupported) {
        if (showControls && !state.paused && !state.buffering && state.loaded && !state.ended &&
            state.failed == null && state.unsupported == null
        ) {
            delay(4000)
            showControls = false
        }
    }

    LaunchedEffect(showControls) {
        if (showControls) {
            delay(80)
            runCatching { firstFocus.requestFocus() }
        }
    }

    BackHandler {
        if (showControls) showControls = false else onExit()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.nativeKeyEvent.keyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                    AndroidKeyEvent.KEYCODE_ENTER,
                    AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        if (!showControls) {
                            showControls = true
                            true
                        } else {
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_SPACE -> {
                        if (!showControls) {
                            controller.togglePause()
                            true
                        } else {
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!showControls) {
                            controller.seekBy(-10_000L)
                            true
                        } else {
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!showControls) {
                            controller.seekBy(10_000L)
                            true
                        } else {
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        controller.togglePause()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        controller.pause()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        controller.seekBy(30_000L)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> {
                        controller.seekBy(-10_000L)
                        true
                    }
                    else -> false
                }
            }
    ) {
        AndroidView(
            factory = { context -> MpvSurfaceView(context, controller) },
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { showControls = !showControls }
                }
        )

        val loading = state.unsupported == null && state.failed == null && !state.ended &&
            (!state.loaded || state.buffering)
        if (loading) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (state.buffering) "Carregando buffer..." else "Abrindo transmissão...",
                    color = Color.White,
                    fontSize = 14.sp
                )
            }
        }

        val failure = state.failed
        val unsupported = state.unsupported
        val overlayVisible = showControls || failure != null || unsupported != null || state.ended
        if (overlayVisible) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .systemBarsPadding()
                    .padding(16.dp)
                    .pointerInput(Unit) { detectTapGestures { showControls = false } }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stream.title?.takeIf { it.isNotBlank() } ?: "Nuvio MPV Bridge",
                        color = Color.White,
                        fontSize = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.size(12.dp))
                    Text(
                        text = state.sourceKind.ifBlank { "MPV" },
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp
                    )
                }

                Spacer(Modifier.weight(1f))

                when {
                    unsupported != null -> UnsupportedPanel(
                        message = unsupported,
                        onExternal = { externalDialog = true },
                        onExit = onExit
                    )
                    failure != null -> FailurePanel(
                        message = failure,
                        onRetry = { controller.restart() },
                        onExternal = { externalDialog = true },
                        onDiagnostics = { diagnosticsDialog = true },
                        onExit = onExit
                    )
                    state.ended -> EndedPanel(
                        onReplay = { controller.restart() },
                        onExit = onExit
                    )
                    else -> ControlsPanel(
                        state = state,
                        firstFocus = firstFocus,
                        onTogglePause = { controller.togglePause() },
                        onSeekBack = { controller.seekBy(-10_000L) },
                        onSeekForward = { controller.seekBy(10_000L) },
                        onAudio = { audioDialog = true },
                        onSubtitles = { subtitleDialog = true },
                        onExternal = { externalDialog = true },
                        onDiagnostics = { diagnosticsDialog = true },
                        onExit = onExit
                    )
                }
            }
        }

        if (audioDialog) {
            TrackDialog(
                title = "Áudio",
                tracks = state.audioTracks,
                autoLabel = "Automático (padrão)",
                autoSelected = state.audioTracks.none { it.selected },
                onAuto = {
                    controller.setAudioTrack(null)
                    audioDialog = false
                },
                onSelect = { track ->
                    controller.setAudioTrack(track.id)
                    audioDialog = false
                },
                onDismiss = { audioDialog = false }
            )
        }

        if (subtitleDialog) {
            TrackDialog(
                title = "Legendas",
                tracks = state.subtitleTracks,
                autoLabel = "Desligadas",
                autoSelected = state.subtitleTracks.none { it.selected },
                onAuto = {
                    controller.setSubtitleTrack(null)
                    subtitleDialog = false
                },
                onSelect = { track ->
                    controller.setSubtitleTrack(track.id)
                    subtitleDialog = false
                },
                onDismiss = { subtitleDialog = false }
            )
        }

        if (externalDialog) {
            ExternalPlayersDialog(
                url = stream.url,
                title = stream.title,
                headers = stream.headers,
                mimeType = if (unsupported != null && stream.url.startsWith("magnet:", true)) "*/*" else "video/*",
                onBeforeLaunch = { controller.pause() },
                onDismiss = { externalDialog = false }
            )
        }

        if (diagnosticsDialog) {
            DiagnosticsDialog(
                stream = stream,
                state = state,
                onDismiss = { diagnosticsDialog = false }
            )
        }
    }
}

@Composable
private fun ControlsPanel(
    state: PlayerUiState,
    firstFocus: FocusRequester,
    onTogglePause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onAudio: () -> Unit,
    onSubtitles: () -> Unit,
    onExternal: () -> Unit,
    onDiagnostics: () -> Unit,
    onExit: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val progress = if (state.durationMs > 0L) {
            (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${formatTime(state.positionMs)} / ${formatTime(state.durationMs)}",
                color = Color.White,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            if (state.buffering) {
                Text(text = "buffer", color = WarnColor, fontSize = 12.sp)
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = onSeekBack, modifier = Modifier) { Text("-10s") }
            Button(
                onClick = onTogglePause,
                modifier = Modifier.focusRequester(firstFocus)
            ) { Text(if (state.paused) "Reproduzir" else "Pausar") }
            OutlinedButton(onClick = onSeekForward) { Text("+10s") }
            OutlinedButton(onClick = onAudio, enabled = state.audioTracks.size > 1 || state.loaded) { Text("Áudio") }
            OutlinedButton(onClick = onSubtitles, enabled = state.loaded) { Text("Legendas") }
            OutlinedButton(onClick = onExternal) { Text("Externo") }
            OutlinedButton(onClick = onDiagnostics) { Text("Diagnóstico") }
            TextButton(onClick = onExit) { Text("Sair") }
        }
    }
}

@Composable
private fun FailurePanel(
    message: String,
    onRetry: () -> Unit,
    onExternal: () -> Unit,
    onDiagnostics: () -> Unit,
    onExit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Não foi possível reproduzir", color = MaterialTheme.colorScheme.error, fontSize = 18.sp)
        Text(message, color = Color.White, fontSize = 14.sp)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = onRetry) { Text("Tentar novamente") }
            OutlinedButton(onClick = onExternal) { Text("Player externo") }
            OutlinedButton(onClick = onDiagnostics) { Text("Diagnóstico") }
            TextButton(onClick = onExit) { Text("Sair") }
        }
    }
}

@Composable
private fun UnsupportedPanel(
    message: String,
    onExternal: () -> Unit,
    onExit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Fonte não suportada pelo player integrado", color = WarnColor, fontSize = 18.sp)
        Text(message, color = Color.White, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onExternal) { Text("Player externo") }
            TextButton(onClick = onExit) { Text("Sair") }
        }
    }
}

@Composable
private fun EndedPanel(
    onReplay: () -> Unit,
    onExit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Fim da transmissão", color = Color.White, fontSize = 18.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onReplay) { Text("Reproduzir novamente") }
            TextButton(onClick = onExit) { Text("Sair") }
        }
    }
}

@Composable
private fun TrackDialog(
    title: String,
    tracks: List<MediaTrack>,
    autoLabel: String,
    autoSelected: Boolean,
    onAuto: () -> Unit,
    onSelect: (MediaTrack) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onAuto)
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = autoSelected, onClick = null)
                    Spacer(Modifier.size(8.dp))
                    Text(autoLabel)
                }
                tracks.forEach { track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(track) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = track.selected, onClick = null)
                        Spacer(Modifier.size(8.dp))
                        Text(track.label)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}

@Composable
private fun ExternalPlayersDialog(
    url: String,
    title: String?,
    headers: Map<String, String>,
    mimeType: String,
    onBeforeLaunch: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var players by remember { mutableStateOf<List<PlayerInfo>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        players = withContext(Dispatchers.IO) {
            runCatching { PlayerDiscovery(context).discover() }.getOrDefault(emptyList())
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Abrir em player externo") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                message?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                }
                val list = players
                if (list == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.size(10.dp))
                        Text("Procurando players instalados...")
                    }
                } else if (list.isEmpty()) {
                    Text("Nenhum player externo encontrado.")
                } else {
                    list.forEach { player ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    when (val result = PlayerLauncher(context).launch(player, url, title, headers)) {
                                        is LaunchResult.Launched -> {
                                            onBeforeLaunch()
                                            onDismiss()
                                        }
                                        is LaunchResult.Failed -> message = result.message
                                    }
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(player.label, modifier = Modifier.weight(1f))
                            if (player.isMpv) {
                                Text("MPV", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        when (val result = PlayerLauncher(context).launchChooser(url, title, headers, mimeType)) {
                            is LaunchResult.Launched -> {
                                onBeforeLaunch()
                                onDismiss()
                            }
                            is LaunchResult.Failed -> message = result.message
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Escolher pelo sistema") }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}

@Composable
private fun DiagnosticsDialog(
    stream: ReceivedStream,
    state: PlayerUiState,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var probe by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val text = buildDiagnostics(stream, state, probe)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Diagnóstico") },
        text = {
            SelectionContainer {
                Text(
                    text = text,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(onClick = { clipboard.setText(AnnotatedString(text)) }) { Text("Copiar") }
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            probe = withContext(Dispatchers.IO) { runProbe(stream.url) }
                            busy = false
                        }
                    }
                ) { Text(if (busy) "Testando..." else "Testar conexão") }
                TextButton(onClick = onDismiss) { Text("Fechar") }
            }
        }
    )
}

private fun buildDiagnostics(stream: ReceivedStream, state: PlayerUiState, probe: String?): String = buildString {
    appendLine("Nuvio MPV Bridge 2.0.4 (GPL-3.0)")
    appendLine("Motor: MPV ${state.mpvVersion.ifBlank { "?" }} / FFmpeg ${state.ffmpegVersion.ifBlank { "?" }}")
    appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    appendLine("Fonte: ${state.sourceKind.ifBlank { "?" }}")
    appendLine("URL: ${IntentReceiver.maskUrl(stream.url)}")
    appendLine("Headers: ${if (stream.headers.isEmpty()) "nenhum" else stream.headers.keys.joinToString(", ")}")
    val status = when {
        state.failed != null -> "erro"
        state.unsupported != null -> "não suportada"
        state.ended -> "fim"
        state.paused -> "pausado"
        else -> "reproduzindo"
    }
    appendLine("Estado: $status")
    appendLine("Tempo: ${formatTime(state.positionMs)} / ${formatTime(state.durationMs)} (buffer=${state.buffering})")
    appendLine("Início solicitado: ${stream.startMs} ms")
    appendLine("Ação do Intent: ${stream.sourceAction ?: "?"}")
    state.failed?.let { appendLine("Erro: $it") }
    state.unsupported?.let { appendLine("Aviso: $it") }
    probe?.let {
        appendLine()
        appendLine("Teste de conexão:")
        appendLine(it)
    }
    val logs = state.logs.takeLast(12)
    if (logs.isNotEmpty()) {
        appendLine()
        appendLine("Últimos avisos/erros do MPV:")
        logs.forEach { line -> appendLine("[${line.prefix}] ${line.text}") }
    }
}

private fun runProbe(url: String): String {
    val connection = runCatching { ConnectionChecker(url).check() }.getOrNull()
        ?: return "Falha ao iniciar o teste."
    return buildString {
        appendLine("Conexão: ${if (connection.success) "OK" else "falhou"} (HTTP ${connection.httpCode ?: "-"}, tentativas=${connection.attempts})")
        if (!connection.success) {
            appendLine("Tipo: ${connection.errorType ?: "?"} ${connection.detail ?: ""}")
        } else {
            val range = runCatching { HttpRangeTester(url).test() }.getOrNull()
            if (range != null) {
                appendLine("Range: suportado=${range.supportsRange} método=${range.method ?: "-"} status=${range.statusCode ?: "-"}")
                range.error?.let { appendLine("Range erro: $it") }
            }
        }
    }.trimEnd()
}

private fun formatTime(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}

package com.nuvio.mpvbridge.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nuvio.mpvbridge.IntentReceiver
import com.nuvio.mpvbridge.R
import com.nuvio.mpvbridge.UiState
import com.nuvio.mpvbridge.network.ConnectionResult

@Composable
fun StreamStatusScreen(
    state: UiState,
    onRetry: () -> Unit,
    onRefreshPlayers: () -> Unit,
    onOpenPlayers: () -> Unit,
    onToggleMask: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LogoHeader()
        StreamCard(state)
        ConnectionCard(state)
        RangeCard(state)
        PlayersCard(state, onRefreshPlayers, onOpenPlayers)
        DiagnosticsCard(state, onToggleMask)
    }
}

@Composable
private fun LogoHeader() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = "Nuvio MPV Bridge",
                modifier = Modifier.size(52.dp)
            )
        }
        Column {
            Text("Nuvio MPV Bridge", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Ponte entre o Nuviofy e players MPV",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun StateBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(text, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StreamCard(state: UiState) {
    val stream = state.stream
    val analysis = state.analysis
    SectionCard(title = "Transmissão recebida") {
        if (stream == null) {
            StateBadge("Aguardando transmissão", MutedColor)
            Text(
                "Nenhuma transmissão recebida ainda. No Nuviofy, escolha uma fonte P2P, toque em reprodução externa e selecione Nuvio MPV Bridge.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@SectionCard
        }
        if (!stream.title.isNullOrBlank()) {
            Text("Título: ${stream.title}", style = MaterialTheme.typography.bodyMedium)
        }
        if (analysis != null && analysis.isSupported) {
            StateBadge("Protocolo detectado: ${analysis.protocol.uppercase()}", ValidColor)
            Text(
                "Host: ${analysis.host}:${analysis.port}",
                style = MaterialTheme.typography.bodyMedium
            )
            if (analysis.isLocalAddress) {
                Text(
                    "Endereço local (127.0.0.1): o servidor P2P está no próprio aparelho. Mantenha o Nuviofy ativo durante a reprodução.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarnColor
                )
            }
        } else if (analysis != null) {
            StateBadge("Endereço não suportado", MaterialTheme.colorScheme.error)
            Text(
                analysis.error ?: "Endereço inválido",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun ConnectionCard(state: UiState) {
    val connection = state.connection
    SectionCard(title = "Conexão") {
        when {
            state.analysis != null && !state.analysis.isSupported -> {
                StateBadge("Conexão não testada (endereço inválido)", MutedColor)
            }
            state.checking -> {
                StateBadge("Verificando conexão...", MutedColor)
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            connection == null -> {
                StateBadge("Conexão não testada", MutedColor)
            }
            connection.success -> {
                StateBadge("Conectado (HTTP ${connection.httpCode ?: 200})", ValidColor)
                Text(
                    "Servidor acessível. Tentativa ${connection.attempts}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> {
                val title = when (connection.errorType) {
                    "connection_refused" -> "Conexão recusada"
                    "timeout" -> "Tempo esgotado"
                    "http_error" -> "Erro HTTP"
                    "invalid_url" -> "Endereço inválido"
                    "unknown_host" -> "Host desconhecido"
                    else -> "Falha na conexão"
                }
                StateBadge(title, MaterialTheme.colorScheme.error)
                Text(
                    connection.detail ?: "Servidor indisponível",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "A transmissão pode ter sido encerrada pelo Nuviofy. Verifique se o Nuviofy continua ativo e tente novamente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarnColor
                )
            }
        }
    }
}

@Composable
private fun RangeCard(state: UiState) {
    val range = state.range
    SectionCard(title = "Teste HTTP Range") {
        when {
            state.analysis != null && !state.analysis.isSupported -> {
                StateBadge("Teste não realizado", MutedColor)
            }
            state.checking || state.rangeTesting -> {
                StateBadge("Teste em andamento...", MutedColor)
            }
            range == null -> {
                StateBadge("Teste não realizado", MutedColor)
            }
            !range.tested -> {
                StateBadge("Teste não realizado", MutedColor)
            }
            range.supportsRange -> {
                StateBadge("Suporte a HTTP Range confirmado (${range.method}, HTTP ${range.statusCode})", ValidColor)
            }
            else -> {
                StateBadge("Sem suporte a HTTP Range", MaterialTheme.colorScheme.error)
                Text(
                    range.error ?: "Resposta sem suporte a Range",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "A reprodução ainda pode funcionar; o MPV decide como lidar com a transmissão.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarnColor
                )
            }
        }
    }
}

@Composable
private fun PlayersCard(
    state: UiState,
    onRefreshPlayers: () -> Unit,
    onOpenPlayers: () -> Unit
) {
    SectionCard(title = "Players compatíveis") {
        if (state.discovering) {
            Text("Procurando players instalados...", style = MaterialTheme.typography.bodySmall, color = MutedColor)
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        val mpvCount = state.players.count { it.isMpv }
        Text(
            "${state.players.size} player(s) encontrado(s) — $mpvCount baseado(s) em MPV",
            style = MaterialTheme.typography.bodyMedium
        )
        if (state.players.isEmpty() && !state.discovering) {
            Text(
                "Nenhum player compatível encontrado. Instale o MPV oficial (is.xyz.mpv) ou outro player baseado em MPV que aceite Intent VIEW de vídeo.",
                style = MaterialTheme.typography.bodySmall,
                color = WarnColor
            )
        } else {
            state.players.take(3).forEach { player ->
                Text(
                    "• ${player.label}" + if (player.isMpv) " (MPV)" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.players.size > 3) {
                Text("• e mais ${state.players.size - 3}...", style = MaterialTheme.typography.bodySmall, color = MutedColor)
            }
        }
        Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = state.stream != null,
            onClick = onOpenPlayers
        ) {
            Text("Escolher player")
        }
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = onRefreshPlayers
        ) {
            Text("Atualizar lista de players")
        }
    }
}

@Composable
private fun DiagnosticsCard(state: UiState, onToggleMask: () -> Unit) {
    val stream = state.stream
    val analysis = state.analysis
    SectionCard(title = "Diagnóstico") {
        if (stream == null) {
            Text("Sem dados de diagnóstico até receber uma transmissão.", style = MaterialTheme.typography.bodySmall, color = MutedColor)
            return@SectionCard
        }
        val urlText = if (state.masked) IntentReceiver.maskUrl(stream.url) else stream.url
        Text("URL recebida", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer {
            Text(
                urlText,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace
            )
        }
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = onToggleMask
        ) {
            Text(if (state.masked) "Mostrar URL completa" else "Ocultar dados sensíveis")
        }

        if (analysis != null) {
            DiagnosticLine("Protocolo", if (analysis.protocol.isBlank()) "—" else analysis.protocol)
            DiagnosticLine("Host", analysis.host.ifBlank { "—" })
            DiagnosticLine("Porta", if (analysis.port > 0) analysis.port.toString() else "—")
            DiagnosticLine("Caminho", analysis.path.ifBlank { "—" })
            DiagnosticLine("Endereço local", if (analysis.isLocalAddress) "Sim (127.0.0.1)" else "Não")
            DiagnosticLine("Parâmetros", "${analysis.parameters.size} parâmetro(s)")
            if (analysis.authParameters.isNotEmpty()) {
                DiagnosticLine("Autenticação", analysis.authParameters.joinToString(", "))
            }
            if (!analysis.isSupported) {
                DiagnosticLine("Erro", analysis.error ?: "Endereço inválido")
            }
        }

        DiagnosticLine("Conexão", connectionSummary(state.connection, state.checking))
        DiagnosticLine(
            "HTTP Range",
            when {
                state.checking || state.rangeTesting -> "Teste em andamento"
                state.range == null -> "Não testado"
                !state.range.tested -> "Não testado"
                state.range.supportsRange -> "Suportado (${state.range.method}, HTTP ${state.range.statusCode})"
                else -> "Sem suporte: ${state.range.error ?: "servidor não confirmou"}"
            }
        )
        DiagnosticLine("Tentativas de conexão", (state.connection?.attempts ?: 0).toString())
        if (!state.launchError.isNullOrBlank()) {
            DiagnosticLine("Último erro ao abrir player", state.launchError)
        }
        Text(
            "Nenhum link é armazenado em disco nem enviado a servidores externos.",
            style = MaterialTheme.typography.bodySmall,
            color = MutedColor
        )
    }
}

@Composable
private fun DiagnosticLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
    }
}

private fun connectionSummary(connection: ConnectionResult?, checking: Boolean): String {
    if (checking) return "Verificando..."
    if (connection == null) return "Não testado"
    if (connection.success) return "OK (HTTP ${connection.httpCode ?: 200})"
    return "${connection.errorType ?: "erro"}: ${connection.detail ?: "falha"}"
}

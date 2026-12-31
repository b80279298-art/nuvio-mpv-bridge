package com.nuvio.mpvbridge.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.nuvio.mpvbridge.IntentReceiver
import com.nuvio.mpvbridge.UiState
import com.nuvio.mpvbridge.players.PlayerInfo

@Composable
fun PlayerSelectionScreen(
    state: UiState,
    onPlayerSelected: (PlayerInfo) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onDismissError: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Escolher player", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        val stream = state.stream
        if (stream != null) {
            Text(
                text = stream.title ?: "Transmissão recebida",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = if (state.masked) IntentReceiver.maskUrl(stream.url) else stream.url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Text(
                "Nenhuma transmissão ativa. Volte ao Nuviofy e escolha uma fonte P2P.",
                style = MaterialTheme.typography.bodySmall,
                color = WarnColor
            )
        }

        if (!state.launchError.isNullOrBlank()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Não foi possível abrir o player", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                    Text(state.launchError, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = onDismissError) {
                        Text("Voltar à lista de players")
                    }
                }
            }
        }

        if (state.discovering) {
            Text("Procurando players instalados...", style = MaterialTheme.typography.bodySmall, color = MutedColor)
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (state.players.isEmpty() && !state.discovering) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Nenhum player compatível encontrado", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Instale o MPV oficial (is.xyz.mpv), MPV∞, mpvNova, mpvEx ou outro player baseado em MPV que aceite Intent VIEW de vídeo, e atualize a lista.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        state.players.forEach { player ->
            PlayerRow(
                player = player,
                enabled = stream != null,
                onSelect = { onPlayerSelected(player) }
            )
        }

        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = onRefresh
        ) {
            Text("Atualizar lista")
        }
        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = onBack
        ) {
            Text("Voltar ao status")
        }
    }
}

@Composable
private fun PlayerRow(
    player: PlayerInfo,
    enabled: Boolean,
    onSelect: () -> Unit
) {
    val (compatLabel, compatColor) = when {
        player.isMpv && player.canReceiveIntent -> "MPV compatível" to ValidColor
        player.isMpv -> "MPV (integração alternativa)" to WarnColor
        else -> "Compatível via Intent (não-MPV)" to WarnColor
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onSelect),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PlayerIcon(player)
            Column(modifier = Modifier.weight(1f)) {
                Text(player.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(player.packageName, style = MaterialTheme.typography.labelSmall, color = MutedColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(compatLabel, style = MaterialTheme.typography.labelSmall, color = compatColor)
            }
            Button(
                enabled = enabled,
                onClick = onSelect
            ) {
                Text("Abrir")
            }
        }
    }
}

@Composable
private fun PlayerIcon(player: PlayerInfo) {
    val context = LocalContext.current
    val painter = remember(player.packageName) {
        try {
            val drawable = context.packageManager.getApplicationIcon(player.packageName)
            val bitmap: Bitmap = drawable.toBitmap(96, 96)
            BitmapPainter(bitmap.asImageBitmap())
        } catch (e: Exception) {
            null
        }
    }

    if (painter != null) {
        Image(
            painter = painter,
            contentDescription = player.label,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                player.label.take(1).uppercase(),
                color = Color(0xFF0B1220),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

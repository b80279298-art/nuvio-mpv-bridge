package com.nuvio.mpvbridge.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.nuvio.mpvbridge.BridgeViewModel
import com.nuvio.mpvbridge.UiState

private const val SCREEN_STATUS = "status"
private const val SCREEN_PLAYERS = "players"
private const val SCREEN_SETTINGS = "settings"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BridgeApp(state: UiState, viewModel: BridgeViewModel) {
    var screen by rememberSaveable { mutableStateOf(SCREEN_STATUS) }

    Scaffold(
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Nuvio MPV Bridge") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.material3.MaterialTheme.colorScheme.background,
                    titleContentColor = androidx.compose.material3.MaterialTheme.colorScheme.onBackground
                ),
                actions = {
                    IconButton(onClick = {
                        screen = if (screen == SCREEN_SETTINGS) SCREEN_STATUS else SCREEN_SETTINGS
                    }) {
                        Icon(Icons.Default.Settings, contentDescription = "Configurações")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (screen) {
                SCREEN_PLAYERS -> PlayerSelectionScreen(
                    state = state,
                    onPlayerSelected = { viewModel.launchPlayer(it) },
                    onRefresh = { viewModel.refreshPlayers() },
                    onBack = { screen = SCREEN_STATUS },
                    onDismissError = { viewModel.clearLaunchError() }
                )
                SCREEN_SETTINGS -> SettingsScreen(
                    masked = state.masked,
                    onToggleMask = { viewModel.toggleMasked() },
                    onBack = { screen = SCREEN_STATUS }
                )
                else -> StreamStatusScreen(
                    state = state,
                    onRetry = { viewModel.retry() },
                    onRefreshPlayers = { viewModel.refreshPlayers() },
                    onOpenPlayers = { screen = SCREEN_PLAYERS },
                    onToggleMask = { viewModel.toggleMasked() }
                )
            }
        }
    }
}

package com.nuvio.mpvbridge

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.mpvbridge.network.ConnectionChecker
import com.nuvio.mpvbridge.network.ConnectionResult
import com.nuvio.mpvbridge.network.HttpRangeTester
import com.nuvio.mpvbridge.network.RangeTestResult
import com.nuvio.mpvbridge.network.StreamAnalysis
import com.nuvio.mpvbridge.network.StreamAnalyzer
import com.nuvio.mpvbridge.players.LaunchResult
import com.nuvio.mpvbridge.players.PlayerDiscovery
import com.nuvio.mpvbridge.players.PlayerInfo
import com.nuvio.mpvbridge.players.PlayerLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val stream: ReceivedStream? = null,
    val analysis: StreamAnalysis? = null,
    val connection: ConnectionResult? = null,
    val range: RangeTestResult? = null,
    val checking: Boolean = false,
    val rangeTesting: Boolean = false,
    val players: List<PlayerInfo> = emptyList(),
    val discovering: Boolean = false,
    val launchError: String? = null,
    val masked: Boolean = false
)

class BridgeViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var checkJob: Job? = null

    fun handleStream(stream: ReceivedStream) {
        val current = _state.value
        if (current.stream?.url == stream.url &&
            (current.checking || current.rangeTesting || current.connection != null || current.range != null)
        ) {
            _state.update { it.copy(stream = stream, launchError = null) }
            return
        }

        val analysis = StreamAnalyzer(stream.url).analyze()
        _state.update {
            it.copy(
                stream = stream,
                analysis = analysis,
                connection = null,
                range = null,
                checking = analysis.isSupported,
                rangeTesting = analysis.isSupported,
                launchError = null
            )
        }
        refreshPlayers()
        if (analysis.isSupported) {
            runChecks(stream.url)
        }
    }

    fun retry() {
        val current = _state.value
        val stream = current.stream ?: return
        val analysis = current.analysis ?: StreamAnalyzer(stream.url).analyze()
        if (!analysis.isSupported) return
        _state.update {
            it.copy(
                connection = null,
                range = null,
                checking = true,
                rangeTesting = true,
                launchError = null
            )
        }
        runChecks(stream.url)
    }

    private fun runChecks(url: String) {
        checkJob?.cancel()
        checkJob = viewModelScope.launch {
            val connection = withContext(Dispatchers.IO) {
                ConnectionChecker(url).check()
            }
            if (_state.value.stream?.url != url) return@launch
            _state.update { it.copy(connection = connection, checking = false) }

            if (connection.success) {
                val range = withContext(Dispatchers.IO) {
                    HttpRangeTester(url).test()
                }
                if (_state.value.stream?.url != url) return@launch
                _state.update { it.copy(range = range, rangeTesting = false) }
            } else {
                _state.update { it.copy(range = null, rangeTesting = false) }
            }
        }
    }

    fun refreshPlayers() {
        viewModelScope.launch {
            _state.update { it.copy(discovering = true) }
            val players = withContext(Dispatchers.IO) {
                PlayerDiscovery(getApplication()).discover()
            }
            _state.update { it.copy(players = players, discovering = false) }
        }
    }

    fun launchPlayer(player: PlayerInfo) {
        val stream = _state.value.stream ?: return
        val result = PlayerLauncher(getApplication()).launch(
            player = player,
            url = stream.url,
            title = stream.title,
            headers = stream.headers
        )
        when (result) {
            is LaunchResult.Launched -> _state.update { it.copy(launchError = null) }
            is LaunchResult.Failed -> _state.update { it.copy(launchError = result.message) }
        }
    }

    fun clearLaunchError() {
        _state.update { it.copy(launchError = null) }
    }

    fun toggleMasked() {
        _state.update { it.copy(masked = !it.masked) }
    }
}

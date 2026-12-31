package com.nuvio.mpvbridge

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.nuvio.mpvbridge.ui.BridgeApp
import com.nuvio.mpvbridge.ui.NuvioBridgeTheme

class MainActivity : ComponentActivity() {

    private val viewModel: BridgeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)

        setContent {
            NuvioBridgeTheme {
                val state by viewModel.state.collectAsState()
                BridgeApp(state = state, viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val stream = IntentReceiver.parse(intent) ?: return
        viewModel.handleStream(stream)
    }
}

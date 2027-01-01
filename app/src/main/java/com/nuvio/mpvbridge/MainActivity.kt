package com.nuvio.mpvbridge

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.nuvio.mpvbridge.player.MpvController
import com.nuvio.mpvbridge.ui.HomeScreen
import com.nuvio.mpvbridge.ui.NuvioBridgeTheme
import com.nuvio.mpvbridge.ui.PlayerScreen

class MainActivity : ComponentActivity() {

    private var incoming by mutableStateOf<ReceivedStream?>(null)
    private var sessionId by mutableLongStateOf(0L)
    private var controller: MpvController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()

        val stream = IntentReceiver.parse(intent)
        if (stream != null) {
            ensureController()
            incoming = stream
            sessionId++
        }

        setContent {
            NuvioBridgeTheme {
                val streamNow = incoming
                if (streamNow == null) {
                    HomeScreen()
                } else {
                    val ctrl = controller
                    if (ctrl != null) {
                        PlayerScreen(
                            stream = streamNow,
                            sessionId = sessionId,
                            controller = ctrl,
                            onExit = { finish() }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val stream = IntentReceiver.parse(intent) ?: return
        ensureController()
        incoming = stream
        sessionId++
        hideSystemBars()
    }

    private fun ensureController() {
        if (controller == null) controller = MpvController(applicationContext)
    }

    override fun onStart() {
        super.onStart()
        hideSystemBars()
    }

    override fun onStop() {
        super.onStop()
        controller?.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        controller?.release()
        controller = null
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

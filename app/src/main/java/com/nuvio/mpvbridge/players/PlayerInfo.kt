package com.nuvio.mpvbridge.players

data class PlayerInfo(
    val packageName: String,
    val label: String,
    val isMpv: Boolean,
    val canReceiveIntent: Boolean,
    val detectionMethod: String = "INTENT",
    val intentAction: String = "android.intent.action.VIEW",
    val intentMimeType: String = "video/*"
)

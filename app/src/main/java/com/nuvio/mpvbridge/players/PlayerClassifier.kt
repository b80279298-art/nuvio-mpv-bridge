package com.nuvio.mpvbridge.players

data class RawPlayer(
    val packageName: String,
    val label: String,
    val declaresIntent: Boolean
)

class PlayerClassifier {

    private val knownMpvPackages = setOf(
        "is.xyz.mpv",
        "org.mpv.android",
        "com.mpv.ex",
        "com.mpv.nova",
        "com.mpvnova",
        "com.mmpv.player",
        "app.mpv.android",
        "com.mpv.android"
    )

    private val mpvHints = listOf("mpv", "mpv∞", "mpvnova", "mpvex")

    fun knownPackages(): Set<String> = knownMpvPackages

    fun isKnownMpvPackage(packageName: String): Boolean =
        knownMpvPackages.contains(packageName.lowercase())

    fun looksLikeMpv(packageName: String, label: String): Boolean {
        if (isKnownMpvPackage(packageName)) return true
        val pkg = packageName.lowercase()
        val lbl = label.lowercase()
        return mpvHints.any { hint -> lbl.contains(hint) || pkg.contains(hint) }
    }

    fun classify(raw: RawPlayer): PlayerInfo? {
        if (raw.packageName.isBlank()) return null
        val mpv = looksLikeMpv(raw.packageName, raw.label)
        val known = isKnownMpvPackage(raw.packageName)
        if (!raw.declaresIntent && !known) return null
        return PlayerInfo(
            packageName = raw.packageName,
            label = raw.label.ifBlank { raw.packageName },
            isMpv = mpv,
            canReceiveIntent = raw.declaresIntent,
            detectionMethod = if (raw.declaresIntent) "INTENT" else "KNOWN_PACKAGE"
        )
    }

    fun classifyAll(rawPlayers: List<RawPlayer>): List<PlayerInfo> =
        rawPlayers.mapNotNull { classify(it) }
            .distinctBy { it.packageName }
            .sortedWith(
                compareBy<PlayerInfo> { !it.isMpv }
                    .thenBy { !it.canReceiveIntent }
                    .thenBy { it.label.lowercase() }
            )
}

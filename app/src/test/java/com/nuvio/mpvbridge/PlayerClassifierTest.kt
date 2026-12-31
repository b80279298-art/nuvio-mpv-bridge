package com.nuvio.mpvbridge

import com.nuvio.mpvbridge.players.PlayerClassifier
import com.nuvio.mpvbridge.players.RawPlayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerClassifierTest {

    private val classifier = PlayerClassifier()

    @Test
    fun installedMpvIsDetectedAsMpvCompatible() {
        val player = classifier.classify(RawPlayer("is.xyz.mpv", "mpv", true))

        assertNotNull(player)
        assertTrue(player!!.isMpv)
        assertTrue(player.canReceiveIntent)
        assertEquals("INTENT", player.detectionMethod)
    }

    @Test
    fun noPlayersInstalledYieldsEmptyList() {
        assertTrue(classifier.classifyAll(emptyList()).isEmpty())
    }

    @Test
    fun unrelatedAppWithoutIntentFilterIsNotListed() {
        assertNull(classifier.classify(RawPlayer("com.example.notes", "Notas", false)))
    }

    @Test
    fun multipleMpvPlayersAreAllListed() {
        val list = classifier.classifyAll(
            listOf(
                RawPlayer("is.xyz.mpv", "mpv", true),
                RawPlayer("com.mpv.nova", "mpvNova", true),
                RawPlayer("com.mpv.ex", "mpvEx", true)
            )
        )

        assertEquals(3, list.size)
        assertTrue(list.all { it.isMpv })
        assertEquals(listOf("mpv", "mpvEx", "mpvNova"), list.map { it.label })
    }

    @Test
    fun knownMpvPackageWithoutIntentFilterUsesAlternativeMethod() {
        val player = classifier.classify(RawPlayer("is.xyz.mpv", "mpv", false))

        assertNotNull(player)
        assertTrue(player!!.isMpv)
        assertFalse(player.canReceiveIntent)
        assertEquals("KNOWN_PACKAGE", player.detectionMethod)
    }

    @Test
    fun genericVideoPlayerIsListedButNotMarkedAsMpv() {
        val player = classifier.classify(RawPlayer("com.example.vlc", "VLC", true))

        assertNotNull(player)
        assertFalse(player!!.isMpv)
        assertTrue(player.canReceiveIntent)
    }

    @Test
    fun playerWithMpvInLabelIsDetectedByHeuristic() {
        val player = classifier.classify(RawPlayer("com.some.vendor.player", "MPV∞ Player", true))

        assertNotNull(player)
        assertTrue(player!!.isMpv)
    }
}

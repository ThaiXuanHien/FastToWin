package com.hienthai.fastowin.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSData
import platform.Foundation.dataWithBytes

/** AVAudioPlayer per play (they are tiny), following the device's silent switch like other app sounds. */
@OptIn(ExperimentalForeignApi::class)
private class IosWheelSoundPlayer : WheelSoundPlayer {
    private val clips = mutableMapOf<WheelSound, NSData>()
    private val playing = ArrayDeque<AVAudioPlayer>()
    var enabled = true

    suspend fun load() {
        for ((sound, bytes) in loadWheelSounds()) {
            clips[sound] = bytes.usePinned { NSData.dataWithBytes(it.addressOf(0), bytes.size.toULong()) }
        }
    }

    override fun play(sound: WheelSound) {
        if (!enabled) return
        val data = clips[sound] ?: return
        val player = AVAudioPlayer(data = data, error = null)
        player.volume = if (sound == WheelSound.TICK) 0.55f else 0.9f
        player.prepareToPlay()
        player.play()
        // Keep a reference until the clip has had time to finish.
        playing.addLast(player)
        while (playing.size > 8) playing.removeFirst()
    }
}

@Composable
actual fun rememberWheelSoundPlayer(enabled: Boolean): WheelSoundPlayer {
    val player = remember { IosWheelSoundPlayer() }
    player.enabled = enabled
    LaunchedEffect(player) { player.load() }
    return player
}

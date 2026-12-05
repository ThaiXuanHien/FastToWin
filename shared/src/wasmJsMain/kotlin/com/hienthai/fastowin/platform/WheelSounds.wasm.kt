@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.hienthai.fastowin.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember

/** WebAudio buffers built from the bundled WAV samples, sharing the game's AudioContext. */
private class WebWheelSoundPlayer : WheelSoundPlayer {
    private val loaded = mutableSetOf<WheelSound>()
    var enabled = true

    suspend fun load() {
        for ((sound, bytes) in loadWheelSounds()) {
            val (samples, rate) = parsePcm16Wav(bytes) ?: continue
            val floats = JsFloatSamples(samples.size)
            samples.forEachIndexed { i, value -> floats.set(i, value / 32768.0) }
            registerWheelClip(sound.name, floats.array, rate)
            loaded += sound
        }
    }

    override fun play(sound: WheelSound) {
        if (!enabled || sound !in loaded) return
        playWheelClip(sound.name, if (sound == WheelSound.TICK) 0.55 else 0.9)
    }
}

private class JsFloatSamples(size: Int) {
    val array: JsAny = newFloat32Array(size)
    fun set(index: Int, value: Double) = setFloat32(array, index, value)
}

private fun newFloat32Array(size: Int): JsAny = js("new Float32Array(size)")
private fun setFloat32(array: JsAny, index: Int, value: Double): Unit = js("{ array[index] = value; }")

private fun registerWheelClip(name: String, samples: JsAny, rate: Int): Unit = js(
    """
    {
        const AudioContextClass = window.AudioContext || window.webkitAudioContext;
        if (!AudioContextClass) return;
        const context = window.__fastToWinAudioContext || (window.__fastToWinAudioContext = new AudioContextClass());
        const buffer = context.createBuffer(1, samples.length, rate);
        buffer.getChannelData(0).set(samples);
        (window.__fastToWinWheelClips || (window.__fastToWinWheelClips = {}))[name] = buffer;
    }
    """
)

private fun playWheelClip(name: String, volume: Double): Unit = js(
    """
    {
        const context = window.__fastToWinAudioContext;
        const buffer = window.__fastToWinWheelClips && window.__fastToWinWheelClips[name];
        if (!context || !buffer) return;
        const play = () => {
            const source = context.createBufferSource();
            const gain = context.createGain();
            gain.gain.value = volume;
            source.buffer = buffer;
            source.connect(gain);
            gain.connect(context.destination);
            source.start();
        };
        if (context.state === 'suspended') context.resume().then(play).catch(() => {}); else play();
    }
    """
)

@Composable
actual fun rememberWheelSoundPlayer(enabled: Boolean): WheelSoundPlayer {
    val player = remember { WebWheelSoundPlayer() }
    player.enabled = enabled
    LaunchedEffect(player) { player.load() }
    return player
}

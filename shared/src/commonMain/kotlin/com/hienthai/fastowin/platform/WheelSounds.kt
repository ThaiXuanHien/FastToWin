package com.hienthai.fastowin.platform

import androidx.compose.runtime.Composable
import com.hienthai.fastowin.resources.Res

/** Lucky wheel sounds (issue #189), synthesized for the game in docs/design/lucky-wheel/src/wheel-sound.mjs. */
enum class WheelSound(val path: String) {
    TICK("files/sounds/wheel_tick.wav"),
    WIN("files/sounds/wheel_win.wav"),
    JACKPOT("files/sounds/wheel_jackpot.wav")
}

/** Plays short bundled WAV clips; overlapping plays are allowed (ticks follow each other quickly). */
interface WheelSoundPlayer {
    fun play(sound: WheelSound)
}

object SilentWheelSoundPlayer : WheelSoundPlayer {
    override fun play(sound: WheelSound) = Unit
}

/** Reads every clip from the bundled resources; a missing clip is skipped. */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
internal suspend fun loadWheelSounds(): Map<WheelSound, ByteArray> = WheelSound.entries.mapNotNull { sound ->
    runCatching { sound to Res.readBytes(sound.path) }.getOrNull()
}.toMap()

/** 16-bit PCM samples and sample rate of a canonical WAV file, or null for anything else. */
internal fun parsePcm16Wav(bytes: ByteArray): Pair<ShortArray, Int>? {
    fun int(at: Int) = (bytes[at].toInt() and 0xff) or ((bytes[at + 1].toInt() and 0xff) shl 8) or
        ((bytes[at + 2].toInt() and 0xff) shl 16) or ((bytes[at + 3].toInt() and 0xff) shl 24)
    fun short(at: Int) = (bytes[at].toInt() and 0xff) or ((bytes[at + 1].toInt() and 0xff) shl 8)
    if (bytes.size < 44 || bytes.decodeToString(0, 4) != "RIFF" || bytes.decodeToString(8, 12) != "WAVE") return null
    var at = 12
    var rate = 0; var bits = 0; var channels = 0
    while (at + 8 <= bytes.size) {
        val id = bytes.decodeToString(at, at + 4)
        val size = int(at + 4)
        val body = at + 8
        if (size < 0 || body + size > bytes.size) return null
        when (id) {
            "fmt " -> { if (short(body) != 1) return null; channels = short(body + 2); rate = int(body + 4); bits = short(body + 14) }
            "data" -> {
                if (bits != 16 || channels != 1 || rate <= 0) return null
                return ShortArray(size / 2) { i -> short(body + i * 2).toShort() } to rate
            }
        }
        at = body + size + (size and 1)
    }
    return null
}

@Composable
expect fun rememberWheelSoundPlayer(enabled: Boolean): WheelSoundPlayer

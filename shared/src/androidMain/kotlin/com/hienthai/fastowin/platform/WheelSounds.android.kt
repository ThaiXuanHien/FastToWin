package com.hienthai.fastowin.platform

import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** SoundPool mixes the quick ticks and the result jingle; clips are copied to the cache once to be loadable. */
private class AndroidWheelSoundPlayer(private val cacheDir: File) : WheelSoundPlayer {
    private val pool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private val ids = mutableMapOf<WheelSound, Int>()
    @Volatile var enabled = true

    suspend fun load() {
        val clips = loadWheelSounds()
        withContext(Dispatchers.IO) {
            for ((sound, bytes) in clips) {
                val file = File(cacheDir, "lucky_wheel_${sound.name.lowercase()}.wav")
                runCatching { if (!file.exists() || file.length() != bytes.size.toLong()) file.writeBytes(bytes) }
                    .onSuccess { ids[sound] = pool.load(file.absolutePath, 1) }
            }
        }
    }

    override fun play(sound: WheelSound) {
        if (!enabled) return
        val id = ids[sound] ?: return
        val volume = if (sound == WheelSound.TICK) 0.55f else 0.9f
        pool.play(id, volume, volume, if (sound == WheelSound.TICK) 0 else 1, 0, 1f)
    }

    fun release() = pool.release()
}

@Composable
actual fun rememberWheelSoundPlayer(enabled: Boolean): WheelSoundPlayer {
    val context = LocalContext.current
    val player = remember(context) { AndroidWheelSoundPlayer(context.applicationContext.cacheDir) }
    player.enabled = enabled
    LaunchedEffect(player) { player.load() }
    DisposableEffect(player) { onDispose(player::release) }
    return player
}

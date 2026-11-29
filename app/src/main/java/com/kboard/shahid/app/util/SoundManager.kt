package com.kboard.shahid.app.util

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.kboard.shahid.app.data.preferences.SoundPack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundManager(private val context: Context, scope: CoroutineScope) {

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val soundIds = mutableMapOf<Pair<SoundPack, Boolean>, Int>()
    @Volatile
    private var isReady = false

    init {
        scope.launch(Dispatchers.IO) {
            try {
                val dir = File(context.cacheDir, "kboard_sounds").apply { mkdirs() }
                for (pack in SoundPack.entries) {
                    val normalFile = File(dir, "${pack.name.lowercase()}_normal.wav")
                    val specialFile = File(dir, "${pack.name.lowercase()}_special.wav")
                    if (!normalFile.exists()) normalFile.writeBytes(synthesizeWav(pack, false))
                    if (!specialFile.exists()) specialFile.writeBytes(synthesizeWav(pack, true))
                    soundIds[pack to false] = soundPool.load(normalFile.absolutePath, 1)
                    soundIds[pack to true] = soundPool.load(specialFile.absolutePath, 1)
                }
                isReady = true
            } catch (_: Exception) {
                isReady = false
            }
        }
    }

    fun playClick(enabled: Boolean, pack: SoundPack, volume: Float, isSpecialKey: Boolean = false) {
        if (!enabled || !isReady || volume <= 0.01f) return
        val id = soundIds[pack to isSpecialKey] ?: return
        val v = volume.coerceIn(0f, 1f)
        soundPool.play(id, v, v, 1, 0, 1.0f)
    }

    private fun synthesizeWav(pack: SoundPack, special: Boolean): ByteArray {
        val sampleRate = 22050
        val durationMs = when (pack) {
            SoundPack.DEFAULT -> if (special) 26 else 20
            SoundPack.TYPEWRITER -> if (special) 42 else 32
            SoundPack.SOFT -> if (special) 30 else 24
        }
        val numSamples = sampleRate * durationMs / 1000
        val pcm = ByteArray(numSamples * 2)
        var seed = if (special) 0x5A17 else 0x1337
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val env = when (pack) {
                SoundPack.DEFAULT -> exp(-t * 190.0)
                SoundPack.TYPEWRITER -> exp(-t * 140.0) + 0.35 * exp(-((t - 0.008).coerceAtLeast(0.0)) * 220.0)
                SoundPack.SOFT -> exp(-t * 120.0)
            }
            seed = (seed * 1103515245 + 12345) and 0x7FFFFFFF
            val noise = ((seed % 2000) / 1000.0) - 1.0
            val baseFreq = when (pack) {
                SoundPack.DEFAULT -> if (special) 620.0 else 860.0
                SoundPack.TYPEWRITER -> if (special) 1150.0 else 1680.0
                SoundPack.SOFT -> if (special) 310.0 else 420.0
            }
            val tone = when (pack) {
                SoundPack.DEFAULT -> 0.65 * sin(2 * PI * baseFreq * t) + 0.35 * noise
                SoundPack.TYPEWRITER -> 0.45 * sin(2 * PI * baseFreq * t) + 0.25 * sin(2 * PI * baseFreq * 2.1 * t) + 0.55 * noise
                SoundPack.SOFT -> 0.85 * sin(2 * PI * baseFreq * t) + 0.15 * noise
            }
            val sample = (tone * env * 22000.0).toInt().coerceIn(-32767, 32767)
            pcm[i * 2] = (sample and 0xFF).toByte()
            pcm[i * 2 + 1] = ((sample shr 8) and 0xFF).toByte()
        }
        return wrapPcmAsWav(pcm, sampleRate)
    }

    private fun wrapPcmAsWav(pcm: ByteArray, sampleRate: Int): ByteArray {
        val out = ByteArrayOutputStream(44 + pcm.size)
        val totalDataLen = pcm.size + 36
        val byteRate = sampleRate * 2
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }
        out.write("RIFF".toByteArray())
        writeIntLE(totalDataLen)
        out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray())
        writeIntLE(16)
        writeShortLE(1) // PCM
        writeShortLE(1) // mono
        writeIntLE(sampleRate)
        writeIntLE(byteRate)
        writeShortLE(2) // block align
        writeShortLE(16) // bits per sample
        out.write("data".toByteArray())
        writeIntLE(pcm.size)
        out.write(pcm)
        return out.toByteArray()
    }

    fun release() {
        soundPool.release()
    }
}

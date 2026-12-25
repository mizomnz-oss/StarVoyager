package com.starvoyager.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural sound effects using SoundPool + synthesized in-cache WAVs.
 * Requires zero external audio files and zero permissions.
 */
class SoundEngine(context: Context) {
    private val soundPool: SoundPool
    private val laserId: Int
    private val missileId: Int
    private val explosionId: Int
    private val hitId: Int
    private val pickupId: Int
    private val beepId: Int
    private val bossAlertId: Int

    @Volatile
    var isMuted: Boolean = false

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(10)
            .setAudioAttributes(attrs)
            .build()

        val cacheDir = File(context.cacheDir, "sfx").apply { mkdirs() }

        laserId = loadSynth(cacheDir, "laser.wav") { i, total, sr ->
            val t = i.toFloat() / sr
            val progress = i.toFloat() / total
            val freq = 1150f - 820f * progress
            val env = (1f - progress) * (1f - progress)
            sin(2.0 * PI * freq * t).toFloat() * env * 0.45f
        }

        missileId = loadSynth(cacheDir, "missile.wav", durationMs = 190) { i, total, sr ->
            val t = i.toFloat() / sr
            val progress = i.toFloat() / total
            val freq = 320f + 260f * progress
            val env = (1f - progress)
            val noise = (Random.nextFloat() * 2f - 1f) * 0.25f
            (sin(2.0 * PI * freq * t).toFloat() * 0.55f + noise) * env * 0.5f
        }

        explosionId = loadSynth(cacheDir, "explosion.wav", durationMs = 340) { i, total, sr ->
            val t = i.toFloat() / sr
            val progress = i.toFloat() / total
            val env = exp((-5.5f * progress).toDouble()).toFloat()
            val rumble = sin(2.0 * PI * (95.0 - 55.0 * progress) * t).toFloat() * 0.45f
            val noise = (Random.nextFloat() * 2f - 1f) * 0.65f
            (rumble + noise) * env * 0.7f
        }

        hitId = loadSynth(cacheDir, "hit.wav", durationMs = 120) { i, total, sr ->
            val t = i.toFloat() / sr
            val progress = i.toFloat() / total
            val env = (1f - progress) * (1f - progress)
            val tone = sin(2.0 * PI * (180.0 - 90.0 * progress) * t).toFloat()
            val noise = (Random.nextFloat() * 2f - 1f) * 0.35f
            (tone * 0.6f + noise) * env * 0.55f
        }

        pickupId = loadSynth(cacheDir, "pickup.wav", durationMs = 220) { i, total, sr ->
            val t = i.toFloat() / sr
            val progress = i.toFloat() / total
            val freq = if (progress < 0.5f) 660f else 990f
            val env = (1f - progress * 0.7f)
            sin(2.0 * PI * freq * t).toFloat() * env * 0.45f
        }

        beepId = loadSynth(cacheDir, "beep.wav", durationMs = 75) { i, total, sr ->
            val t = i.toFloat() / sr
            val progress = i.toFloat() / total
            val env = 1f - progress
            sin(2.0 * PI * 880.0 * t).toFloat() * env * 0.4f
        }

        bossAlertId = loadSynth(cacheDir, "boss_alert.wav", durationMs = 420) { i, total, sr ->
            val t = i.toFloat() / sr
            val progress = i.toFloat() / total
            val pulse = if ((progress * 4f).toInt() % 2 == 0) 1f else 0.35f
            val freq = 220f + 110f * sin(2.0 * PI * 4.0 * t).toFloat()
            sin(2.0 * PI * freq * t).toFloat() * pulse * (1f - progress * 0.4f) * 0.55f
        }
    }

    private fun loadSynth(
        dir: File,
        filename: String,
        durationMs: Int = 95,
        sampleRate: Int = 22050,
        generator: (index: Int, totalSamples: Int, sampleRate: Int) -> Float
    ): Int {
        val file = File(dir, filename)
        val totalSamples = (sampleRate * durationMs) / 1000
        val pcmBytes = ByteArray(totalSamples * 2)
        for (i in 0 until totalSamples) {
            val sample = generator(i, totalSamples, sampleRate).coerceIn(-1f, 1f)
            val s16 = (sample * 32767f).toInt()
            pcmBytes[i * 2] = (s16 and 0xFF).toByte()
            pcmBytes[i * 2 + 1] = ((s16 shr 8) and 0xFF).toByte()
        }
        writeWav(file, pcmBytes, sampleRate)
        return soundPool.load(file.absolutePath, 1)
    }

    private fun writeWav(file: File, pcmData: ByteArray, sampleRate: Int) {
        val totalDataLen = pcmData.size + 36
        val byteRate = sampleRate * 2
        val header = ByteArray(44)
        // RIFF
        header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
        writeIntLE(header, 4, totalDataLen)
        header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
        // fmt
        header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
        writeIntLE(header, 16, 16)
        writeShortLE(header, 20, 1) // PCM
        writeShortLE(header, 22, 1) // Mono
        writeIntLE(header, 24, sampleRate)
        writeIntLE(header, 28, byteRate)
        writeShortLE(header, 32, 2) // Block align
        writeShortLE(header, 34, 16) // Bits per sample
        // data
        header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
        writeIntLE(header, 40, pcmData.size)

        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(pcmData)
        }
    }

    private fun writeIntLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value shr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }

    private fun writeShortLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
    }

    fun playLaser() = play(laserId, 0.55f)
    fun playMissile() = play(missileId, 0.65f)
    fun playExplosion() = play(explosionId, 0.85f)
    fun playHit() = play(hitId, 0.7f)
    fun playPickup() = play(pickupId, 0.75f)
    fun playBeep() = play(beepId, 0.6f)
    fun playBossAlert() = play(bossAlertId, 0.9f)

    private fun play(soundId: Int, volume: Float) {
        if (!isMuted && soundId != 0) {
            soundPool.play(soundId, volume, volume, 1, 0, 1f)
        }
    }

    fun toggleMute(): Boolean {
        isMuted = !isMuted
        if (!isMuted) playBeep()
        return isMuted
    }

    fun release() {
        soundPool.release()
    }
}

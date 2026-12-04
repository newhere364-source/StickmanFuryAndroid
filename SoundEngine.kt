package com.stickmanfury.game.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural 16-bit PCM sound effects synthesizer using AudioTrack.
 * Produces crisp arcade SFX with zero external audio assets required.
 */
class SoundEngine {

    var muted: Boolean = false

    private val sampleRate = 22050
    private val executor = Executors.newSingleThreadExecutor()

    private val punchSamples = synthesizeImpact(durationSec = 0.08f, startFreq = 190f, endFreq = 55f, noiseMix = 0.35f)
    private val heavyHitSamples = synthesizeImpact(durationSec = 0.14f, startFreq = 140f, endFreq = 38f, noiseMix = 0.55f)
    private val slashSamples = synthesizeSweep(durationSec = 0.10f, startFreq = 950f, endFreq = 260f, noiseMix = 0.45f)
    private val pistolSamples = synthesizeImpact(durationSec = 0.11f, startFreq = 520f, endFreq = 90f, noiseMix = 0.75f)
    private val shotgunSamples = synthesizeImpact(durationSec = 0.20f, startFreq = 320f, endFreq = 45f, noiseMix = 0.88f)
    private val jumpSamples = synthesizeSweep(durationSec = 0.11f, startFreq = 220f, endFreq = 520f, noiseMix = 0.05f)
    private val dashSamples = synthesizeSweep(durationSec = 0.09f, startFreq = 480f, endFreq = 160f, noiseMix = 0.6f)
    private val coinSamples = synthesizeTonePair(f1 = 987.77f, f2 = 1318.51f, durationSec = 0.14f)
    private val rageSamples = synthesizeSweep(durationSec = 0.32f, startFreq = 160f, endFreq = 880f, noiseMix = 0.2f)

    fun playPunch() = play(punchSamples)
    fun playHeavyHit() = play(heavyHitSamples)
    fun playSlash() = play(slashSamples)
    fun playPistol() = play(pistolSamples)
    fun playShotgun() = play(shotgunSamples)
    fun playJump() = play(jumpSamples)
    fun playDash() = play(dashSamples)
    fun playCoin() = play(coinSamples)
    fun playRage() = play(rageSamples)

    private fun play(samples: ShortArray) {
        if (muted) return
        executor.execute {
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep((samples.size * 1000L) / sampleRate + 25L)
                track.release()
            } catch (_: Throwable) {
                // Ignore audio hardware hiccups on emulators or background transitions
            }
        }
    }

    private fun synthesizeImpact(
        durationSec: Float,
        startFreq: Float,
        endFreq: Float,
        noiseMix: Float
    ): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = startFreq + (endFreq - startFreq) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 6.5).toFloat()
            val tone = sin(phase).toFloat()
            val noise = Random.nextFloat() * 2f - 1f
            val mixed = (tone * (1f - noiseMix) + noise * noiseMix) * env * 0.65f
            out[i] = (mixed.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeSweep(
        durationSec: Float,
        startFreq: Float,
        endFreq: Float,
        noiseMix: Float
    ): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = startFreq + (endFreq - startFreq) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = (1f - t) * (1f - t)
            val tone = sin(phase).toFloat()
            val noise = Random.nextFloat() * 2f - 1f
            val mixed = (tone * (1f - noiseMix) + noise * noiseMix) * env * 0.55f
            out[i] = (mixed.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeTonePair(f1: Float, f2: Float, durationSec: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = if (t < 0.42f) f1 else f2
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 3.5).toFloat()
            val sample = sin(phase).toFloat() * env * 0.45f
            out[i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}

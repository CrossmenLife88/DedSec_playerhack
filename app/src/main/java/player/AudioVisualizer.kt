package com.example.dedsec_playerhack.player

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// Live, thread-safe home for the current equalizer bar levels (0f..1f each).
// Written from the playback/audio thread by VisualizerAudioProcessor, read
// from Compose UI (both the full player and the optional mini-player strip).
object AudioVisualizerData {
    const val BAR_COUNT = 20
    var barLevels = mutableStateOf(FloatArray(BAR_COUNT))
}

// cava-like bar frequencies: log-spaced from bass to treble.
private fun buildBandFrequencies(count: Int): FloatArray {
    val minFreq = 60.0
    val maxFreq = 8000.0
    return FloatArray(count) { i ->
        val t = i.toDouble() / (count - 1).toDouble()
        (minFreq * Math.pow(maxFreq / minFreq, t)).toFloat()
    }
}

/**
 * Analyzes the real decoded PCM audio as it flows through ExoPlayer's audio
 * pipeline — audio itself passes through completely unchanged, this only
 * reads it. No RECORD_AUDIO permission needed, since we never capture
 * anything from the device's audio output, only our own decoded stream.
 *
 * Uses the Goertzel algorithm per target frequency instead of a full FFT —
 * cheap, and exactly what a fixed set of visualizer bars needs.
 */
class VisualizerAudioProcessor : BaseAudioProcessor() {

    private val bandFrequencies = buildBandFrequencies(AudioVisualizerData.BAR_COUNT)
    private val sampleWindow = 1024

    private var sampleRateHz = 0
    private var channelCount = 1
    private val monoSamples = ShortArray(sampleWindow)
    private var monoFill = 0

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        sampleRateHz = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount.coerceAtLeast(1)
        monoFill = 0
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        analyze(inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN))

        val outputBuffer = replaceOutputBuffer(remaining)
        outputBuffer.put(inputBuffer)
        outputBuffer.flip()
    }

    private fun analyze(buffer: ByteBuffer) {
        val bytesPerFrame = 2 * channelCount
        val frameCount = buffer.remaining() / bytesPerFrame

        for (i in 0 until frameCount) {
            var sum = 0
            for (c in 0 until channelCount) {
                sum += buffer.getShort(buffer.position() + i * bytesPerFrame + c * 2)
            }
            monoSamples[monoFill] = (sum / channelCount).toShort()
            monoFill++

            if (monoFill >= sampleWindow) {
                computeBars(monoSamples)
                monoFill = 0
            }
        }
    }

    private fun computeBars(window: ShortArray) {
        if (sampleRateHz <= 0) return
        val levels = FloatArray(AudioVisualizerData.BAR_COUNT)
        for (b in levels.indices) {
            levels[b] = goertzelMagnitude(window, bandFrequencies[b], sampleRateHz)
        }
        val maxLevel = levels.maxOrNull()?.takeIf { it > 1f } ?: 1f
        for (b in levels.indices) {
            levels[b] = (levels[b] / maxLevel).coerceIn(0f, 1f)
        }
        AudioVisualizerData.barLevels.value = levels
    }

    private fun goertzelMagnitude(samples: ShortArray, targetFreq: Float, sampleRate: Int): Float {
        val n = samples.size
        val k = (0.5 + (n * targetFreq) / sampleRate).toInt()
        val omega = (2.0 * PI * k) / n
        val coeff = 2.0 * cos(omega)
        var q1 = 0.0
        var q2 = 0.0
        for (sample in samples) {
            val q0 = coeff * q1 - q2 + sample.toDouble()
            q2 = q1
            q1 = q0
        }
        val real = q1 - q2 * cos(omega)
        val imag = q2 * sin(omega)
        return (sqrt(real * real + imag * imag) / n).toFloat()
    }

    override fun onReset() {
        monoFill = 0
        AudioVisualizerData.barLevels.value = FloatArray(AudioVisualizerData.BAR_COUNT)
    }
}

/**
 * Drop-in replacement for DefaultRenderersFactory that inserts
 * VisualizerAudioProcessor into ExoPlayer's audio sink pipeline.
 */
class VisualizerRenderersFactory(context: Context) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean
    ): AudioSink {
        return DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioProcessorChain(
                DefaultAudioSink.DefaultAudioProcessorChain(VisualizerAudioProcessor())
            )
            .build()
    }
}
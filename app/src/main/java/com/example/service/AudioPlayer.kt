package com.example.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.sin

class AudioPlayer(private val context: Context) {
    private val TAG = "AudioPlayer"
    private var mediaPlayer: MediaPlayer? = null
    private var audioTrack: AudioTrack? = null
    private var synthJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Default)

    /**
     * Plays a real recorded file from disk
     */
    fun playAudioFile(file: File, onCompletion: () -> Unit) {
        stopAll()
        mediaPlayer = MediaPlayer().apply {
            try {
                setDataSource(file.absolutePath)
                prepare()
                start()
                setOnCompletionListener {
                    onCompletion()
                    stopAll()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Playback of file failed", e)
                onCompletion()
            }
        }
    }

    /**
     * Synthesizes and plays a modern, beautiful rhythmic ambient soundscape melody 
     * in real-time based on a Preset ID to simulate premium audio posts!
     */
    fun playPresetSynth(presetId: String, durationSec: Int, onProgress: (progress: Float) -> Unit, onCompletion: () -> Unit) {
        stopAll()

        // Configure audio output
        val sampleRate = 22050
        val minBufferSize = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        try {
            audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            audioTrack?.play()
        } catch (e: Exception) {
            Log.e(TAG, "AudioTrack init failed, falling back to pure silent timer", e)
        }

        synthJob = scope.launch {
            val totalSamples = sampleRate * durationSec
            val buffer = ShortArray(1024)
            var currentSample = 0
            
            // Choose nice warm analog-sounding scale frequencies based on preset ID
            val scale = when (presetId) {
                "preset_1" -> doubleArrayOf(261.63, 311.13, 349.23, 392.00) // C minor pentatonic warm
                "preset_2" -> doubleArrayOf(196.00, 220.00, 293.66, 329.63) // Ambient Zen chords G
                else -> doubleArrayOf(220.00, 277.18, 329.63, 440.00)       // A major relaxing
            }

            var tick = 0
            while (currentSample < totalSamples && synthJob?.isActive == true) {
                val progress = currentSample.toFloat() / totalSamples
                launch(Dispatchers.Main) {
                    onProgress(progress)
                }

                // Generates soothing synth waves
                val noteIdx = (currentSample / (sampleRate * 0.4)).toInt() % scale.size
                val baseFreq = scale[noteIdx]
                val subFreq = baseFreq / 2.0 // Warm deep sub bass

                for (i in buffer.indices) {
                    val sampleIdx = currentSample + i
                    val t = sampleIdx.toDouble() / sampleRate
                    
                    // Simple synthesized FM/Sub Sine wave with envelope decay
                    val envelope = 1.0 - ((sampleIdx % (sampleRate * 0.4)) / (sampleRate * 0.4))
                    val sineVal = sin(2.0 * Math.PI * baseFreq * t) + 0.5 * sin(2.0 * Math.PI * subFreq * t)
                    
                    // Add a third harmonic melody note for air
                    val airVal = if (sampleIdx % (sampleRate * 1.6) < sampleRate * 0.8) {
                        0.3 * sin(2.0 * Math.PI * (scale[(noteIdx + 2) % scale.size] * 2.0) * t)
                    } else 0.0

                    val combined = (sineVal + airVal) * envelope * 0.22
                    buffer[i] = (combined * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }

                try {
                    audioTrack?.write(buffer, 0, buffer.size)
                } catch (e: Exception) {
                    // Audio track closed or inactive
                    break
                }

                currentSample += buffer.size
                tick++
                // Tiny throttling to protect CPU
                delay(15) 
            }

            // Finished!
            launch(Dispatchers.Main) {
                onCompletion()
                stopAll()
            }
        }
    }

    /**
     * Stop any playing audio player or active synth tracks
     */
    fun stopAll() {
        try {
            mediaPlayer?.apply {
                if (isPlaying) {
                    stop()
                }
                release()
            }
        } catch (e: Exception) {
            Log.e(TAG, "MediaPlayer stop failed", e)
        }
        mediaPlayer = null

        synthJob?.cancel()
        synthJob = null

        try {
            audioTrack?.apply {
                stop()
                release()
            }
        } catch (e: Exception) {
            Log.e(TAG, "AudioTrack stop failed", e)
        }
        audioTrack = null
    }

    fun isPlaying(): Boolean {
        return mediaPlayer?.isPlaying == true || synthJob?.isActive == true
    }
}

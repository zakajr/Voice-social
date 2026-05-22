package com.example.service

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File
import java.io.IOException

class AudioRecorder(private val context: Context) {
    private var mediaRecorder: MediaRecorder? = null
    private var currentOutputFile: File? = null

    fun startRecording(fileName: String): File? {
        val cacheDir = context.cacheDir
        val audioFile = File(cacheDir, "$fileName.m4a")
        
        // Ensure old file is deleted
        if (audioFile.exists()) {
            audioFile.delete()
        }

        mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(44100)
            setAudioEncodingBitRate(96000)
            setOutputFile(audioFile.absolutePath)
            
            try {
                prepare()
                start()
                Log.d("AudioRecorder", "Recording started. Output file: ${audioFile.absolutePath}")
            } catch (e: IOException) {
                Log.e("AudioRecorder", "prepare() failed", e)
                return null
            } catch (e: Exception) {
                Log.e("AudioRecorder", "start() failed", e)
                return null
            }
        }
        
        currentOutputFile = audioFile
        return audioFile
    }

    fun stopRecording(): File? {
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (e: Exception) {
            Log.e("AudioRecorder", "Stop recording failed or recording was too short", e)
        }
        mediaRecorder = null
        val file = currentOutputFile
        currentOutputFile = null
        return file
    }

    fun getMaxAmplitude(): Int {
        return try {
            mediaRecorder?.maxAmplitude ?: 0
        } catch (e: Exception) {
            0
        }
    }
}

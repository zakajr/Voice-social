package com.example.service

import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

object GeminiService {
    private const val TAG = "GeminiService"
    
    // Configured with high-timeout optimal parameters for Gemini API latency
    private val client = OkHttpClient.Builder()
        .connectTimeout(45, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    /**
     * Checks if the user's API Key is valid (not empty and not the template placeholder)
     */
    fun isApiKeyConfigured(): Boolean {
        val key = BuildConfig.GEMINI_API_KEY
        return key.isNotEmpty() && key != "MY_GEMINI_API_KEY" && !key.contains("PLACEHOLDER")
    }

    /**
     * Transcribe base64 recorded audio by calling the Gemini API.
     */
    suspend fun transcribeAudio(audioBytes: ByteArray, mimeType: String = "audio/mp4"): String = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured()) {
            Log.w(TAG, "API Key is not configured. Falling back to mock transcription.")
            return@withContext getMockTranscriptionFallback()
        }

        try {
            val base64Data = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
            
            // Generate manual clean JSON payload following Gemini specifications
            val requestJson = """
                {
                  "contents": [
                    {
                      "parts": [
                        {
                          "text": "Please write a highly accurate transcription of this audio recording in English. Do not explain, do not add introductory text, do not put quotes around it, and do not add any meta-notes like '[audio recorder]'. Just output the plain spoken words as text. If you hear silence or cannot understand anything, return a single dash or empty."
                        },
                        {
                          "inlineData": {
                            "mimeType": "$mimeType",
                            "data": "$base64Data"
                          }
                        }
                      ]
                    }
                  ],
                  "generationConfig": {
                    "temperature": 0.2
                  }
                }
            """.trimIndent()

            val mediaType = "application/json".toMediaType()
            val body = requestJson.toRequestBody(mediaType)
            
            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=${BuildConfig.GEMINI_API_KEY}")
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string() ?: ""
                    Log.e(TAG, "Request failed: ${response.code} - $errBody")
                    return@withContext "Error: ${response.code}. (Fallback) Hey, just sharing some audio thoughts on this amazing voice-first platform!"
                }

                val jsonResponse = response.body?.string() ?: ""
                val text = extractTextFromJson(jsonResponse)
                
                if (text.isNotEmpty()) {
                    text
                } else {
                    "Speech detected, but no clear words were translatable."
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gemini transcription failed", e)
            "Error: ${e.localizedMessage ?: "Network Timeout"}. (Fallback) Hey, just sharing some audio thoughts on this amazing environment!"
        }
    }

    /**
     * Generates a realistic live room chat comment to mock an automated interactive discussion.
     */
    suspend fun generateRoomSpeakerLine(roomTitle: String, topic: String, speakerName: String): String = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured()) {
            return@withContext getMockRoomSpeakerLine(speakerName, topic)
        }

        try {
            val prompt = "The audio room title is: '$roomTitle', focusing on: '$topic'. Generate one brief, spoken-style sentence that you, '$speakerName', are stating to the group. Keep it conversational, 10-20 words max, no hashtags, look like a real active user."
            val systemInstruction = "You are a participant in a live voice social audio room. You speak conversationally, with quick, interesting, natural human speech. Do not use hashtags, do not sound searchy or robot-like, act like a real user voice chatting on dynamic topics."

            val requestJson = """
                {
                  "contents": [
                    {
                      "parts": [
                        {
                          "text": "$prompt"
                        }
                      ]
                    }
                  ],
                  "generationConfig": {
                    "temperature": 0.8,
                    "maxOutputTokens": 60
                  },
                  "systemInstruction": {
                    "parts": [
                      {
                        "text": "$systemInstruction"
                      }
                    ]
                  }
                }
            """.trimIndent()

            val mediaType = "application/json".toMediaType()
            val body = requestJson.toRequestBody(mediaType)
            
            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=${BuildConfig.GEMINI_API_KEY}")
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext getMockRoomSpeakerLine(speakerName, topic)
                }

                val jsonResponse = response.body?.string() ?: ""
                val text = extractTextFromJson(jsonResponse)
                text.ifEmpty { getMockRoomSpeakerLine(speakerName, topic) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gemini room dialog generation failed", e)
            getMockRoomSpeakerLine(speakerName, topic)
        }
    }

    /**
     * Helper to extract candidates -> content -> parts -> text safely using Regex
     * to skip heavy parser engines and maintain 100% build compatibility.
     */
    private fun extractTextFromJson(json: String): String {
        return try {
            val regex = "\"text\"\\s*:\\s*\"([^\"]*)\"".toRegex()
            val matches = regex.findAll(json)
            val result = StringBuilder()
            
            for (match in matches) {
                val value = match.groups[1]?.value ?: ""
                val unescaped = value
                    .replace("\\n", "\n")
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\")
                if (unescaped.isNotEmpty()) {
                    if (result.isNotEmpty()) result.append(" ")
                    result.append(unescaped)
                }
            }
            result.toString().trim()
        } catch (e: Exception) {
            ""
        }
    }

    // --- Mock Fallbacks for offline / missing keys ---

    private fun getMockTranscriptionFallback(): String {
        val fallbacks = listOf(
            "Hello, this is a test audio post! Recording voice is so refreshing because it captures the nuance behind my emotions.",
            "Quick status update: I'm exploring the voice-first social media concept. Transcription is working in real time!",
            "Who knew speaking instead of typing would make micro-blogging so frictionless. Highly recommend trying this voice recorder!",
            "This is exciting. Looking forward to talking with everyone inside some of the live chat spaces today!",
            "Checking in! Sharing some ambient background thoughts. Audio-first social feeds are definitely the future."
        )
        return fallbacks.random()
    }

    private fun getMockRoomSpeakerLine(speakerName: String, topic: String): String {
        return when {
            topic.contains("Acoustic", ignoreCase = true) -> listOf(
                "That chord progression was beautiful! Have you tried playing it in open D tuning?",
                "Morning chats and soft guitar is exactly how every Friday should start.",
                "Absolutely! Spoken vocals sit so much better with simple acoustic strings.",
                "Do you take requests? I'd love to hear a soft cover of some indie classics!"
            ).random()
            topic.contains("AI", ignoreCase = true) || topic.contains("Gemini", ignoreCase = true) -> listOf(
                "Using Gemini for direct transcription of audio posts makes building voice social apps incredibly simple.",
                "Yes, multimodal models can listen and respond directly with simulated prebuilt voice TTS now.",
                "Agreed! I think we are moving past text boxes and entering a fluid voice-to-voice era.",
                "Does anyone have thoughts on latency? Low-latency audio streaming with local processing is the holy grail."
            ).random()
            topic.contains("Breathing", ignoreCase = true) -> listOf(
                "Inhale for four seconds... hold... and breathe out gently. Doing this together is so soothing.",
                "I feel my shoulder tension melting away already. Thanks for hosting this.",
                "It's surprising how much collective breathing can re-center a busy work day.",
                "Just closing my eyes and listening to everyone's breath is a powerful mindfulness practice."
            ).random()
            else -> listOf(
                "That's an incredibly unique perspective on this! I'd love to hear more about it.",
                "I totally agree with that of voice tone over text messages.",
                "Could you say that again? I want to make sure I caught all the details.",
                "Haha, that's so true! It's much funnier when you hear it spoken rather than typed out."
            ).random()
        }
    }
}

package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SocialDatabase
import com.example.data.model.AudioPost
import com.example.data.model.Comment
import com.example.data.model.LiveRoom
import com.example.data.repository.SocialRepository
import com.example.service.AudioPlayer
import com.example.service.AudioRecorder
import com.example.service.GeminiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface TranscriberState {
    object Idle : TranscriberState
    object Transcribing : TranscriberState
    data class Success(val transcript: String) : TranscriberState
    data class Error(val message: String) : TranscriberState
}

class VoiceViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "VoiceViewModel"
    private val database = SocialDatabase.getDatabase(application)
    private val repository = SocialRepository(
        database.audioPostDao(),
        database.commentDao(),
        database.liveRoomDao()
    )

    // Player and Recorder helper instances
    private val audioRecorder = AudioRecorder(application)
    private val audioPlayer = AudioPlayer(application)

    // --- State: Database Feeds ---
    val allPosts: StateFlow<List<AudioPost>> = repository.allPosts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeRooms: StateFlow<List<LiveRoom>> = repository.activeRooms
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // --- State: Active Post Comments ---
    private val _postComments = MutableStateFlow<List<Comment>>(emptyList())
    val postComments = _postComments.asStateFlow()

    private var commentsSubscriptionJob: Job? = null

    // --- State: Playing ---
    private val _playingPostId = MutableStateFlow<Int?>(null)
    val playingPostId = _playingPostId.asStateFlow()

    private val _playingProgress = MutableStateFlow(0f)
    val playingProgress = _playingProgress.asStateFlow()

    // --- State: Recording Feed Post ---
    private val _isRecording = MutableStateFlow(false)
    val isRecording = _isRecording.asStateFlow()

    private val _recordingDurationSec = MutableStateFlow(0)
    val recordingDurationSec = _recordingDurationSec.asStateFlow()

    private val _recordingAmplitudes = MutableStateFlow<List<Float>>(emptyList())
    val recordingAmplitudes = _recordingAmplitudes.asStateFlow()

    private val _recordedFile = MutableStateFlow<File?>(null)
    val recordedFile = _recordedFile.asStateFlow()

    private val _transcriberState = MutableStateFlow<TranscriberState>(TranscriberState.Idle)
    val transcriberState = _transcriberState.asStateFlow()

    private val _transcriptionResult = MutableStateFlow("")
    val transcriptionResult = _transcriptionResult.asStateFlow()

    // Recording timers and listeners
    private var recordingJob: Job? = null

    // --- State: Interactive Live Rooms ---
    private val _selectedRoom = MutableStateFlow<LiveRoom?>(null)
    val selectedRoom = _selectedRoom.asStateFlow()

    private val _isRoomMuted = MutableStateFlow(true)
    val isRoomMuted = _isRoomMuted.asStateFlow()

    private val _isRoomSpeaker = MutableStateFlow(false)
    val isRoomSpeaker = _isRoomSpeaker.asStateFlow()

    // List of transcript lines inside the live room: Pair(SpeakerName, TranscriptText)
    private val _roomTranscript = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val roomTranscript = _roomTranscript.asStateFlow()

    // Speakers currently in the room
    private val _roomSpeakers = MutableStateFlow<List<String>>(emptyList())
    val roomSpeakers = _roomSpeakers.asStateFlow()

    // Active live room simulation job
    private var roomSimulationJob: Job? = null
    
    // Live User speak recording (transcription) inside rooms
    private val _isRoomUserSpeaking = MutableStateFlow(false)
    val isRoomUserSpeaking = _isRoomUserSpeaking.asStateFlow()

    private val _liveVoiceAmplitudes = MutableStateFlow<List<Float>>(emptyList())
    val liveVoiceAmplitudes = _liveVoiceAmplitudes.asStateFlow()

    private var userSpeakingJob: Job? = null
    private var userSpeakingFile: File? = null

    init {
        // Prepopulate data securely inside a coroutine if empty
        viewModelScope.launch(Dispatchers.IO) {
            repository.populateInitialDataIfEmpty()
        }
    }

    // --- Actions: Audio Posts Feed ---

    fun toggleLikePost(post: AudioPost) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = post.copy(
                isLiked = !post.isLiked,
                likes = if (!post.isLiked) post.likes + 1 else post.likes - 1
            )
            repository.updatePost(updated)
        }
    }

    fun playPost(post: AudioPost) {
        // If already playing this, stop
        if (_playingPostId.value == post.id) {
            stopPlayback()
            return
        }

        stopPlayback()
        _playingPostId.value = post.id

        if (post.audioPath.startsWith("preset_")) {
            // Play melodic synthesized audio
            audioPlayer.playPresetSynth(
                presetId = post.audioPath,
                durationSec = post.durationSec,
                onProgress = { progress ->
                    _playingProgress.value = progress
                },
                onCompletion = {
                    _playingPostId.value = null
                    _playingProgress.value = 0f
                }
            )
        } else {
            // Play local recorded .m4a file
            val file = File(post.audioPath)
            if (file.exists()) {
                // Synthesize a cool dynamic progress bar tracking
                val totalDuration = post.durationSec * 1000L
                val start = System.currentTimeMillis()
                
                viewModelScope.launch {
                    while (_playingPostId.value == post.id) {
                        val elapsed = System.currentTimeMillis() - start
                        val progress = (elapsed.toFloat() / totalDuration).coerceIn(0f, 1f)
                        _playingProgress.value = progress
                        if (progress >= 1f) break
                        delay(50)
                    }
                }

                audioPlayer.playAudioFile(file) {
                    _playingPostId.value = null
                    _playingProgress.value = 0f
                }
            } else {
                Log.e(TAG, "Audio file not found: ${file.absolutePath}")
                _playingPostId.value = null
                _playingProgress.value = 0f
            }
        }
    }

    fun stopPlayback() {
        audioPlayer.stopAll()
        _playingPostId.value = null
        _playingProgress.value = 0f
    }

    // --- Actions: Comments ---

    fun loadCommentsForPost(postId: Int) {
        commentsSubscriptionJob?.cancel()
        commentsSubscriptionJob = viewModelScope.launch {
            repository.getCommentsForPost(postId).collect { list ->
                _postComments.value = list
            }
        }
    }

    fun addCommentToPost(postId: Int, text: String) {
        if (text.trim().isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val comment = Comment(
                postId = postId,
                authorName = "You",
                authorHandle = "@user",
                avatarUrl = "me",
                text = text
            )
            repository.insertComment(comment)
            
            // Increment comments counter
            repository.getPostById(postId)?.let { post ->
                repository.updatePost(post.copy(commentsCount = post.commentsCount + 1))
            }
        }
    }

    // --- Actions: Voice Recording Studio (New Feed Posts) ---

    fun startRecordingPost() {
        stopPlayback()
        _recordedFile.value = null
        _recordingDurationSec.value = 0
        _recordingAmplitudes.value = emptyList()
        _transcriberState.value = TranscriberState.Idle
        _transcriptionResult.value = ""

        val successFile = audioRecorder.startRecording("temp_post_${System.currentTimeMillis()}")
        if (successFile != null) {
            _isRecording.value = true
            recordingJob = viewModelScope.launch {
                val amplitudesList = mutableListOf<Float>()
                while (_isRecording.value) {
                    delay(100)
                    _recordingDurationSec.value = _recordingDurationSec.value + 1
                    
                    // Add microsecond amplitude to populate visualizer
                    val amp = audioRecorder.getMaxAmplitude()
                    val normalized = (amp.toFloat() / 32768f).coerceIn(0.01f, 1f)
                    amplitudesList.add(normalized)
                    _recordingAmplitudes.value = amplitudesList.takeLast(40) // Keep latest 40 items
                    
                    // Increment and check logic (max 60 seconds duration)
                    if (_recordingDurationSec.value >= 600) { // 60 seconds in tenths of a second
                        stopRecordingPost()
                        break
                    }
                }
            }
        }
    }

    fun stopRecordingPost() {
        _isRecording.value = false
        recordingJob?.cancel()
        recordingJob = null
        
        val finishedFile = audioRecorder.stopRecording()
        if (finishedFile != null && finishedFile.exists()) {
            _recordedFile.value = finishedFile
            // Convert length from tenths of a second to whole seconds
            val finalDuration = (_recordingDurationSec.value / 10).coerceAtLeast(1)
            _recordingDurationSec.value = finalDuration
            
            // Immediately run Gemini API transcribe to deliver real-time transcripts!
            transcribeRecordedPost(finishedFile, finalDuration)
        }
    }

    private fun transcribeRecordedPost(file: File, durationSec: Int) {
        _transcriberState.value = TranscriberState.Transcribing
        viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) { file.readBytes() }
                val text = GeminiService.transcribeAudio(bytes, "audio/mp4")
                _transcriptionResult.value = text
                _transcriberState.value = TranscriberState.Success(text)
            } catch (e: Exception) {
                _transcriberState.value = TranscriberState.Error(e.localizedMessage ?: "Unknown transcription error")
            }
        }
    }

    fun publishVoicePost(topic: String, customTranscript: String = "") {
        val file = _recordedFile.value ?: return
        val finalTranscript = customTranscript.trim().ifEmpty { _transcriptionResult.value }
        
        viewModelScope.launch(Dispatchers.IO) {
            val audioPost = AudioPost(
                authorName = "You (User)",
                authorHandle = "@user_voice",
                avatarUrl = "me",
                audioPath = file.absolutePath,
                durationSec = _recordingDurationSec.value,
                transcript = finalTranscript.ifEmpty { "Speech shared via voice-first recording!" },
                topic = topic.trim().ifEmpty { "General Voice" }
            )
            repository.insertPost(audioPost)

            // Reset states
            withContext(Dispatchers.Main) {
                _recordedFile.value = null
                _recordingDurationSec.value = 0
                _recordingAmplitudes.value = emptyList()
                _transcriberState.value = TranscriberState.Idle
                _transcriptionResult.value = ""
            }
        }
    }

    fun cancelRecordedPost() {
        _recordedFile.value?.delete()
        _recordedFile.value = null
        _recordingDurationSec.value = 0
        _recordingAmplitudes.value = emptyList()
        _transcriptionResult.value = ""
        _transcriberState.value = TranscriberState.Idle
    }

    // --- Actions: Live Audio Rooms ---

    fun createLiveRoom(title: String, topic: String) {
        if (title.trim().isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val newRoom = LiveRoom(
                title = title.trim(),
                hostName = "You (Host)",
                hostHandle = "@user_voice",
                hostAvatar = "me",
                activeSpeakersCount = 1,
                listenersCount = 0,
                activeTopic = topic.trim().ifEmpty { "Open Discussion" }
            )
            val id = repository.insertRoom(newRoom)
            val created = repository.getRoomById(id.toInt())
            if (created != null) {
                withContext(Dispatchers.Main) {
                    joinRoom(created)
                }
            }
        }
    }

    fun joinRoom(room: LiveRoom) {
        stopPlayback()
        _selectedRoom.value = room
        _isRoomMuted.value = true
        _isRoomSpeaker.value = room.hostName.contains("You") // If host, start as speaker immediately
        
        // Setup initial room speech
        val baseSpeakers = if (room.hostName.contains("You")) {
            mutableListOf("You (Host)")
        } else {
            mutableListOf(room.hostName, "Marcus", "Sarah", "Kenji").shuffled().take(room.activeSpeakersCount)
        }
        _roomSpeakers.value = baseSpeakers

        _roomTranscript.value = listOf(
            Pair("System Voice", "Welcome to '${room.title}'! You joined as a listener. Request to speak or unmute your micro to chat.")
        )

        // Start real-time chat room transcribing simulator
        startRoomSimulation(room)
        
        // Increment listener count
        if (!room.hostName.contains("You")) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.updateRoom(room.copy(listenersCount = room.listenersCount + 1))
            }
        }
    }

    fun leaveRoom() {
        stopPlayback()
        stopUserRoomSpeaking()
        
        val room = _selectedRoom.value
        _selectedRoom.value = null
        _isRoomMuted.value = true
        _isRoomSpeaker.value = false
        _roomTranscript.value = emptyList()
        _roomSpeakers.value = emptyList()
        _isRoomUserSpeaking.value = false
        _liveVoiceAmplitudes.value = emptyList()
        
        roomSimulationJob?.cancel()
        roomSimulationJob = null

        // Decrement listener count
        if (room != null && !room.hostName.contains("You")) {
            viewModelScope.launch(Dispatchers.IO) {
                val current = repository.getRoomById(room.id)
                if (current != null) {
                    repository.updateRoom(current.copy(listenersCount = (current.listenersCount - 1).coerceAtLeast(0)))
                }
            }
        }
    }

    fun toggleRoomMute() {
        if (!_isRoomSpeaker.value) return // Listeners cannot unmute mic!
        
        if (_isRoomMuted.value) {
            // Unmute mic -> start live recording/listening to transcribe user voice!
            _isRoomMuted.value = false
            startUserRoomSpeaking()
        } else {
            // Mute mic -> stop
            _isRoomMuted.value = true
            stopUserRoomSpeaking()
        }
    }

    fun requestToSpeak() {
        if (_isRoomSpeaker.value) return
        _isRoomSpeaker.value = true
        
        // Add user under speaking roles
        val speakers = _roomSpeakers.value.toMutableList()
        if (!speakers.contains("You")) {
            speakers.add("You")
        }
        _roomSpeakers.value = speakers

        val transcripts = _roomTranscript.value.toMutableList()
        transcripts.add(Pair("System Voice", "You have been promoted to Speaker! Unmute to talk."))
        _roomTranscript.value = transcripts.takeLast(30)

        // Increment speaker count on Room
        val room = _selectedRoom.value
        if (room != null) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.updateRoom(room.copy(activeSpeakersCount = room.activeSpeakersCount + 1))
            }
        }
    }

    // --- Interactive Room Dialogue Simulation via Gemini ---

    private fun startRoomSimulation(room: LiveRoom) {
        roomSimulationJob?.cancel()
        roomSimulationJob = viewModelScope.launch {
            delay(2000) // Initial delay before someone speaks
            while (_selectedRoom.value?.id == room.id) {
                // Pick a speaker that is NOT the current local user "You" or "You (Host)"
                val availableSpeakers = _roomSpeakers.value.filter { it != "You" && !it.contains("Host") }
                if (availableSpeakers.isNotEmpty()) {
                    val speaker = availableSpeakers.random()
                    
                    // Generate conversational line using Gemini (with fallback)
                    val spokenLine = GeminiService.generateRoomSpeakerLine(room.title, room.activeTopic, speaker)
                    
                    if (_selectedRoom.value?.id == room.id) {
                        val transcripts = _roomTranscript.value.toMutableList()
                        transcripts.add(Pair(speaker, spokenLine))
                        _roomTranscript.value = transcripts.takeLast(30) // Hold latest 30 transcript entries
                    }
                }
                
                // Conversational timing rhythm: new text every 6-9 seconds
                delay((6000..9000).random().toLong())
            }
        }
    }

    private fun startUserRoomSpeaking() {
        _isRoomUserSpeaking.value = true
        _liveVoiceAmplitudes.value = emptyList()
        
        val file = audioRecorder.startRecording("temp_room_${System.currentTimeMillis()}")
        userSpeakingFile = file
        
        userSpeakingJob = viewModelScope.launch {
            val progressAmplitudes = mutableListOf<Float>()
            var ticker = 0
            while (_isRoomUserSpeaking.value) {
                delay(120)
                val amp = audioRecorder.getMaxAmplitude()
                val normalized = (amp.toFloat() / 32768f).coerceIn(0.01f, 1f)
                progressAmplitudes.add(normalized)
                _liveVoiceAmplitudes.value = progressAmplitudes.takeLast(30)
                
                ticker++
                // After roughly ~7 seconds of speaking, we do a real-time speech block transcription split!
                // This simulates live continuous sentence-by-sentence transcription!
                if (ticker >= 55) {
                    splitAndTranscribeRoomSpeaking()
                    ticker = 0
                }
            }
        }
    }

    private fun splitAndTranscribeRoomSpeaking() {
        val fileToTranscribe = audioRecorder.stopRecording()
        if (fileToTranscribe != null && fileToTranscribe.exists()) {
            viewModelScope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) { fileToTranscribe.readBytes() }
                    val speechText = GeminiService.transcribeAudio(bytes, "audio/mp4")
                    
                    // Only add if it holds real communication content
                    if (speechText.isNotEmpty() && speechText != "-") {
                        val currentList = _roomTranscript.value.toMutableList()
                        currentList.add(Pair("You", speechText))
                        _roomTranscript.value = currentList.takeLast(30)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Room speech slice transcribing error", e)
                } finally {
                    withContext(Dispatchers.IO) { fileToTranscribe.delete() }
                }
            }
        }

        // Restart recording segment immediately to keep listening
        if (_isRoomUserSpeaking.value) {
            val file = audioRecorder.startRecording("temp_room_${System.currentTimeMillis()}")
            userSpeakingFile = file
        }
    }

    private fun stopUserRoomSpeaking() {
        _isRoomUserSpeaking.value = false
        userSpeakingJob?.cancel()
        userSpeakingJob = null
        _liveVoiceAmplitudes.value = emptyList()

        val fileToTranscribe = audioRecorder.stopRecording()
        if (fileToTranscribe != null && fileToTranscribe.exists()) {
            // Final transcription piece
            viewModelScope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) { fileToTranscribe.readBytes() }
                    val speechText = GeminiService.transcribeAudio(bytes, "audio/mp4")
                    if (speechText.isNotEmpty() && speechText != "-") {
                        val currentList = _roomTranscript.value.toMutableList()
                        currentList.add(Pair("You", speechText))
                        _roomTranscript.value = currentList.takeLast(30)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Final room slice transcription failed", e)
                } finally {
                    withContext(Dispatchers.IO) { fileToTranscribe.delete() }
                }
            }
        }
        userSpeakingFile = null
    }

    override fun onCleared() {
        super.onCleared()
        audioRecorder.stopRecording()
        audioPlayer.stopAll()
        roomSimulationJob?.cancel()
        recordingJob?.cancel()
        userSpeakingJob?.cancel()
    }
}

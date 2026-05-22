package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AudioPost
import com.example.data.model.Comment
import com.example.data.model.LiveRoom
import com.example.ui.components.*
import com.example.ui.viewmodel.TranscriberState
import com.example.ui.viewmodel.VoiceViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// --- Tab Identifier ---
sealed class SocialTab(val route: String, val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    object Feed : SocialTab("feed", "Voice Feed", Icons.Default.Hearing)
    object Record : SocialTab("record", "Studio Record", Icons.Default.Mic)
    object Rooms : SocialTab("rooms", "Live Rooms", Icons.Default.RecordVoiceOver)
}

/**
 * Main application shelter incorporating Navigation Tabs and modal layers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAppMainView(viewModel: VoiceViewModel) {
    var currentTab by remember { mutableStateOf<SocialTab>(SocialTab.Feed) }
    val selectedRoom by viewModel.selectedRoom.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalDark),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SpatialAudioOff,
                            contentDescription = "App Logo",
                            tint = NeonCyan,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "VOICE SOCIAL",
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.sp,
                            fontSize = 18.sp,
                            color = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = CharcoalDark,
                    titleContentColor = Color.White
                )
            )
        },
        bottomBar = {
            // Standard M3 Navigation Bar with dynamic active pill styling
            NavigationBar(
                containerColor = CharcoalGray,
                tonalElevation = 8.dp,
                windowInsets = WindowInsets.navigationBars
            ) {
                val tabs = listOf(SocialTab.Feed, SocialTab.Record, SocialTab.Rooms)
                tabs.forEach { tab ->
                    val isSelected = currentTab == tab
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { currentTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                                tint = if (isSelected) Color.White else Color.White.copy(alpha = 0.5f)
                            )
                        },
                        label = {
                            Text(
                                text = tab.title,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.5f)
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = ElectricViolet
                        ),
                        modifier = Modifier.testTag("nav_tab_${tab.route}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(CharcoalDark, Color(0xFF09090B))
                    )
                )
        ) {
            // Display currently selected navigation tab
            when (currentTab) {
                SocialTab.Feed -> FeedScreen(viewModel = viewModel)
                SocialTab.Record -> RecordScreen(viewModel = viewModel)
                SocialTab.Rooms -> RoomsScreen(viewModel = viewModel)
            }

            // High-fidelity Full overlay layer for currently active Live Audio Room
            selectedRoom?.let { room ->
                RoomActiveDetailsOverlay(
                    room = room,
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

// ==========================================
// 1. FEED SCREEN
// ==========================================
@Composable
fun FeedScreen(viewModel: VoiceViewModel) {
    val posts by viewModel.allPosts.collectAsStateWithLifecycle()
    val playingPostId by viewModel.playingPostId.collectAsStateWithLifecycle()
    val playProgress by viewModel.playingProgress.collectAsStateWithLifecycle()
    
    var activeCommentsPost by remember { mutableStateOf<AudioPost?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("feed_screen")
    ) {
        GeminiStatusBanner(modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))

        if (posts.isEmpty()) {
            // Empty placeholder with guidance
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.HearingDisabled,
                        contentDescription = "No Posts",
                        tint = Color.White.copy(alpha = 0.4f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "The audio waves are quiet...",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Be the first to record an audio post. Tap the 'Studio Record' tab below to speak!",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(posts) { post ->
                    AudioPostCard(
                        post = post,
                        isPlaying = playingPostId == post.id,
                        playProgress = if (playingPostId == post.id) playProgress else 0f,
                        onPlayClick = { viewModel.playPost(post) },
                        onLikeClick = { viewModel.toggleLikePost(post) },
                        onCommentsClick = {
                            viewModel.loadCommentsForPost(post.id)
                            activeCommentsPost = post
                        }
                    )
                }
            }
        }
    }

    // Modal Sheet for Audio Comments
    activeCommentsPost?.let { post ->
        CommentSheetModal(
            post = post,
            viewModel = viewModel,
            onDismiss = { activeCommentsPost = null }
        )
    }
}

@Composable
fun AudioPostCard(
    post: AudioPost,
    isPlaying: Boolean,
    playProgress: Float,
    onPlayClick: () -> Unit,
    onLikeClick: () -> Unit,
    onCommentsClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("audio_post_card_${post.id}"),
        colors = CardDefaults.cardColors(containerColor = CharcoalGray),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StylizedUserAvatar(name = post.authorName, borderGlow = isPlaying)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = post.authorName,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 14.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = post.authorHandle,
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .background(Color(0xFF2E1C38), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = post.topic,
                                color = NeonCyan,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                
                // Duration Label
                Text(
                    text = "${post.durationSec}s",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Player and Waveform Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = onPlayClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("play_button_${post.id}"),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isPlaying) ElectricViolet else Color.White
                    )
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = "Play/Stop",
                        tint = if (isPlaying) Color.White else CharcoalDark
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Beautiful custom visualizer inside feed row
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                ) {
                    WaveformVisualizer(
                        amplitudes = emptyList(), // fallback to simulated sine-waves
                        isPlaying = isPlaying,
                        modifier = Modifier.fillMaxSize(),
                        colorBrush = if (isPlaying) {
                            Brush.linearGradient(listOf(NeonCyan, ElectricViolet))
                        } else {
                            Brush.linearGradient(listOf(Color(0xFF535865), Color(0xFF6B7280)))
                        }
                    )

                    if (isPlaying && playProgress > 0f) {
                        // Tiny vertical tracker showing play progress
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(2.dp)
                                .background(Color.White)
                                .align(Alignment.CenterStart)
                                .offset(x = (playProgress * 200).dp) // simplistic progress slider tracking
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Elegant Speach Transcript Capsule
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = SoftObsidian,
                border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.05f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "AI Transcript Icon",
                        tint = NeonCyan,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(top = 2.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = post.transcript,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 12.5.sp,
                        fontStyle = FontStyle.Italic,
                        lineHeight = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onLikeClick,
                    modifier = Modifier.testTag("like_button_${post.id}")
                ) {
                    Icon(
                        imageVector = if (post.isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Like icon",
                        tint = if (post.isLiked) BrightOrange else Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${post.likes}",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                TextButton(
                    onClick = onCommentsClick,
                    modifier = Modifier.testTag("comment_button_${post.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Comment,
                        contentDescription = "Comment icon",
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${post.commentsCount}",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

// ==========================================
// 2. STUDIO RECORD SCREEN
// ==========================================
@Composable
fun RecordScreen(viewModel: VoiceViewModel) {
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val recordingDurationSec by viewModel.recordingDurationSec.collectAsStateWithLifecycle()
    val amplitudes by viewModel.recordingAmplitudes.collectAsStateWithLifecycle()
    val transcriberState by viewModel.transcriberState.collectAsStateWithLifecycle()
    val transcriptionResult by viewModel.transcriptionResult.collectAsStateWithLifecycle()
    val recordedFile by viewModel.recordedFile.collectAsStateWithLifecycle()

    var topicInput by remember { mutableStateOf("") }
    var editedTranscriptInput by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // Synchronize typing field with incoming transcription once finished
    LaunchedEffect(transcriptionResult) {
        editedTranscriptInput = transcriptionResult
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("record_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GeminiStatusBanner(modifier = Modifier.padding(bottom = 16.dp))

        Text(
            text = "Voice Studio Labs",
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 20.sp,
            letterSpacing = 1.sp,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Record dynamic voice thoughts to transpire instantly into real-time content",
            color = Color.White.copy(alpha = 0.5f),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
        )

        // Studio Central Plate
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(CharcoalGray, RoundedCornerShape(20.dp))
                .border(2.dp, Brush.linearGradient(listOf(NeonCyan, ElectricViolet)), RoundedCornerShape(20.dp))
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (recordedFile == null) {
                    // State A: Recording / Idle
                    Text(
                        text = if (isRecording) "RECORDING ACTIVE" else "STUDIO MICRO READY",
                        color = if (isRecording) BrightOrange else Color.White.copy(alpha = 0.6f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.5.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Timer Ticker
                    val minutes = (recordingDurationSec / 600)
                    val seconds = (recordingDurationSec % 600) / 10
                    val tenths = (recordingDurationSec % 10)
                    val timeStr = if (isRecording) {
                        String.format("%02d:%02d.%d", minutes, seconds, tenths)
                    } else "00:00.0"

                    Text(
                        text = timeStr,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Visual Waveform for recording spikes
                    WaveformVisualizer(
                        amplitudes = amplitudes,
                        isPlaying = isRecording,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                            .padding(horizontal = 24.dp),
                        colorBrush = if (isRecording) {
                            Brush.linearGradient(listOf(BrightOrange, ElectricViolet))
                        } else {
                            Brush.linearGradient(listOf(Color(0xFF32353A), Color(0xFF42454B)))
                        }
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    // Pulsing Glow Record Button
                    GlowingVoiceRipple(isActive = isRecording, rippleColor = BrightOrange) {
                        Button(
                            onClick = {
                                if (isRecording) {
                                    viewModel.stopRecordingPost()
                                } else {
                                    viewModel.startRecordingPost()
                                }
                            },
                            modifier = Modifier
                                .size(84.dp)
                                .testTag("record_trigger_btn"),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecording) BrightOrange else Color.White
                            ),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(
                                imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = "Recording button",
                                tint = CharcoalDark,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = if (isRecording) "Tap stop to finish recording" else "Tap microphone to record (60s max)",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 11.sp
                    )
                } else {
                    // State B: Post-Recording & Transcribed Ready to Publish!
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        item {
                            Text(
                                text = "VOICE CONVERTED SECURELY",
                                color = NeonCyan,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                letterSpacing = 2.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            // AI Transcribing status view
                            when (transcriberState) {
                                is TranscriberState.Transcribing -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(vertical = 16.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = NeonCyan,
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = "Gemini transcribing speech...",
                                            color = Color.White.copy(alpha = 0.7f),
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                is TranscriberState.Error -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(vertical = 12.dp)
                                    ) {
                                        Icon(Icons.Default.Error, "Error", tint = BrightOrange, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = (transcriberState as TranscriberState.Error).message,
                                            color = BrightOrange,
                                            fontSize = 12.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "Success",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Converted Text Input Tray (Editable Transcript)
                            OutlinedTextField(
                                value = editedTranscriptInput,
                                onValueChange = { editedTranscriptInput = it },
                                label = { Text("Spoken Review (Transcribed by Gemini)") },
                                textStyle = LocalTextStyle.current.copy(
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontStyle = FontStyle.Italic
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .testTag("transcript_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NeonCyan,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            // Category Tag Choice
                            OutlinedTextField(
                                value = topicInput,
                                onValueChange = { topicInput = it },
                                label = { Text("Add Category Tag (e.g. Life, Tech)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("topic_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NeonCyan,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )

                            Spacer(modifier = Modifier.height(24.dp))

                            // Publish / Cancel buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.cancelRecordedPost() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("cancel_post_btn"),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                ) {
                                    Text("Discard", fontSize = 13.sp)
                                }

                                Button(
                                    onClick = {
                                        viewModel.publishVoicePost(topicInput, editedTranscriptInput)
                                        topicInput = ""
                                        editedTranscriptInput = ""
                                    },
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .height(48.dp)
                                        .testTag("publish_post_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                                ) {
                                    Icon(Icons.Default.Send, "Publish", tint = CharcoalDark, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Publish Voice", color = CharcoalDark, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 3. LIVE ROOMS LIST SCREEN
// ==========================================
@Composable
fun RoomsScreen(viewModel: VoiceViewModel) {
    val rooms by viewModel.activeRooms.collectAsStateWithLifecycle()
    var showCreateRoomDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("rooms_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            GeminiStatusBanner(modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))

            Text(
                text = "Live Social Capsules",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Text(
                text = "Join raw, interactive voices discussing current ideas in real-time.",
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp, bottom = 16.dp)
            )

            if (rooms.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No active audio spaces yet.\nClick '+' to start your capsule!",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(rooms) { room ->
                        RoomCard(
                            room = room,
                            onJoinClick = { viewModel.joinRoom(room) }
                        )
                    }
                }
            }
        }

        // Floating Action Button to launch custom room
        LargeFloatingActionButton(
            onClick = { showCreateRoomDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 16.dp, end = 8.dp)
                .testTag("create_room_fab"),
            containerColor = NeonCyan,
            contentColor = CharcoalDark
        ) {
            Icon(Icons.Default.Add, "Launch space", modifier = Modifier.size(28.dp))
        }
    }

    if (showCreateRoomDialog) {
        CreateRoomPopup(
            onDismiss = { showCreateRoomDialog = false },
            onCreateRoom = { title, topic ->
                viewModel.createLiveRoom(title, topic)
                showCreateRoomDialog = false
            }
        )
    }
}

@Composable
fun RoomCard(room: LiveRoom, onJoinClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onJoinClick)
            .testTag("room_card_${room.id}"),
        colors = CardDefaults.cardColors(containerColor = CharcoalGray),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Glow host profile
                StylizedUserAvatar(name = room.hostName, size = 40.dp, borderGlow = true, glowColor = ElectricViolet)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = room.title,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Hosted by ${room.hostName} • ${room.hostHandle}",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp
                    )
                }

                // Live status flashing pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(Color(0xFF3B0B11), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color.Red)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "LIVE",
                        color = Color.Red,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Topic description
            Text(
                text = "Talking: \"${room.activeTopic}\"",
                fontSize = 13.sp,
                fontStyle = FontStyle.Italic,
                color = NeonCyan,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Listener profiles / stats footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Hearing,
                        contentDescription = "Listeners",
                        tint = Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${room.listenersCount} listening",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Icon(
                        imageVector = Icons.Default.Campaign,
                        contentDescription = "Speakers",
                        tint = Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${room.activeSpeakersCount} speakers",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 11.sp
                    )
                }

                Button(
                    onClick = onJoinClick,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("Join Wave", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

// ==========================================
// 4. ACTIVE LIVE ROOM LAYOUT OVERLAY
// ==========================================
@Composable
fun RoomActiveDetailsOverlay(
    room: LiveRoom,
    viewModel: VoiceViewModel,
    modifier: Modifier = Modifier
) {
    val isMuted by viewModel.isRoomMuted.collectAsStateWithLifecycle()
    val isSpeaker by viewModel.isRoomSpeaker.collectAsStateWithLifecycle()
    val speakers by viewModel.roomSpeakers.collectAsStateWithLifecycle()
    val transcripts by viewModel.roomTranscript.collectAsStateWithLifecycle()
    val voiceAmplitudes by viewModel.liveVoiceAmplitudes.collectAsStateWithLifecycle()
    val isUserSpeaking by viewModel.isRoomUserSpeaking.collectAsStateWithLifecycle()

    val transcriptListState = rememberLazyListState()

    // Smooth scroll comments block ticker down automatically
    LaunchedEffect(transcripts.size) {
        if (transcripts.isNotEmpty()) {
            transcriptListState.animateScrollToItem(transcripts.lastIndex)
        }
    }

    Surface(
        modifier = modifier.testTag("room_active_overlay"),
        color = CharcoalDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            // Header: Exit controls and title
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel.leaveRoom() },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("leave_room_btn"),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.08f)
                    )
                ) {
                    Icon(Icons.Default.Close, "Leave", tint = Color.White)
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color.Red)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "LIVE AUDIO ENCOUNTER",
                            color = Color.Red,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                    }
                    Text(
                        text = room.title,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 15.sp,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Center Panel: Speakers Board Grid
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.1f)
                    .background(CharcoalGray, RoundedCornerShape(16.dp))
                    .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = "VOICE STAGE SPEAKERS",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Simplified grid flow of active speakers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        speakers.forEach { speaker ->
                            val isMeSpeaker = speaker == "You" || speaker.contains("Host") && room.hostName.contains("You")
                            // Glow speaker border dynamically when they speak (simulated via transcripts updates)
                            // Or if local user is speaking and unmuted!
                            val isActivelyTranscribingSpeech = if (isMeSpeaker) {
                                isUserSpeaking
                            } else {
                                transcripts.lastOrNull()?.first == speaker
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(62.dp)
                            ) {
                                GlowingVoiceRipple(
                                    isActive = isActivelyTranscribingSpeech,
                                    rippleColor = if (isMeSpeaker) BrightOrange else NeonCyan
                                ) {
                                    StylizedUserAvatar(
                                        name = speaker,
                                        size = 54.dp,
                                        borderGlow = isActivelyTranscribingSpeech,
                                        glowColor = if (isMeSpeaker) BrightOrange else NeonCyan
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (isMeSpeaker) "You" else speaker,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (speaker.contains("Host")) "Host" else "Speaker",
                                    color = Color.White.copy(alpha = 0.4f),
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Center-Bottom Panel: Real-time Transcript Scroll
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.4f)
                    .background(Color(0xFF0F0F11), RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "REAL-TIME SPEECH TRANSLATION",
                            color = NeonCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )

                        // Floating dynamic wave indicating sound listening
                        if (isUserSpeaking) {
                            Row(
                                modifier = Modifier.height(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                repeat(3) { index ->
                                    val waveHeightAnim = remember { Animatable(3f) }
                                    LaunchedEffect(Unit) {
                                        waveHeightAnim.animateTo(
                                            targetValue = 10f,
                                            animationSpec = infiniteRepeatable(
                                                animation = tween((300..500).random(), easing = FastOutSlowInEasing),
                                                repeatMode = RepeatMode.Reverse
                                            )
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .height(waveHeightAnim.value.dp)
                                            .background(BrightOrange, CircleShape)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    LazyColumn(
                        state = transcriptListState,
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(transcripts) { line ->
                            val isMe = line.first == "You"
                            val isSystem = line.first == "System Voice"

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
                            ) {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = when {
                                            isSystem -> Color.White.copy(alpha = 0.05f)
                                            isMe -> Color(0xFF332012)
                                            else -> Color(0xFF1B2F38)
                                        }
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        0.5.dp, 
                                        when {
                                            isSystem -> Color.Transparent
                                            isMe -> BrightOrange.copy(alpha = 0.15f)
                                            else -> NeonCyan.copy(alpha = 0.15f)
                                        }
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = line.first,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                isSystem -> NeonCyan
                                                isMe -> BrightOrange
                                                else -> NeonCyan
                                            },
                                            fontSize = 9.sp,
                                            letterSpacing = 0.5.sp
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = line.second,
                                            color = Color.White.copy(alpha = 0.9f),
                                            fontSize = 12.sp,
                                            fontStyle = if (isSystem) FontStyle.Italic else FontStyle.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Bottom controls: speak actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Mic speak status label
                Column {
                    Text(
                        text = if (isSpeaker) "MIC STATUS" else "ROLE",
                        color = Color.White.copy(alpha = 0.4f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isSpeaker) {
                            if (isMuted) "Muted (Press unmute)" else "Live speaking..."
                        } else "Listening",
                        color = if (!isMuted && isSpeaker) BrightOrange else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!isSpeaker) {
                        Button(
                            onClick = { viewModel.requestToSpeak() },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                            modifier = Modifier.testTag("request_speak_btn")
                        ) {
                            Icon(Icons.Default.RecordVoiceOver, "Join status", tint = CharcoalDark)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Request Speak", color = CharcoalDark, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    } else {
                        // Speaker muting controls
                        Button(
                            onClick = { viewModel.toggleRoomMute() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isMuted) Color(0xFF2C2D35) else BrightOrange
                            ),
                            modifier = Modifier.testTag("mute_mic_btn")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                contentDescription = "Mute",
                                tint = if (isMuted) Color.White else CharcoalDark
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isMuted) "Unmute Speak" else "Mute Mic",
                                color = if (isMuted) Color.White else CharcoalDark,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// POPUP: CREATE NEW ROOM SPACE
// ==========================================
@Composable
fun CreateRoomPopup(onDismiss: () -> Unit, onCreateRoom: (String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Spin up Live Capsule",
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontSize = 16.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Capsule Title (e.g. Acoustic Cover Hour)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_room_title"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )

                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Discussion Topic Focus") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_room_topic"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreateRoom(title, topic) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
            ) {
                Text("Launch Space", color = CharcoalDark, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color.White.copy(alpha = 0.6f))
            }
        },
        containerColor = CharcoalGray
    )
}

// ==========================================
// MODAL SHEET: COMMENTS & REPLIES LIST
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentSheetModal(post: AudioPost, viewModel: VoiceViewModel, onDismiss: () -> Unit) {
    val comments by viewModel.postComments.collectAsStateWithLifecycle()
    var rawCommentBuilder by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CharcoalDark,
        tonalElevation = 16.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp, start = 16.dp, end = 16.dp)
                .height(420.dp)
                .testTag("comments_bottom_sheet")
        ) {
            Text(
                text = "Voice Replies on Feed",
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontSize = 15.sp
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Converted reply lines
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (comments.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No voice replies yet. Speak your mind!",
                                color = Color.White.copy(alpha = 0.5f),
                                fontSize = 12.sp
                            )
                        }
                    }
                } else {
                    items(comments) { comment ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            StylizedUserAvatar(name = comment.authorName, size = 32.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Card(
                                modifier = Modifier.weight(1f),
                                colors = CardDefaults.cardColors(containerColor = CharcoalGray)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${comment.authorName} • ${comment.authorHandle}",
                                            fontWeight = FontWeight.Bold,
                                            color = NeonCyan,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = comment.text,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Add new reply input textbox
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = rawCommentBuilder,
                    onValueChange = { rawCommentBuilder = it },
                    placeholder = { Text("Spoken Reply review...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        viewModel.addCommentToPost(post.id, rawCommentBuilder)
                        rawCommentBuilder = ""
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reply_field_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )

                IconButton(
                    onClick = {
                        viewModel.addCommentToPost(post.id, rawCommentBuilder)
                        rawCommentBuilder = ""
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("send_reply_btn"),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = NeonCyan
                    )
                ) {
                    Icon(Icons.Default.Send, "Send Reply", tint = CharcoalDark)
                }
            }
        }
    }
}

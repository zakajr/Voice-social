package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "audio_posts")
data class AudioPost(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val authorName: String,
    val authorHandle: String,
    val avatarUrl: String,
    val audioPath: String, // Local audio path or preset track id
    val durationSec: Int,
    val timestamp: Long = System.currentTimeMillis(),
    val transcript: String,
    val likes: Int = 0,
    val commentsCount: Int = 0,
    val isLiked: Boolean = false,
    val topic: String = "Voice Feed"
)

@Entity(tableName = "comments")
data class Comment(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val postId: Int,
    val authorName: String,
    val authorHandle: String,
    val avatarUrl: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "live_rooms")
data class LiveRoom(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val hostName: String,
    val hostHandle: String,
    val hostAvatar: String,
    val activeSpeakersCount: Int = 1,
    val listenersCount: Int = 0,
    val isLive: Boolean = true,
    val startedAt: Long = System.currentTimeMillis(),
    val activeTopic: String = "Open Sandbox"
)

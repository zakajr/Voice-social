package com.example.data.repository

import com.example.data.local.AudioPostDao
import com.example.data.local.CommentDao
import com.example.data.local.LiveRoomDao
import com.example.data.model.AudioPost
import com.example.data.model.Comment
import com.example.data.model.LiveRoom
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class SocialRepository(
    private val audioPostDao: AudioPostDao,
    private val commentDao: CommentDao,
    private val liveRoomDao: LiveRoomDao
) {
    val allPosts: Flow<List<AudioPost>> = audioPostDao.getAllPosts()
    val activeRooms: Flow<List<LiveRoom>> = liveRoomDao.getActiveRooms()

    fun getCommentsForPost(postId: Int): Flow<List<Comment>> = commentDao.getCommentsForPost(postId)

    suspend fun insertPost(post: AudioPost): Long = audioPostDao.insertPost(post)
    suspend fun updatePost(post: AudioPost) = audioPostDao.updatePost(post)
    suspend fun deletePost(postId: Int) = audioPostDao.deletePostById(postId)

    suspend fun insertComment(comment: Comment): Long = commentDao.insertComment(comment)

    suspend fun insertRoom(room: LiveRoom): Long = liveRoomDao.insertRoom(room)
    suspend fun updateRoom(room: LiveRoom) = liveRoomDao.updateRoom(room)
    suspend fun deleteRoom(roomId: Int) = liveRoomDao.deleteRoomById(roomId)

    suspend fun getPostById(postId: Int): AudioPost? = audioPostDao.getPostById(postId)
    suspend fun getRoomById(roomId: Int): LiveRoom? = liveRoomDao.getRoomById(roomId)

    suspend fun populateInitialDataIfEmpty() {
        val posts = audioPostDao.getAllPosts().first()
        if (posts.isEmpty()) {
            audioPostDao.insertPost(
                AudioPost(
                    authorName = "Alex Rivera",
                    authorHandle = "@alexvoice",
                    avatarUrl = "alex",
                    audioPath = "preset_1",
                    durationSec = 14,
                    transcript = "Hey guys! I just launched this new voice-first interface and I'm loving the vibe. Writing here with my actual voice feels like returning to real, human conversation. What do you think?",
                    likes = 42,
                    commentsCount = 2,
                    isLiked = false,
                    topic = "Tech & Innovation"
                )
            )
            audioPostDao.insertPost(
                AudioPost(
                    authorName = "Maya Sophia",
                    authorHandle = "@mayasound",
                    avatarUrl = "maya",
                    audioPath = "preset_2",
                    durationSec = 22,
                    transcript = "I'm hosting a live soundscape session tonight inside the 'Chill Space' capsule room. We'll be doing ambient field recordings and discussing why the spoken word carries so much deeper tone than flat text. Catch you all around 8 PM!",
                    likes = 128,
                    commentsCount = 1,
                    isLiked = true,
                    topic = "Soundscapes"
                )
            )
            audioPostDao.insertPost(
                AudioPost(
                    authorName = "Jordan Kyle",
                    authorHandle = "@jordanpod",
                    avatarUrl = "jordan",
                    audioPath = "preset_3",
                    durationSec = 29,
                    transcript = "Welcome to my weekly audio brief. Today's question is: is text messaging making us emotionally detached? I strongly suspect that hearing someone's micro-hesitations, laughs, and breathy tones helps rebuild empathy in modern communities.",
                    likes = 89,
                    commentsCount = 0,
                    isLiked = false,
                    topic = "Podcast Brief"
                )
            )

            // Insert initial comments
            commentDao.insertComment(Comment(postId = 1, authorName = "Sarah Chen", authorHandle = "@sarah_c", avatarUrl = "sarah", text = "Totally agree! Audio reveals so much details about our feelings."))
            commentDao.insertComment(Comment(postId = 1, authorName = "Marcus Aurelius", authorHandle = "@stoic", avatarUrl = "marcus", text = "This is a return to natural oral traditions, amazing."))
            commentDao.insertComment(Comment(postId = 2, authorName = "Kenji Suzuki", authorHandle = "@kenji", avatarUrl = "kenji", text = "Can't wait for the soundscape. Count me in!"))
        }

        val rooms = liveRoomDao.getActiveRooms().first()
        if (rooms.isEmpty()) {
            liveRoomDao.insertRoom(
                LiveRoom(
                    title = "✨ Coffee Morning & Acoustic Vibes",
                    hostName = "Chloe Bennett",
                    hostHandle = "@chloe_acoustic",
                    hostAvatar = "chloe",
                    activeSpeakersCount = 3,
                    listenersCount = 24,
                    activeTopic = "Acoustic music and morning chat"
                )
            )
            liveRoomDao.insertRoom(
                LiveRoom(
                    title = "🚀 AI Engineering Chat & AMA",
                    hostName = "Linus Developer",
                    hostHandle = "@linus_dev",
                    hostAvatar = "linus",
                    activeSpeakersCount = 5,
                    listenersCount = 82,
                    activeTopic = "Gemini 3.5 audio interfaces"
                )
            )
            liveRoomDao.insertRoom(
                LiveRoom(
                    title = "🎧 Ambient Mindful Breathing Session",
                    hostName = "Zen Master Dave",
                    hostHandle = "@dave_zen",
                    hostAvatar = "dave",
                    activeSpeakersCount = 2,
                    listenersCount = 11,
                    activeTopic = "Breathing in sync together"
                )
            )
        }
    }
}

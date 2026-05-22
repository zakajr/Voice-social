package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AudioPost
import com.example.data.model.Comment
import com.example.data.model.LiveRoom
import kotlinx.coroutines.flow.Flow

@Dao
interface AudioPostDao {
    @Query("SELECT * FROM audio_posts ORDER BY timestamp DESC")
    fun getAllPosts(): Flow<List<AudioPost>>

    @Query("SELECT * FROM audio_posts WHERE id = :id")
    suspend fun getPostById(id: Int): AudioPost?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPost(post: AudioPost): Long

    @Update
    suspend fun updatePost(post: AudioPost)

    @Query("DELETE FROM audio_posts WHERE id = :id")
    suspend fun deletePostById(id: Int)
}

@Dao
interface CommentDao {
    @Query("SELECT * FROM comments WHERE postId = :postId ORDER BY timestamp ASC")
    fun getCommentsForPost(postId: Int): Flow<List<Comment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: Comment): Long

    @Query("DELETE FROM comments WHERE id = :id")
    suspend fun deleteCommentById(id: Int)
}

@Dao
interface LiveRoomDao {
    @Query("SELECT * FROM live_rooms WHERE isLive = 1 ORDER BY startedAt DESC")
    fun getActiveRooms(): Flow<List<LiveRoom>>

    @Query("SELECT * FROM live_rooms WHERE id = :id")
    suspend fun getRoomById(id: Int): LiveRoom?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoom(room: LiveRoom): Long

    @Update
    suspend fun updateRoom(room: LiveRoom)

    @Query("DELETE FROM live_rooms WHERE id = :id")
    suspend fun deleteRoomById(id: Int)
}

package com.kidoplay.videoplayer.data.local
import com.kidoplay.videoplayer.R
import com.kidoplay.videoplayer.data.local.*
import com.kidoplay.videoplayer.data.manager.*
import com.kidoplay.videoplayer.data.scanner.*
import com.kidoplay.videoplayer.domain.model.*
import com.kidoplay.videoplayer.presentation.main.*
import com.kidoplay.videoplayer.presentation.player.*
import com.kidoplay.videoplayer.presentation.settings.*
import com.kidoplay.videoplayer.presentation.components.*

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "videos")
data class VideoEntity(
    @PrimaryKey val filePath: String,
    val title: String,
    val thumbnail: String,
    val lastPosition: Long,
    val duration: Long,
    val previewTimestamp: Long,
    val folderPath: String,
    val lastModified: Long,
    val isFavorite: Boolean = false
)

@Dao
interface VideoDao {
    @Query("SELECT * FROM videos WHERE folderPath = :folderPath")
    suspend fun getVideosInFolder(folderPath: String): List<VideoEntity>

    @Query("SELECT * FROM videos WHERE isFavorite = 1")
    suspend fun getFavoriteVideos(): List<VideoEntity>

    @Query("SELECT * FROM videos WHERE isFavorite = 1")
    fun observeFavoriteVideos(): Flow<List<VideoEntity>>

    @Query("UPDATE videos SET isFavorite = :isFavorite WHERE filePath = :filePath")
    suspend fun updateFavorite(filePath: String, isFavorite: Boolean)

    @Query("SELECT * FROM videos")
    suspend fun getAllVideos(): List<VideoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideo(video: VideoEntity)

    @Query("DELETE FROM videos WHERE filePath = :filePath")
    suspend fun deleteVideo(filePath: String)

    @Query("SELECT * FROM videos WHERE filePath = :filePath")
    suspend fun getVideo(filePath: String): VideoEntity?
}

@Database(entities = [VideoEntity::class], version = 3)
abstract class VideoDatabase : RoomDatabase() {
    abstract fun videoDao(): VideoDao

    companion object {
        @Volatile
        private var INSTANCE: VideoDatabase? = null

        fun getDatabase(context: Context): VideoDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    VideoDatabase::class.java,
                    "video_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

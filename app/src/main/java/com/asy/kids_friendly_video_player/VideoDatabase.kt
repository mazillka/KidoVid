package com.asy.kids_friendly_video_player

import android.content.Context
import androidx.room.*

@Entity(tableName = "videos")
data class VideoEntity(
    @PrimaryKey val filePath: String,
    val title: String,
    val thumbnail: String,
    val lastPosition: Long,
    val duration: Long,
    val previewTimestamp: Long,
    val folderPath: String,
    val lastModified: Long
)

@Dao
interface VideoDao {
    @Query("SELECT * FROM videos WHERE folderPath = :folderPath")
    suspend fun getVideosInFolder(folderPath: String): List<VideoEntity>

    @Query("SELECT * FROM videos")
    suspend fun getAllVideos(): List<VideoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideo(video: VideoEntity)

    @Query("DELETE FROM videos WHERE filePath = :filePath")
    suspend fun deleteVideo(filePath: String)

    @Query("SELECT * FROM videos WHERE filePath = :filePath")
    suspend fun getVideo(filePath: String): VideoEntity?
}

@Database(entities = [VideoEntity::class], version = 2)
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

package com.kidovid.offlinevideoplayer.data.local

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

@Entity(
    tableName = "videos",
    indices = [
        androidx.room.Index(value = ["categoryName"]),
        androidx.room.Index(value = ["folderPath"])
    ]
)
data class VideoEntity(
    @PrimaryKey val filePath: String,
    val title: String,
    val thumbnail: String,
    val lastPosition: Long,
    val duration: Long,
    val previewTimestamp: Long,
    val folderPath: String,
    val lastModified: Long,
    val categoryName: String = "",
    val isFavorite: Boolean = false,
    val fileSize: Long = 0L,
    val isHidden: Boolean = false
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

    @Query("UPDATE videos SET lastPosition = :position, duration = :duration WHERE filePath = :filePath")
    suspend fun updateProgress(filePath: String, position: Long, duration: Long)

    @Query("UPDATE videos SET previewTimestamp = :timestamp WHERE filePath = :filePath")
    suspend fun updatePreviewTimestamp(filePath: String, timestamp: Long)

    @Query("UPDATE videos SET isHidden = :isHidden WHERE filePath = :filePath")
    suspend fun updateHidden(filePath: String, isHidden: Boolean)

    @Query("SELECT * FROM videos")
    suspend fun getAllVideos(): List<VideoEntity>

    @Query("SELECT * FROM videos")
    fun observeAllVideos(): Flow<List<VideoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideo(video: VideoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideos(videos: List<VideoEntity>)

    @Query("DELETE FROM videos WHERE filePath = :filePath")
    suspend fun deleteVideo(filePath: String)

    @Query("DELETE FROM videos WHERE filePath IN (:paths)")
    suspend fun deleteVideosByPaths(paths: List<String>)

    @Query("SELECT * FROM videos WHERE filePath = :filePath")
    suspend fun getVideo(filePath: String): VideoEntity?

    @Query("SELECT * FROM videos WHERE filePath IN (:paths)")
    suspend fun getVideosByPaths(paths: List<String>): List<VideoEntity>
}

@Database(entities = [VideoEntity::class], version = 7, exportSchema = false)
abstract class VideoDatabase : RoomDatabase() {
    abstract fun videoDao(): VideoDao

    companion object {
        @Volatile
        private var INSTANCE: VideoDatabase? = null

        fun getDatabase(context: Context): VideoDatabase {
            return INSTANCE ?: synchronized(this) {
                val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
                    override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                        database.execSQL("ALTER TABLE videos ADD COLUMN categoryName TEXT NOT NULL DEFAULT ''")
                    }
                }

                val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
                    override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                        database.execSQL("ALTER TABLE videos ADD COLUMN fileSize INTEGER NOT NULL DEFAULT 0")
                    }
                }

                val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
                    override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                        database.execSQL("ALTER TABLE videos ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0")
                    }
                }

                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    VideoDatabase::class.java,
                    "video_database"
                )
                .addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                .fallbackToDestructiveMigration(true)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

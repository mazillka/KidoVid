package com.kidovid.offlinevideoplayer.data.local

import android.content.Context
import androidx.room.ColumnInfo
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
    @ColumnInfo(defaultValue = "0") val fileSize: Long = 0L,
    @ColumnInfo(defaultValue = "0") val isHidden: Boolean = false
)

// Split out of VideoEntity so that frequent, low-impact writes (playback position
// autosave every few seconds) don't invalidate Room's observeAllVideos() flow, which
// used to trigger a full grid regroup/sort on every autosave tick.
@Entity(tableName = "progress")
data class ProgressEntity(
    @PrimaryKey val filePath: String,
    val lastPosition: Long = 0L,
    val duration: Long = 0L,
    val previewTimestamp: Long = 0L
)

@Entity(tableName = "usage_stats")
data class UsageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val filePath: String,
    val videoTitle: String,
    val categoryName: String,
    val timestamp: Long,
    val durationWatched: Long
)

data class VideoUsageStats(
    val filePath: String,
    val videoTitle: String,
    val categoryName: String,
    val totalDuration: Long,
    val playCount: Int
)

data class CategoryUsageStats(
    val categoryName: String,
    val totalDuration: Long
)

@Dao
interface VideoDao {
    @Query("SELECT * FROM videos WHERE folderPath = :folderPath")
    suspend fun getVideosInFolder(folderPath: String): List<VideoEntity>

    @Query("SELECT * FROM videos WHERE isFavorite = 1")
    suspend fun getFavoriteVideos(): List<VideoEntity>

    @Query("SELECT COUNT(*) FROM videos WHERE isFavorite = 1")
    suspend fun getFavoriteCount(): Int

    @Query("SELECT * FROM videos WHERE isFavorite = 1")
    fun observeFavoriteVideos(): Flow<List<VideoEntity>>

    @Query("UPDATE videos SET isFavorite = :isFavorite WHERE filePath = :filePath")
    suspend fun updateFavorite(filePath: String, isFavorite: Boolean)

    // Single statement, so the limit check and the write can't interleave with another tap.
    @Query("UPDATE videos SET isFavorite = 1 WHERE filePath = :filePath AND (SELECT COUNT(*) FROM videos WHERE isFavorite = 1) < :limit")
    suspend fun favoriteIfUnderLimit(filePath: String, limit: Int): Int

    @Query("UPDATE videos SET isHidden = :isHidden WHERE filePath = :filePath")
    suspend fun updateHidden(filePath: String, isHidden: Boolean)

    @Query("SELECT * FROM videos")
    suspend fun getAllVideos(): List<VideoEntity>

    @Query("SELECT filePath FROM videos")
    suspend fun getAllPaths(): List<String>

    @Query("SELECT thumbnail FROM videos")
    suspend fun getAllThumbnails(): List<String>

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

@Dao
interface ProgressDao {
    // Returns rows affected so callers can fall back to an insert when no row exists yet
    // (a video that has never been played has no progress row).
    @Query("UPDATE progress SET lastPosition = :position, duration = :duration WHERE filePath = :filePath")
    suspend fun updateProgress(filePath: String, position: Long, duration: Long): Int

    @Query("UPDATE progress SET previewTimestamp = :timestamp WHERE filePath = :filePath")
    suspend fun updatePreviewTimestamp(filePath: String, timestamp: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(progress: ProgressEntity)

    @Query("SELECT * FROM progress WHERE filePath = :filePath")
    suspend fun getProgress(filePath: String): ProgressEntity?

    @Query("SELECT * FROM progress WHERE filePath IN (:paths)")
    suspend fun getProgressByPaths(paths: List<String>): List<ProgressEntity>

    @Query("SELECT * FROM progress")
    suspend fun getAllProgress(): List<ProgressEntity>

    @Query("DELETE FROM progress WHERE filePath = :filePath")
    suspend fun deleteProgress(filePath: String)
}

@Dao
interface UsageDao {
    @Insert
    suspend fun insertUsage(usage: UsageEntity)

    @Query("SELECT filePath, videoTitle, categoryName, SUM(durationWatched) as totalDuration, COUNT(*) as playCount FROM usage_stats GROUP BY filePath ORDER BY totalDuration DESC LIMIT :limit")
    suspend fun getTopVideos(limit: Int): List<VideoUsageStats>

    @Query("SELECT categoryName, SUM(durationWatched) as totalDuration FROM usage_stats GROUP BY categoryName ORDER BY totalDuration DESC")
    suspend fun getCategoryStats(): List<CategoryUsageStats>
    
    @Query("DELETE FROM usage_stats")
    suspend fun clearAllUsage()
}

@Database(entities = [VideoEntity::class, UsageEntity::class, ProgressEntity::class], version = 10, exportSchema = true)
abstract class VideoDatabase : RoomDatabase() {
    abstract fun videoDao(): VideoDao
    abstract fun usageDao(): UsageDao
    abstract fun progressDao(): ProgressDao

    companion object {
        @Volatile
        private var INSTANCE: VideoDatabase? = null

        internal val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE videos ADD COLUMN categoryName TEXT NOT NULL DEFAULT ''")
            }
        }

        internal val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE videos ADD COLUMN fileSize INTEGER NOT NULL DEFAULT 0")
            }
        }

        internal val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE videos ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0")
            }
        }

        internal val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS usage_stats (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        filePath TEXT NOT NULL,
                        videoTitle TEXT NOT NULL,
                        categoryName TEXT NOT NULL,
                        timestamp INTEGER NOT NULL,
                        durationWatched INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_videos_categoryName ON videos(categoryName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_videos_folderPath ON videos(folderPath)")
            }
        }

        internal val MIGRATION_9_10 = object : androidx.room.migration.Migration(9, 10) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                // Versions 6-8 could create this table without SQL DEFAULT clauses,
                // even though the Kotlin properties had default values. Newer Room
                // versions validate those clauses and reject such databases when the
                // entity declares @ColumnInfo(defaultValue = "0"). Rebuild the table
                // into one canonical shape while preserving every video row.
                db.execSQL(
                    """
                    CREATE TABLE videos_new (
                        filePath TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        thumbnail TEXT NOT NULL,
                        lastPosition INTEGER NOT NULL,
                        duration INTEGER NOT NULL,
                        previewTimestamp INTEGER NOT NULL,
                        folderPath TEXT NOT NULL,
                        lastModified INTEGER NOT NULL,
                        categoryName TEXT NOT NULL,
                        isFavorite INTEGER NOT NULL,
                        fileSize INTEGER NOT NULL DEFAULT 0,
                        isHidden INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO videos_new (
                        filePath, title, thumbnail, lastPosition, duration,
                        previewTimestamp, folderPath, lastModified, categoryName,
                        isFavorite, fileSize, isHidden
                    )
                    SELECT
                        filePath, title, thumbnail, lastPosition, duration,
                        previewTimestamp, folderPath, lastModified, categoryName,
                        isFavorite, fileSize, isHidden
                    FROM videos
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE videos")
                db.execSQL("ALTER TABLE videos_new RENAME TO videos")
                db.execSQL("CREATE INDEX index_videos_categoryName ON videos(categoryName)")
                db.execSQL("CREATE INDEX index_videos_folderPath ON videos(folderPath)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS progress (
                        filePath TEXT NOT NULL PRIMARY KEY,
                        lastPosition INTEGER NOT NULL,
                        duration INTEGER NOT NULL,
                        previewTimestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO progress (filePath, lastPosition, duration, previewTimestamp)
                    SELECT filePath, lastPosition, duration, previewTimestamp FROM videos
                    """.trimIndent()
                )
            }
        }

        private val UNMIGRATABLE_VERSIONS = intArrayOf(1, 2, 3)

        internal val ALL_MIGRATIONS = arrayOf(
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10
        )

        fun getDatabase(context: Context): VideoDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    VideoDatabase::class.java,
                    "video_database"
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    // Only databases older than the first migration have no upgrade path. Any
                    // newer version must migrate, so a missing migration fails loudly instead
                    // of silently wiping favorites and hidden videos.
                    .fallbackToDestructiveMigrationFrom(true, *UNMIGRATABLE_VERSIONS)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

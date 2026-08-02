package com.kidovid.offlinevideoplayer.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VideoDatabaseMigrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun everySupportedDatabaseVersionMigratesToVersionTenWithoutLosingVideoData() {
        for (startVersion in 4..9) {
            val name = "migration-$startVersion-to-10.db"
            createLegacyDatabase(name, startVersion, includeDefaults = true)

            val database = openMigratedDatabase(name)
            try {
                val video = runBlocking { database.videoDao().getVideo(VIDEO_PATH) }
                val progress = runBlocking { database.progressDao().getProgress(VIDEO_PATH) }

                assertEquals("Video", video?.title)
                assertEquals(if (startVersion >= 5) "Learning" else "", video?.categoryName)
                assertEquals(if (startVersion >= 6) 42L else 0L, video?.fileSize)
                assertFalse(video?.isHidden ?: true)
                assertEquals(3_000L, progress?.lastPosition)
                assertEquals(60_000L, progress?.duration)
                assertEquals(8_000L, progress?.previewTimestamp)
                assertCanonicalIndexes(database.openHelper.writableDatabase)
            } finally {
                database.close()
                context.deleteDatabase(name)
            }
        }
    }

    @Test
    fun versionNineMigrationRepairsMissingSqlDefaultsAndPreservesRows() {
        val name = "migration-malformed-9-to-10.db"
        createLegacyDatabase(name, 9, includeDefaults = false)

        val database = openMigratedDatabase(name)
        try {
            val sql = tableSql(database.openHelper.writableDatabase, "videos")
            val video = runBlocking { database.videoDao().getVideo(VIDEO_PATH) }

            assertTrue(sql.contains("fileSize INTEGER NOT NULL DEFAULT 0"))
            assertTrue(sql.contains("isHidden INTEGER NOT NULL DEFAULT 0"))
            assertEquals(42L, video?.fileSize)
            assertEquals("Learning", video?.categoryName)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun freshVersionTenDatabaseSupportsAllDaos() {
        val database = Room.inMemoryDatabaseBuilder(context, VideoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                database.videoDao().insertVideo(
                    VideoEntity(
                        filePath = VIDEO_PATH,
                        title = "Video",
                        thumbnail = "",
                        lastPosition = 0L,
                        duration = 60_000L,
                        previewTimestamp = -1L,
                        folderPath = "folder",
                        lastModified = 1L
                    )
                )
                database.progressDao().insertIfAbsent(ProgressEntity(VIDEO_PATH, 1_000L, 60_000L))
                database.usageDao().insertUsage(
                    UsageEntity(
                        filePath = VIDEO_PATH,
                        videoTitle = "Video",
                        categoryName = "Learning",
                        timestamp = 1L,
                        durationWatched = 2_000L
                    )
                )
            }

            assertEquals(1, runBlocking { database.videoDao().getAllVideos() }.size)
            assertEquals(1_000L, runBlocking { database.progressDao().getProgress(VIDEO_PATH) }?.lastPosition)
            assertEquals(1, runBlocking { database.usageDao().getTopVideos(10) }.single().playCount)
        } finally {
            database.close()
        }
    }

    private fun openMigratedDatabase(name: String): VideoDatabase {
        return Room.databaseBuilder(context, VideoDatabase::class.java, name)
            .addMigrations(*VideoDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
            .also { it.openHelper.writableDatabase }
    }

    private fun createLegacyDatabase(name: String, version: Int, includeDefaults: Boolean) {
        context.deleteDatabase(name)
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(name)
            .callback(
                object : SupportSQLiteOpenHelper.Callback(version) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        createVideoTable(db, version, includeDefaults)
                        if (version >= 8) createUsageTable(db)
                        if (version >= 9) {
                            db.execSQL("CREATE INDEX index_videos_categoryName ON videos(categoryName)")
                            db.execSQL("CREATE INDEX index_videos_folderPath ON videos(folderPath)")
                        }
                        insertLegacyVideo(db, version)
                    }

                    override fun onUpgrade(
                        db: SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int
                    ) = error("Legacy fixture should not upgrade while being created")
                }
            )
            .build()

        FrameworkSQLiteOpenHelperFactory().create(configuration).use { helper ->
            helper.writableDatabase
        }
    }

    private fun createVideoTable(
        db: SupportSQLiteDatabase,
        version: Int,
        includeDefaults: Boolean
    ) {
        val columns = mutableListOf(
            "filePath TEXT NOT NULL PRIMARY KEY",
            "title TEXT NOT NULL",
            "thumbnail TEXT NOT NULL",
            "lastPosition INTEGER NOT NULL",
            "duration INTEGER NOT NULL",
            "previewTimestamp INTEGER NOT NULL",
            "folderPath TEXT NOT NULL",
            "lastModified INTEGER NOT NULL",
            "isFavorite INTEGER NOT NULL"
        )
        if (version >= 5) columns += "categoryName TEXT NOT NULL"
        if (version >= 6) {
            columns += if (includeDefaults) {
                "fileSize INTEGER NOT NULL DEFAULT 0"
            } else {
                "fileSize INTEGER NOT NULL"
            }
        }
        if (version >= 7) {
            columns += if (includeDefaults) {
                "isHidden INTEGER NOT NULL DEFAULT 0"
            } else {
                "isHidden INTEGER NOT NULL"
            }
        }
        db.execSQL("CREATE TABLE videos (${columns.joinToString()})")
    }

    private fun createUsageTable(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE usage_stats (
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

    private fun insertLegacyVideo(db: SupportSQLiteDatabase, version: Int) {
        val columns = mutableListOf(
            "filePath",
            "title",
            "thumbnail",
            "lastPosition",
            "duration",
            "previewTimestamp",
            "folderPath",
            "lastModified",
            "isFavorite"
        )
        val values = mutableListOf(
            "'$VIDEO_PATH'",
            "'Video'",
            "''",
            "3000",
            "60000",
            "8000",
            "'folder'",
            "123",
            "1"
        )
        if (version >= 5) {
            columns += "categoryName"
            values += "'Learning'"
        }
        if (version >= 6) {
            columns += "fileSize"
            values += "42"
        }
        if (version >= 7) {
            columns += "isHidden"
            values += "0"
        }
        db.execSQL(
            "INSERT INTO videos (${columns.joinToString()}) VALUES (${values.joinToString()})"
        )
    }

    private fun assertCanonicalIndexes(db: SupportSQLiteDatabase) {
        val names = mutableSetOf<String>()
        db.query("PRAGMA index_list(videos)").use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) names += cursor.getString(nameIndex)
        }
        assertTrue("index_videos_categoryName" in names)
        assertTrue("index_videos_folderPath" in names)
    }

    private fun tableSql(db: SupportSQLiteDatabase, table: String): String {
        db.query(
            "SELECT sql FROM sqlite_master WHERE type = 'table' AND name = ?",
            arrayOf(table)
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            return cursor.getString(0)
        }
    }

    private companion object {
        const val VIDEO_PATH = "content://test/video.mp4"
    }
}

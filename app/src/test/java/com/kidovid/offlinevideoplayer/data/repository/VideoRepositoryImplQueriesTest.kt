package com.kidovid.offlinevideoplayer.data.repository

import android.content.Context
import com.kidovid.offlinevideoplayer.data.local.ProgressDao
import com.kidovid.offlinevideoplayer.data.local.ProgressEntity
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import com.kidovid.offlinevideoplayer.data.local.VideoEntity
import com.kidovid.offlinevideoplayer.data.scanner.ScanUpdate
import com.kidovid.offlinevideoplayer.data.scanner.VideoScanner
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Covers the read queries, write delegations and scanner pass-through that [VideoRepositoryImplTest] does not. */
class VideoRepositoryImplQueriesTest {
    private val videoDao = mockk<VideoDao>(relaxed = true)
    private val progressDao = mockk<ProgressDao>(relaxed = true)
    private val videoScanner = mockk<VideoScanner>(relaxed = true)
    private val repository = VideoRepositoryImpl(videoDao, progressDao, videoScanner)
    private val context = mockk<Context>()

    @Test
    fun `favorites are joined with progress looked up only for those paths`() = runTest {
        coEvery { videoDao.getFavoriteVideos() } returns listOf(entity("a"), entity("b"))
        coEvery { progressDao.getProgressByPaths(listOf("a", "b")) } returns listOf(
            ProgressEntity("b", lastPosition = 900L, duration = 5_000L)
        )

        val favorites = repository.getFavoriteVideos().associateBy { it.filePath }

        assertEquals(0L, favorites.getValue("a").lastPosition)
        assertEquals(900L, favorites.getValue("b").lastPosition)
    }

    @Test
    fun `observeFavoriteVideos emits favorites with their progress`() = runTest {
        every { videoDao.observeFavoriteVideos() } returns flowOf(listOf(entity("a")))
        coEvery { progressDao.getProgressByPaths(listOf("a")) } returns listOf(
            ProgressEntity("a", lastPosition = 300L, duration = 8_000L, previewTimestamp = 40L)
        )

        val item = repository.observeFavoriteVideos().first().single()

        assertEquals(300L, item.lastPosition)
        assertEquals(8_000L, item.duration)
        assertEquals(40L, item.previewTimestamp)
    }

    @Test
    fun `getVideosByPaths returns only stored videos and merges progress`() = runTest {
        coEvery { videoDao.getVideosByPaths(listOf("a", "missing")) } returns listOf(entity("a"))
        coEvery { progressDao.getProgressByPaths(listOf("a", "missing")) } returns listOf(
            ProgressEntity("a", lastPosition = 77L, duration = 1_000L)
        )

        val items = repository.getVideosByPaths(listOf("a", "missing"))

        assertEquals(listOf("a"), items.map { it.filePath })
        assertEquals(77L, items.single().lastPosition)
    }

    @Test
    fun `getVideo returns the video joined with its progress`() = runTest {
        coEvery { videoDao.getVideo("a") } returns entity("a", duration = 2_000L)
        coEvery { progressDao.getProgress("a") } returns ProgressEntity("a", lastPosition = 500L, duration = 9_000L)

        val item = repository.getVideo("a")!!

        assertEquals(500L, item.lastPosition)
        assertEquals(9_000L, item.duration)
    }

    @Test
    fun `a video that was never played keeps the scanned duration and a zero position`() = runTest {
        coEvery { videoDao.getVideo("a") } returns entity("a", duration = 2_000L)
        coEvery { progressDao.getProgress("a") } returns null

        val item = repository.getVideo("a")!!

        assertEquals(0L, item.lastPosition)
        assertEquals(2_000L, item.duration)
    }

    @Test
    fun `updatePreviewTimestamp does not insert when the row was updated`() = runTest {
        coEvery { progressDao.updatePreviewTimestamp("a", 5L) } returns 1

        repository.updatePreviewTimestamp("a", 5L)

        coVerify(exactly = 0) { progressDao.insertIfAbsent(any()) }
    }

    @Test
    fun `favorite and hidden flags and the favorite count go straight to the dao`() = runTest {
        coEvery { videoDao.getFavoriteCount() } returns 7

        repository.updateFavorite("a", true)
        repository.updateHidden("a", true)

        coVerify { videoDao.updateFavorite("a", true) }
        coVerify { videoDao.updateHidden("a", true) }
        assertEquals(7, repository.getFavoriteCount())
    }

    @Test
    fun `insertVideo saves a new video with a zero lastModified`() = runTest {
        coEvery { videoDao.getVideo("new") } returns null
        val saved = slot<VideoEntity>()

        repository.insertVideo(VideoItem(filePath = "new", title = "New", thumbnail = "", duration = 1L, folderPath = "f", categoryName = "c"))

        coVerify { videoDao.insertVideo(capture(saved)) }
        assertEquals(0L, saved.captured.lastModified)
        assertEquals("New", saved.captured.title)
    }

    @Test
    fun `scanning and thumbnail cache work are delegated to the scanner`() = runTest {
        val updates = flowOf(ScanUpdate.Progress(1, 2, "Folder"))
        every { videoScanner.scanCategories(context, setOf("f"), true) } returns updates
        coEvery { videoScanner.getThumbnailCacheSize(context) } returns 1_234L

        assertTrue(repository.scanCategories(context, setOf("f"), true).first() is ScanUpdate.Progress)
        assertEquals(1_234L, repository.getThumbnailCacheSize(context))
        repository.cleanupUnusedThumbnails(context)

        coVerify { videoScanner.cleanupUnusedThumbnails(context) }
    }

    private fun entity(path: String, duration: Long = 10_000L) = VideoEntity(
        filePath = path,
        title = "Title $path",
        thumbnail = "",
        lastPosition = 0L,
        duration = duration,
        previewTimestamp = -1L,
        folderPath = "folder",
        lastModified = 1L,
        categoryName = "Category",
        isFavorite = true,
        fileSize = 10L,
        isHidden = false,
    )
}

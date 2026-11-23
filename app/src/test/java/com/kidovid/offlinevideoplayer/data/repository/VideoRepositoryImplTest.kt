package com.kidovid.offlinevideoplayer.data.repository

import com.kidovid.offlinevideoplayer.data.local.ProgressDao
import com.kidovid.offlinevideoplayer.data.local.ProgressEntity
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import com.kidovid.offlinevideoplayer.data.local.VideoEntity
import com.kidovid.offlinevideoplayer.data.scanner.VideoScanner
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoRepositoryImplTest {
    private val videoDao = mockk<VideoDao>(relaxed = true)
    private val progressDao = mockk<ProgressDao>(relaxed = true)
    private val videoScanner = mockk<VideoScanner>(relaxed = true)
    private val repository = VideoRepositoryImpl(videoDao, progressDao, videoScanner)

    @Test
    fun `getAllVideos merges progress data into video metadata`() = runTest {
        coEvery { videoDao.getAllVideos() } returns listOf(entity(duration = 20_000L))
        coEvery { progressDao.getAllProgress() } returns listOf(
            ProgressEntity("video-1", lastPosition = 4_000L, duration = 30_000L, previewTimestamp = 7_000L)
        )

        val result = repository.getAllVideos().single()

        assertEquals(4_000L, result.lastPosition)
        assertEquals(30_000L, result.duration)
        assertEquals(7_000L, result.previewTimestamp)
    }

    @Test
    fun `observeAllVideos falls back to scanned duration when progress duration is zero`() = runTest {
        coEvery { videoDao.observeAllVideos() } returns flowOf(listOf(entity(duration = 20_000L)))
        coEvery { progressDao.getAllProgress() } returns listOf(
            ProgressEntity("video-1", lastPosition = 2_000L, duration = 0L)
        )

        val result = repository.observeAllVideos().first().single()

        assertEquals(2_000L, result.lastPosition)
        assertEquals(20_000L, result.duration)
    }

    @Test
    fun `free user cannot add a favorite after reaching the limit`() = runTest {
        coEvery { videoDao.favoriteIfUnderLimit(any(), any()) } returns 0

        val toggled = repository.toggleFavoriteWithLimit(item(isFavorite = false), false, 3)

        assertFalse(toggled)
        coVerify(exactly = 0) { videoDao.updateFavorite(any(), any()) }
    }

    @Test
    fun `premium user can add a favorite regardless of free limit`() = runTest {
        val toggled = repository.toggleFavoriteWithLimit(item(isFavorite = false), true, 3)

        assertTrue(toggled)
        coVerify { videoDao.updateFavorite("video-1", true) }
        coVerify(exactly = 0) { videoDao.getFavoriteCount() }
    }

    @Test
    fun `free user can remove a favorite while at the limit`() = runTest {
        val toggled = repository.toggleFavoriteWithLimit(item(isFavorite = true), false, 3)

        assertTrue(toggled)
        coVerify { videoDao.updateFavorite("video-1", false) }
        coVerify(exactly = 0) { videoDao.getFavoriteCount() }
    }

    @Test
    fun `updateProgress inserts a row when no progress row exists`() = runTest {
        coEvery { progressDao.updateProgress("video-1", 12L, 40L) } returns 0
        val inserted = slot<ProgressEntity>()

        repository.updateProgress("video-1", 12L, 40L)

        coVerify { progressDao.insertIfAbsent(capture(inserted)) }
        assertEquals(ProgressEntity("video-1", 12L, 40L), inserted.captured)
    }

    @Test
    fun `updateProgress does not insert when update succeeds`() = runTest {
        coEvery { progressDao.updateProgress("video-1", 12L, 40L) } returns 1

        repository.updateProgress("video-1", 12L, 40L)

        coVerify(exactly = 0) { progressDao.insertIfAbsent(any()) }
    }

    @Test
    fun `updatePreviewTimestamp inserts a row when no progress row exists`() = runTest {
        coEvery { progressDao.updatePreviewTimestamp("video-1", 9L) } returns 0
        val inserted = slot<ProgressEntity>()

        repository.updatePreviewTimestamp("video-1", 9L)

        coVerify { progressDao.insertIfAbsent(capture(inserted)) }
        assertEquals(9L, inserted.captured.previewTimestamp)
    }

    @Test
    fun `insertVideo preserves the scanner lastModified value already stored`() = runTest {
        coEvery { videoDao.getVideo("video-1") } returns entity(lastModified = 99L)
        val inserted = slot<VideoEntity>()

        repository.insertVideo(item())

        coVerify { videoDao.insertVideo(capture(inserted)) }
        assertEquals(99L, inserted.captured.lastModified)
    }

    @Test
    fun `deleteVideo removes video and progress rows`() = runTest {
        repository.deleteVideo("video-1")

        coVerify { videoDao.deleteVideo("video-1") }
        coVerify { progressDao.deleteProgress("video-1") }
    }

    @Test
    fun `getVideo returns null without querying progress when metadata is missing`() = runTest {
        coEvery { videoDao.getVideo("missing") } returns null

        assertNull(repository.getVideo("missing"))
        coVerify(exactly = 0) { progressDao.getProgress(any()) }
    }

    private fun entity(
        duration: Long = 10_000L,
        lastModified: Long = 1L
    ) = VideoEntity(
        filePath = "video-1",
        title = "Video",
        thumbnail = "thumb",
        lastPosition = 0L,
        duration = duration,
        previewTimestamp = -1L,
        folderPath = "folder",
        lastModified = lastModified,
        categoryName = "Category",
        isFavorite = false,
        fileSize = 10L,
        isHidden = false
    )

    private fun item(isFavorite: Boolean = false) = VideoItem(
        filePath = "video-1",
        title = "Video",
        thumbnail = "thumb",
        duration = 10_000L,
        isFavorite = isFavorite,
        folderPath = "folder",
        categoryName = "Category"
    )
}

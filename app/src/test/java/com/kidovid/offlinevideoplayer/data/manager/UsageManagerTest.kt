package com.kidovid.offlinevideoplayer.data.manager

import com.kidovid.offlinevideoplayer.data.local.CategoryUsageStats
import com.kidovid.offlinevideoplayer.data.local.UsageDao
import com.kidovid.offlinevideoplayer.data.local.UsageEntity
import com.kidovid.offlinevideoplayer.data.local.VideoUsageStats
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageManagerTest {
    private val usageDao = mockk<UsageDao>(relaxed = true)
    private val manager = UsageManager(usageDao) { 123_456L }
    private val video = VideoItem("video", "Title", "")

    @Test
    fun `recordUsage ignores sessions shorter than one second`() = runTest {
        manager.recordUsage(video, "Learning", 999L)

        coVerify(exactly = 0) { usageDao.insertUsage(any()) }
    }

    @Test
    fun `recordUsage stores video category duration and injected timestamp`() = runTest {
        val captured = slot<UsageEntity>()

        manager.recordUsage(video, "Learning", 1_000L)

        coVerify { usageDao.insertUsage(capture(captured)) }
        assertEquals("video", captured.captured.filePath)
        assertEquals("Title", captured.captured.videoTitle)
        assertEquals("Learning", captured.captured.categoryName)
        assertEquals(1_000L, captured.captured.durationWatched)
        assertEquals(123_456L, captured.captured.timestamp)
    }

    @Test
    fun `getTopVideos uses default limit of ten`() = runTest {
        val expected = listOf(VideoUsageStats("video", "Title", "Learning", 5_000L, 2))
        coEvery { usageDao.getTopVideos(10) } returns expected

        assertEquals(expected, manager.getTopVideos())
    }

    @Test
    fun `getCategoryStats delegates to usage dao`() = runTest {
        val expected = listOf(CategoryUsageStats("Learning", 5_000L))
        coEvery { usageDao.getCategoryStats() } returns expected

        assertEquals(expected, manager.getCategoryStats())
    }

    @Test
    fun `clearUsage deletes all usage rows`() = runTest {
        manager.clearUsage()

        coVerify { usageDao.clearAllUsage() }
    }
}

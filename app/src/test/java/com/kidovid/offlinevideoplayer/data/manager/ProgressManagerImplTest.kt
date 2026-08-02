package com.kidovid.offlinevideoplayer.data.manager

import com.kidovid.offlinevideoplayer.data.local.ProgressDao
import com.kidovid.offlinevideoplayer.data.local.ProgressEntity
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import com.kidovid.offlinevideoplayer.data.local.VideoEntity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressManagerImplTest {
    private val videoDao = mockk<VideoDao>(relaxed = true)
    private val progressDao = mockk<ProgressDao>(relaxed = true)
    private val manager = ProgressManagerImpl(videoDao, progressDao)

    @Test
    fun `saveProgress inserts when update finds no row`() = runTest {
        coEvery { progressDao.updateProgress("video", 10L, 20L) } returns 0
        val inserted = slot<ProgressEntity>()

        manager.saveProgress("video", 10L, 20L)

        coVerify { progressDao.insertIfAbsent(capture(inserted)) }
        assertEquals(ProgressEntity("video", 10L, 20L), inserted.captured)
    }

    @Test
    fun `saveProgress skips insert when update succeeds`() = runTest {
        coEvery { progressDao.updateProgress(any(), any(), any()) } returns 1

        manager.saveProgress("video", 10L, 20L)

        coVerify(exactly = 0) { progressDao.insertIfAbsent(any()) }
    }

    @Test
    fun `getProgress uses progress duration when it is positive`() = runTest {
        coEvery { progressDao.getProgress("video") } returns ProgressEntity("video", 10L, 20L)

        assertEquals(10L to 20L, manager.getProgress("video"))
        coVerify(exactly = 0) { videoDao.getVideo(any()) }
    }

    @Test
    fun `getProgress falls back to scanned video duration`() = runTest {
        coEvery { progressDao.getProgress("video") } returns ProgressEntity("video", 10L, 0L)
        coEvery { videoDao.getVideo("video") } returns videoEntity(duration = 30L)

        assertEquals(10L to 30L, manager.getProgress("video"))
    }

    @Test
    fun `getProgress returns zeroes when neither row exists`() = runTest {
        coEvery { progressDao.getProgress("missing") } returns null
        coEvery { videoDao.getVideo("missing") } returns null

        assertEquals(0L to 0L, manager.getProgress("missing"))
    }

    @Test
    fun `savePreviewTimestamp inserts when update finds no row`() = runTest {
        coEvery { progressDao.updatePreviewTimestamp("video", 55L) } returns 0

        manager.savePreviewTimestamp("video", 55L)

        coVerify {
            progressDao.insertIfAbsent(match { it.filePath == "video" && it.previewTimestamp == 55L })
        }
    }

    @Test
    fun `getPreviewTimestamp returns minus one when progress is absent`() = runTest {
        coEvery { progressDao.getProgress("missing") } returns null

        assertEquals(-1L, manager.getPreviewTimestamp("missing"))
    }

    private fun videoEntity(duration: Long) = VideoEntity(
        filePath = "video",
        title = "Video",
        thumbnail = "",
        lastPosition = 0L,
        duration = duration,
        previewTimestamp = -1L,
        folderPath = "",
        lastModified = 0L
    )
}

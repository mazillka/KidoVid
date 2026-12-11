package com.kidovid.offlinevideoplayer.data.scanner

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import com.kidovid.offlinevideoplayer.data.local.VideoEntity
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Scans real folders on disk. Only Android's Log, Uri and MediaMetadataRetriever are faked. */
class VideoScannerScanTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val videoDao = mockk<VideoDao>(relaxed = true)
    private val settings = mockk<SettingsManager>()
    private val context = mockk<Context>()
    private val scanner = VideoScanner(videoDao, settings)

    @Before
    fun setUp() {
        mockkStatic(Log::class)
        every { Log.d(any(), any()) } returns 0
        every { Log.e(any(), any(), any()) } returns 0
        mockkStatic(Uri::class)
        every { Uri.fromFile(any()) } returns mockk()
        mockkConstructor(MediaMetadataRetriever::class)
        every { anyConstructed<MediaMetadataRetriever>().setDataSource(any<Context>(), any()) } returns Unit
        every { anyConstructed<MediaMetadataRetriever>().extractMetadata(any()) } returns "5000"
        every { anyConstructed<MediaMetadataRetriever>().getFrameAtTime(any<Long>(), any()) } returns null
        every { anyConstructed<MediaMetadataRetriever>().frameAtTime } returns null
        every { anyConstructed<MediaMetadataRetriever>().release() } returns Unit

        every { context.getString(any()) } returns "Other"
        every { settings.isRandomPreviewsEnabled() } returns false
        coEvery { videoDao.getAllPaths() } returns emptyList()
        coEvery { videoDao.getVideosByPaths(any()) } returns emptyList()
    }

    @After
    fun tearDown() = unmockkAll()

    private fun root(name: String = "Movies") = folder.newFolder(name)

    private fun File.video(name: String, bytes: Int = 10): File =
        File(this, name).also { it.parentFile.mkdirs(); it.writeBytes(ByteArray(bytes)) }

    private suspend fun scan(root: File, force: Boolean = false) =
        scanner.scanCategories(context, setOf(root.absolutePath), force).toList()

    private fun insertedEntities(): List<VideoEntity> {
        val captured = slot<List<VideoEntity>>()
        coVerify { videoDao.insertVideos(capture(captured)) }
        return captured.captured
    }

    @Test
    fun `no folders deletes everything that was indexed and reports empty progress`() = runTest {
        coEvery { videoDao.getAllPaths() } returns listOf("/old/a.mp4", "/old/b.mp4")

        val updates = scanner.scanCategories(context, emptySet()).toList()

        assertEquals(listOf(ScanUpdate.Progress(0, 0, "")), updates)
        coVerify { videoDao.deleteVideosByPaths(listOf("/old/a.mp4", "/old/b.mp4")) }
    }

    @Test
    fun `only supported video files are indexed and nothing else`() = runTest {
        val movies = root()
        movies.video("one.mp4")
        movies.video("two.MKV")
        movies.video("notes.txt")
        movies.video("cover.jpg")

        scan(movies)

        assertEquals(setOf("one.mp4", "two.MKV"), insertedEntities().map { it.title }.toSet())
    }

    @Test
    fun `root videos use the root folder name and subfolder videos use their own folder name at any depth`() = runTest {
        val movies = root("Movies")
        movies.video("top.mp4")
        movies.video("Cartoons/cat.mp4")
        movies.video("Cartoons/deep/er/dog.mp4")

        scan(movies)

        val byTitle = insertedEntities().associate { it.title to it.categoryName }
        assertEquals("Movies", byTitle["top.mp4"])
        assertEquals("Cartoons", byTitle["cat.mp4"])
        assertEquals("Cartoons", byTitle["dog.mp4"])
    }

    @Test
    fun `the same video in two folders is indexed once`() = runTest {
        val movies = root()
        movies.video("A/clip.mp4", bytes = 20)
        movies.video("B/clip.mp4", bytes = 20)
        movies.video("B/other.mp4", bytes = 20)

        scan(movies)

        assertEquals(listOf("clip.mp4", "other.mp4"), insertedEntities().map { it.title }.sorted())
    }

    @Test
    fun `videos that disappeared from disk are removed from the index`() = runTest {
        val movies = root()
        val kept = movies.video("kept.mp4")
        coEvery { videoDao.getAllPaths() } returns listOf(kept.absolutePath, "/gone/deleted.mp4")

        scan(movies)

        coVerify { videoDao.deleteVideosByPaths(listOf("/gone/deleted.mp4")) }
    }

    @Test
    fun `an unchanged video is not written again`() = runTest {
        val movies = root()
        val file = movies.video("same.mp4")
        coEvery { videoDao.getVideosByPaths(any()) } returns listOf(entity(file, lastModified = file.lastModified()))

        scan(movies)

        coVerify(exactly = 0) { videoDao.insertVideos(any()) }
    }

    @Test
    fun `force regenerate rewrites an unchanged video`() = runTest {
        val movies = root()
        val file = movies.video("same.mp4")
        coEvery { videoDao.getVideosByPaths(any()) } returns listOf(entity(file, lastModified = file.lastModified()))

        scan(movies, force = true)

        assertEquals(listOf("same.mp4"), insertedEntities().map { it.title })
    }

    @Test
    fun `a changed video keeps favorite hidden and last position`() = runTest {
        val movies = root()
        val file = movies.video("edited.mp4")
        coEvery { videoDao.getVideosByPaths(any()) } returns listOf(
            entity(file, lastModified = file.lastModified() - 1, isFavorite = true, isHidden = true, lastPosition = 1_234L)
        )

        scan(movies)

        val saved = insertedEntities().single()
        assertTrue(saved.isFavorite)
        assertTrue(saved.isHidden)
        assertEquals(1_234L, saved.lastPosition)
        assertEquals(5_000L, saved.duration)
    }

    @Test
    fun `progress ends at the number of unique videos found`() = runTest {
        val movies = root()
        movies.video("a.mp4", bytes = 1)
        movies.video("b.mp4", bytes = 2)
        movies.video("c.mp4", bytes = 3)

        val updates = scan(movies).filterIsInstance<ScanUpdate.Progress>()

        assertEquals(ScanUpdate.Progress(3, 3, ""), updates.last())
    }

    @Test
    fun `a missing folder is skipped without failing the scan`() = runTest {
        val updates = scanner.scanCategories(context, setOf("/does/not/exist")).toList()

        assertEquals(ScanUpdate.Progress(0, 0, ""), updates.last())
        coVerify(exactly = 0) { videoDao.insertVideos(any()) }
    }

    private fun entity(
        file: File,
        lastModified: Long,
        isFavorite: Boolean = false,
        isHidden: Boolean = false,
        lastPosition: Long = 0L,
    ) = VideoEntity(
        filePath = file.absolutePath,
        title = file.name,
        thumbnail = "",
        lastPosition = lastPosition,
        duration = 1L,
        previewTimestamp = 0L,
        folderPath = file.parent.orEmpty(),
        lastModified = lastModified,
        categoryName = "Movies",
        isFavorite = isFavorite,
        fileSize = file.length(),
        isHidden = isHidden,
    )
}

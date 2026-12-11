package com.kidovid.offlinevideoplayer.data.manager

import android.content.Context
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** Writes through the real [SettingsManagerImpl] and reads the value back from an in-memory store. */
class SettingsManagerImplRoundTripTest {

    private lateinit var manager: SettingsManagerImpl

    @Before
    fun setUp() {
        val context = mockk<Context>()
        every { context.applicationContext } returns context
        every { context.getSharedPreferences(any(), any()) } returns FakeSharedPreferences()
        manager = SettingsManagerImpl(context)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `changes emit for user settings but not for time tracking`() = runTest {
        var emissions = 0
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { manager.changes.collect { emissions++ } }

        manager.setTodayTimeUsed(5_000L)
        manager.setLastSeen(1L, 2L)
        assertEquals(0, emissions)

        manager.setSleepTimer(15)
        assertEquals(1, emissions)
        job.cancel()
    }

    @Test
    fun `fresh install defaults`() {
        assertEquals(0, manager.getSleepTimer())
        assertEquals(0, manager.getDailyTimeLimit())
        assertEquals(0L, manager.getTodayTimeUsed())
        assertEquals("", manager.getLastUsageDate())
        assertEquals(0, manager.getGridColumnsPortrait())
        assertEquals(0, manager.getGridColumnsLandscape())
        assertTrue(manager.getRootFolders().isEmpty())
        assertTrue(manager.getHiddenFolders().isEmpty())
        assertTrue(manager.getCategoryImages().isEmpty())
        assertTrue(manager.isAutoplayNextEnabled())
        assertTrue(manager.isStickyTopBarEnabled())
    }

    @Test
    fun `numeric settings are stored and returned`() {
        manager.setSleepTimer(45)
        manager.setDailyTimeLimit(90)
        manager.setTodayTimeUsed(123_456L)
        manager.setLastUsageDate("2026-12-11")
        manager.setGridColumnsPortrait(3)
        manager.setGridColumnsLandscape(5)

        assertEquals(45, manager.getSleepTimer())
        assertEquals(90, manager.getDailyTimeLimit())
        assertEquals(123_456L, manager.getTodayTimeUsed())
        assertEquals("2026-12-11", manager.getLastUsageDate())
        assertEquals(3, manager.getGridColumnsPortrait())
        assertEquals(5, manager.getGridColumnsLandscape())
    }

    @Test
    fun `every toggle starts on, switches off alone and back on`() {
        val toggles = mapOf<String, Pair<() -> Boolean, (Boolean) -> Unit>>(
            "random previews" to (manager::isRandomPreviewsEnabled to manager::setRandomPreviewsEnabled),
            "player arrows" to (manager::isShowPlayerArrowsEnabled to manager::setShowPlayerArrowsEnabled),
            "sticky top bar" to (manager::isStickyTopBarEnabled to manager::setStickyTopBarEnabled),
            "favorites" to (manager::isShowFavoritesEnabled to manager::setShowFavoritesEnabled),
            "cast" to (manager::isShowCastEnabled to manager::setShowCastEnabled),
            "lock" to (manager::isShowLockEnabled to manager::setShowLockEnabled),
            "autoplay" to (manager::isAutoplayNextEnabled to manager::setAutoplayNextEnabled),
        )

        for ((name, toggle) in toggles) {
            val (read, write) = toggle
            assertTrue("$name should start on", read())
            write(false)
            assertFalse("$name should be off", read())
            val others = toggles.filterKeys { it != name }
            assertTrue("switching $name off must not change the others", others.values.all { it.first() })
            write(true)
            assertTrue("$name should be on again", read())
        }
    }

    @Test
    fun `category images are added replaced and removed by category name`() {
        manager.setCategoryImage("Cartoons", "content://cartoons.png")
        manager.setCategoryImage("Nature", "content://nature.png")
        assertEquals(
            mapOf("Cartoons" to "content://cartoons.png", "Nature" to "content://nature.png"),
            manager.getCategoryImages(),
        )

        manager.setCategoryImage("Cartoons", "content://new.png")
        assertEquals("content://new.png", manager.getCategoryImages()["Cartoons"])

        manager.setCategoryImage("Nature", null)
        assertEquals(mapOf("Cartoons" to "content://new.png"), manager.getCategoryImages())
    }

    @Test
    fun `theme mode round trips for every theme`() {
        for (mode in ThemeMode.entries) {
            manager.setThemeMode(mode)
            assertEquals(mode, manager.getThemeMode())
        }
    }

    @Test
    fun `root folders can be added once and removed`() {
        manager.addRootFolder("content://a")
        manager.addRootFolder("content://a")
        manager.addRootFolder("content://b")
        assertEquals(setOf("content://a", "content://b"), manager.getRootFolders())

        manager.removeRootFolder("content://a")
        manager.removeRootFolder("content://missing")
        assertEquals(setOf("content://b"), manager.getRootFolders())
    }

    @Test
    fun `hidden folders are separate from root folders`() {
        manager.addRootFolder("content://root")
        manager.addHiddenFolder("content://hidden")

        assertEquals(setOf("content://root"), manager.getRootFolders())
        assertEquals(setOf("content://hidden"), manager.getHiddenFolders())

        manager.removeHiddenFolder("content://hidden")
        assertTrue(manager.getHiddenFolders().isEmpty())
        assertEquals(setOf("content://root"), manager.getRootFolders())
    }

    @Test
    fun `last seen stores both clocks together`() {
        manager.setLastSeen(wallMillis = 1_700_000_000_000L, elapsedMillis = 42_000L)

        assertEquals(1_700_000_000_000L, manager.getLastSeenWallMillis())
        assertEquals(42_000L, manager.getLastSeenElapsedMillis())
    }
}

package com.kidovid.offlinevideoplayer.data.manager

import android.content.Context
import android.content.SharedPreferences
import com.kidovid.offlinevideoplayer.BuildConfig
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SettingsManagerImplTest {
    private val context = mockk<Context>()
    private val preferences = mockk<SharedPreferences>()
    private val editor = mockk<SharedPreferences.Editor>(relaxed = true)
    private lateinit var manager: SettingsManagerImpl

    @Before
    fun setUp() {
        every { context.applicationContext } returns context
        every { context.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE) } returns preferences
        every { preferences.edit() } returns editor
        every { preferences.getBoolean(any(), any()) } answers { secondArg() }
        every { preferences.getInt(any(), any()) } answers { secondArg() }
        every { preferences.getLong(any(), any()) } answers { secondArg() }
        every { preferences.getString(any(), any()) } answers { secondArg() }
        every { preferences.getStringSet(any(), any()) } answers { secondArg() }
        manager = SettingsManagerImpl(context)
    }

    @Test
    fun `default values match safe development settings`() {
        assertEquals(BuildConfig.IS_TEST_MODE, manager.isPremium())
        assertEquals(ThemeMode.COLOR, manager.getThemeMode())
        assertTrue(manager.isRandomPreviewsEnabled())
        assertTrue(manager.isShowPlayerArrowsEnabled())
        assertTrue(manager.isShowFavoritesEnabled())
        assertTrue(manager.isShowCastEnabled())
        assertTrue(manager.isShowLockEnabled())
    }

    @Test
    fun `invalid stored theme ordinal falls back to color`() {
        every { preferences.getInt("theme_mode", any()) } returns Int.MAX_VALUE

        assertEquals(ThemeMode.COLOR, manager.getThemeMode())
    }

    @Test
    fun `preferences instance is cached across reads`() {
        manager.getSleepTimer()
        manager.getDailyTimeLimit()

        verify(exactly = 1) {
            context.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        }
    }

    @Test
    fun `addRootFolder preserves existing folders`() {
        every { preferences.getStringSet("root_folders", null) } returns setOf("old")

        manager.addRootFolder("new")

        verify {
            editor.putStringSet("root_folders", match { it == setOf("old", "new") })
        }
    }

    @Test
    fun `removeHiddenFolder preserves other hidden folders`() {
        every { preferences.getStringSet("hidden_folders", null) } returns setOf("keep", "remove")

        manager.removeHiddenFolder("remove")

        verify {
            editor.putStringSet("hidden_folders", match { it == setOf("keep") })
        }
    }

    @Test
    fun `setters write primitive values to expected keys`() {
        manager.setPremium(false)
        manager.setSleepTimer(30)
        manager.setTodayTimeUsed(12_000L)
        manager.setLastUsageDate("2026-08-02")

        verify { editor.putBoolean("is_premium", false) }
        verify { editor.putInt("sleep_timer_minutes", 30) }
        verify { editor.putLong("today_time_used", 12_000L) }
        verify { editor.putString("last_usage_date", "2026-08-02") }
    }
}

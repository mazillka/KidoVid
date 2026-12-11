package com.kidovid.offlinevideoplayer.data.scanner

import android.graphics.Bitmap
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoScannerTest {

    private val videoDao = mockk<VideoDao>()
    private val settingsManager = mockk<SettingsManager>()
    private val scanner = VideoScanner(videoDao, settingsManager, mockk())

    @Test
    fun `extensionsMatch should return true for supported extensions`() {
        val method = scanner.javaClass.getDeclaredMethod("extensionsMatch", String::class.java)
        method.isAccessible = true
        
        assertTrue(method.invoke(scanner, "video.mp4") as Boolean)
        assertTrue(method.invoke(scanner, "movie.MKV") as Boolean)
        assertTrue(method.invoke(scanner, "clip.webm") as Boolean)
    }

    @Test
    fun `extensionsMatch should return false for unsupported extensions`() {
        val method = scanner.javaClass.getDeclaredMethod("extensionsMatch", String::class.java)
        method.isAccessible = true
        
        assertFalse(method.invoke(scanner, "image.jpg") as Boolean)
        assertFalse(method.invoke(scanner, "document.pdf") as Boolean)
        assertFalse(method.invoke(scanner, "noextension") as Boolean)
    }

    @Test
    fun `isBitmapMeaningful should return true for bright bitmap`() {
        val method = scanner.javaClass.getDeclaredMethod("isBitmapMeaningful", Bitmap::class.java)
        method.isAccessible = true
        
        val bitmap = mockk<Bitmap>()
        every { bitmap.width } returns 100
        every { bitmap.height } returns 100
        // Mock getPixel to return a bright color (white: 0xFFFFFFFF)
        every { bitmap.getPixel(any(), any()) } returns 0xFFFFFFFF.toInt()
        
        assertTrue(method.invoke(scanner, bitmap) as Boolean)
    }

    @Test
    fun `isBitmapMeaningful should return false for dark bitmap`() {
        val method = scanner.javaClass.getDeclaredMethod("isBitmapMeaningful", Bitmap::class.java)
        method.isAccessible = true
        
        val bitmap = mockk<Bitmap>()
        every { bitmap.width } returns 100
        every { bitmap.height } returns 100
        // Mock getPixel to return a dark color (black: 0xFF000000)
        every { bitmap.getPixel(any(), any()) } returns 0xFF000000.toInt()
        
        assertFalse(method.invoke(scanner, bitmap) as Boolean)
    }
}

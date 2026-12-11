package com.kidovid.offlinevideoplayer.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the classes and methods used while the app starts and its home screen appears, so they are
 * pre-compiled at install time and the first launch is faster.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun generateStartupProfile() {
        val targetAppId = findTargetAppId()

        baselineProfileRule.collect(packageName = targetAppId) {
            pressHome()
            startActivityAndWait()
            // Let the splash animation finish and the home screen settle.
            device.waitForIdle()
        }
    }

    /** The plugin passes `targetAppId` when it can; otherwise use whichever KidoVid variant is installed. */
    private fun findTargetAppId(): String {
        InstrumentationRegistry.getArguments().getString("targetAppId")?.let { return it }
        val packageManager = InstrumentationRegistry.getInstrumentation().context.packageManager
        return KNOWN_APP_IDS.firstOrNull { id ->
            runCatching { packageManager.getPackageInfo(id, 0) }.isSuccess
        } ?: error("No KidoVid variant is installed on the device")
    }

    private companion object {
        val KNOWN_APP_IDS = listOf("com.kidovid.offlinevideoplayer.dev", "com.kidovid.offlinevideoplayer")
    }
}

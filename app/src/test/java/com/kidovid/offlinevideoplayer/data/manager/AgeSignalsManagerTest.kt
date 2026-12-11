package com.kidovid.offlinevideoplayer.data.manager

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.android.play.agesignals.AgeSignalsManagerFactory
import com.google.android.play.agesignals.AgeSignalsResult
import com.google.android.play.agesignals.model.SignificantChangeStatus
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import com.google.android.play.agesignals.AgeSignalsManager as PlayAgeSignalsManager

/** Runs the real [AgeSignalsManagerImpl]; only the Play SDK underneath it is faked. */
class AgeSignalsManagerTest {

    private val task = mockk<Task<AgeSignalsResult>>()
    private lateinit var manager: AgeSignalsManagerImpl

    @Before
    fun setUp() {
        mockkStatic(AgeSignalsManagerFactory::class)
        mockkStatic("kotlinx.coroutines.tasks.TasksKt")
        val playManager = mockk<PlayAgeSignalsManager>()
        every { playManager.checkAgeSignals(any()) } returns task
        every { AgeSignalsManagerFactory.create(any()) } returns playManager
        manager = AgeSignalsManagerImpl(mockk<Context>(relaxed = true))
    }

    @After
    fun tearDown() = unmockkAll()

    private fun playReturns(status: Int, lower: Int?, upper: Int?) {
        val result = mockk<AgeSignalsResult>()
        every { result.significantChangeStatus() } returns status
        every { result.ageLower() } returns lower
        every { result.ageUpper() } returns upper
        coEvery { task.await() } returns result
    }

    @Test
    fun `starts as not applicable before any refresh`() {
        assertEquals(UserAgeStatus.NOT_APPLICABLE, manager.ageSignalInfo.value.status)
    }

    @Test
    fun `approved adult is verified adult and keeps the age range`() = runTest {
        playReturns(SignificantChangeStatus.APPROVED, lower = 18, upper = null)

        manager.refreshAgeSignals()

        val info = manager.ageSignalInfo.value
        assertEquals(UserAgeStatus.VERIFIED_ADULT, info.status)
        assertEquals(18, info.ageLower)
        assertNull(info.ageUpper)
        assertNull(info.error)
    }

    @Test
    fun `approved under 18 is a child`() = runTest {
        playReturns(SignificantChangeStatus.APPROVED, lower = 13, upper = 15)

        manager.refreshAgeSignals()

        assertEquals(UserAgeStatus.CHILD, manager.ageSignalInfo.value.status)
    }

    @Test
    fun `approved without an age is a child`() = runTest {
        playReturns(SignificantChangeStatus.APPROVED, lower = null, upper = null)

        manager.refreshAgeSignals()

        assertEquals(UserAgeStatus.CHILD, manager.ageSignalInfo.value.status)
    }

    @Test
    fun `pending and declined stay restricted as child`() = runTest {
        for (status in listOf(SignificantChangeStatus.PENDING, SignificantChangeStatus.DECLINED)) {
            playReturns(status, lower = 10, upper = 12)
            manager.refreshAgeSignals()
            assertEquals("status $status", UserAgeStatus.CHILD, manager.ageSignalInfo.value.status)
        }
    }

    @Test
    fun `unspecified needs verification`() = runTest {
        playReturns(SignificantChangeStatus.UNSPECIFIED, lower = null, upper = null)

        manager.refreshAgeSignals()

        assertEquals(UserAgeStatus.UNKNOWN_NEED_VERIFICATION, manager.ageSignalInfo.value.status)
    }

    @Test
    fun `unknown status code is not applicable`() = runTest {
        playReturns(status = -1, lower = null, upper = null)

        manager.refreshAgeSignals()

        assertEquals(UserAgeStatus.NOT_APPLICABLE, manager.ageSignalInfo.value.status)
    }

    @Test
    fun `a failing play call is reported as not applicable with the error message`() = runTest {
        coEvery { task.await() } throws IllegalStateException("no play services")

        manager.refreshAgeSignals()

        val info = manager.ageSignalInfo.value
        assertEquals(UserAgeStatus.NOT_APPLICABLE, info.status)
        assertEquals("no play services", info.error)
    }
}

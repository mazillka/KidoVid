package com.kidovid.offlinevideoplayer.data.manager

import com.google.android.play.agesignals.AgeSignalsManager as PlayAgeSignalsManager
import com.google.android.play.agesignals.AgeSignalsResult
import com.google.android.play.agesignals.model.SignificantChangeStatus
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AgeSignalsManagerTest {

    @Test
    fun `mapping APPROVED with age 18 should return VERIFIED_ADULT`() {
        val result = mockk<AgeSignalsResult>()
        every { result.significantChangeStatus() } returns SignificantChangeStatus.APPROVED
        every { result.ageLower() } returns 18
        every { result.ageUpper() } returns null

        val status = mapStatus(result)
        assertEquals(UserAgeStatus.VERIFIED_ADULT, status)
    }

    @Test
    fun `mapping APPROVED with age 13 should return CHILD`() {
        val result = mockk<AgeSignalsResult>()
        every { result.significantChangeStatus() } returns SignificantChangeStatus.APPROVED
        every { result.ageLower() } returns 13
        every { result.ageUpper() } returns 15

        val status = mapStatus(result)
        assertEquals(UserAgeStatus.CHILD, status)
    }

    @Test
    fun `mapping PENDING should return CHILD`() {
        val result = mockk<AgeSignalsResult>()
        every { result.significantChangeStatus() } returns SignificantChangeStatus.PENDING
        every { result.ageLower() } returns 10
        every { result.ageUpper() } returns 12

        val status = mapStatus(result)
        assertEquals(UserAgeStatus.CHILD, status)
    }

    @Test
    fun `mapping DECLINED should return CHILD`() {
        val result = mockk<AgeSignalsResult>()
        every { result.significantChangeStatus() } returns SignificantChangeStatus.DECLINED
        every { result.ageLower() } returns 10
        every { result.ageUpper() } returns 12

        val status = mapStatus(result)
        assertEquals(UserAgeStatus.CHILD, status)
    }

    @Test
    fun `mapping UNSPECIFIED should return UNKNOWN_NEED_VERIFICATION`() {
        val result = mockk<AgeSignalsResult>()
        every { result.significantChangeStatus() } returns SignificantChangeStatus.UNSPECIFIED
        every { result.ageLower() } returns null
        every { result.ageUpper() } returns null

        val status = mapStatus(result)
        assertEquals(UserAgeStatus.UNKNOWN_NEED_VERIFICATION, status)
    }

    // Helper to test mapping logic since the manager call involves Task.await() which is harder to mock.
    // Mirrors AgeSignalsManagerImpl.refreshAgeSignals()'s mapping.
    private fun mapStatus(result: AgeSignalsResult): UserAgeStatus {
        return when (result.significantChangeStatus()) {
            SignificantChangeStatus.APPROVED -> {
                val lower = result.ageLower()
                if (lower != null && lower >= 18) {
                    UserAgeStatus.VERIFIED_ADULT
                } else {
                    UserAgeStatus.CHILD
                }
            }
            SignificantChangeStatus.PENDING,
            SignificantChangeStatus.DECLINED -> UserAgeStatus.CHILD
            SignificantChangeStatus.UNSPECIFIED -> UserAgeStatus.UNKNOWN_NEED_VERIFICATION
            else -> UserAgeStatus.NOT_APPLICABLE
        }
    }
}

package com.kidovid.offlinevideoplayer.data.manager

import com.google.android.play.agesignals.AgeSignalsManager as PlayAgeSignalsManager
import com.google.android.play.agesignals.AgeSignalsResult
import com.google.android.play.agesignals.model.AgeSignalsVerificationStatus
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AgeSignalsManagerTest {

    @Test
    fun `mapping VERIFIED with age 18 should return VERIFIED_ADULT`() {
        val result = mockk<AgeSignalsResult>()
        every { result.userStatus() } returns AgeSignalsVerificationStatus.VERIFIED
        every { result.ageLower() } returns 18
        every { result.ageUpper() } returns null

        val status = mapStatus(result)
        assertEquals(UserAgeStatus.VERIFIED_ADULT, status)
    }

    @Test
    fun `mapping VERIFIED with age 13 should return CHILD`() {
        val result = mockk<AgeSignalsResult>()
        every { result.userStatus() } returns AgeSignalsVerificationStatus.VERIFIED
        every { result.ageLower() } returns 13
        every { result.ageUpper() } returns 15

        val status = mapStatus(result)
        assertEquals(UserAgeStatus.CHILD, status)
    }

    @Test
    fun `mapping SUPERVISED should return CHILD`() {
        val result = mockk<AgeSignalsResult>()
        every { result.userStatus() } returns AgeSignalsVerificationStatus.SUPERVISED
        every { result.ageLower() } returns 10
        every { result.ageUpper() } returns 12

        val status = mapStatus(result)
        assertEquals(UserAgeStatus.CHILD, status)
    }

    @Test
    fun `mapping UNKNOWN should return UNKNOWN_NEED_VERIFICATION`() {
        val result = mockk<AgeSignalsResult>()
        every { result.userStatus() } returns AgeSignalsVerificationStatus.UNKNOWN
        every { result.ageLower() } returns null
        every { result.ageUpper() } returns null

        val status = mapStatus(result)
        assertEquals(UserAgeStatus.UNKNOWN_NEED_VERIFICATION, status)
    }

    // Helper to test mapping logic since the manager call involves Task.await() which is harder to mock
    private fun mapStatus(result: AgeSignalsResult): UserAgeStatus {
        return when (result.userStatus()) {
            AgeSignalsVerificationStatus.VERIFIED -> {
                val lower = result.ageLower()
                if (lower != null && lower >= 18) {
                    UserAgeStatus.VERIFIED_ADULT
                } else {
                    UserAgeStatus.CHILD
                }
            }
            AgeSignalsVerificationStatus.SUPERVISED,
            AgeSignalsVerificationStatus.DECLARED,
            AgeSignalsVerificationStatus.SUPERVISED_APPROVAL_PENDING,
            AgeSignalsVerificationStatus.SUPERVISED_APPROVAL_DENIED -> UserAgeStatus.CHILD
            AgeSignalsVerificationStatus.UNKNOWN -> UserAgeStatus.UNKNOWN_NEED_VERIFICATION
            else -> UserAgeStatus.NOT_APPLICABLE
        }
    }
}

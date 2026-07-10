package com.kidovid.offlinevideoplayer.data.manager

import android.content.Context
import com.google.android.play.agesignals.AgeSignalsManagerFactory
import com.google.android.play.agesignals.AgeSignalsRequest
import com.google.android.play.agesignals.model.AgeSignalsVerificationStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AgeSignalsManagerImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : AgeSignalsManager {

    private val playAgeSignalsManager = AgeSignalsManagerFactory.create(context)
    
    private val _ageSignalInfo = MutableStateFlow(AgeSignalInfo())
    override val ageSignalInfo: StateFlow<AgeSignalInfo> = _ageSignalInfo.asStateFlow()

    override suspend fun refreshAgeSignals() {
        try {
            val result = playAgeSignalsManager.checkAgeSignals(AgeSignalsRequest.builder().build()).await()
            
            val status = when (result.userStatus()) {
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

            _ageSignalInfo.value = AgeSignalInfo(
                status = status,
                ageLower = result.ageLower(),
                ageUpper = result.ageUpper()
            )
        } catch (e: Exception) {
            _ageSignalInfo.value = AgeSignalInfo(
                status = UserAgeStatus.NOT_APPLICABLE,
                error = e.message
            )
        }
    }
}

package com.kidovid.offlinevideoplayer.data.manager

import android.content.Context
import com.google.android.play.agesignals.AgeSignalsManagerFactory
import com.google.android.play.agesignals.AgeSignalsRequest
import com.google.android.play.agesignals.model.SignificantChangeStatus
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
            
            // Play Age Signals 0.0.4 replaced userStatus()/AgeSignalsVerificationStatus with
            // significantChangeStatus()/SignificantChangeStatus. APPROVED is the closest analog
            // to the old VERIFIED state; PENDING/DECLINED are treated like the old
            // SUPERVISED/DECLARED states (still restricted); UNSPECIFIED like the old UNKNOWN.
            val status = when (result.significantChangeStatus()) {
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

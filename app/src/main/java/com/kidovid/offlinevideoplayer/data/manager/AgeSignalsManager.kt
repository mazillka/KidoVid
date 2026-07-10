package com.kidovid.offlinevideoplayer.data.manager

import kotlinx.coroutines.flow.StateFlow

enum class UserAgeStatus {
    VERIFIED_ADULT,
    CHILD,
    UNKNOWN_NEED_VERIFICATION,
    NOT_APPLICABLE
}

data class AgeSignalInfo(
    val status: UserAgeStatus = UserAgeStatus.NOT_APPLICABLE,
    val ageLower: Int? = null,
    val ageUpper: Int? = null,
    val error: String? = null
)

interface AgeSignalsManager {
    val ageSignalInfo: StateFlow<AgeSignalInfo>
    suspend fun refreshAgeSignals()
}

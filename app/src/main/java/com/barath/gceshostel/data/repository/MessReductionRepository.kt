package com.barath.gceshostel.data.repository

import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.cloud.safeApiRequest
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.data.model.messreduction.MrDetailDto
import com.barath.gceshostel.data.model.messreduction.MrExtraDto
import com.barath.gceshostel.data.model.messreduction.MrFormDto
import com.barath.gceshostel.data.model.messreduction.MrOverviewDto
import com.barath.gceshostel.data.model.messreduction.MrProfileDto
import com.barath.gceshostel.data.model.messreduction.MrRequestDto
import com.barath.gceshostel.domain.repository.AuthRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mess Reduction for the signed-in student, through the GCESHostel server with the
 * app's own session. Every rule is checked on the server; errors carry its message.
 */
@Singleton
class MessReductionRepository @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: SessionManager,
    private val authRepository: AuthRepository
) {
    suspend fun overview(): Result<MrOverviewDto> =
        safeApiRequest(sessionManager, authRepository) { apiService.getMessReductionOverview() }

    suspend fun completeProfile(phoneNo: String, rollNo: String?): Result<Unit> =
        safeApiRequest(sessionManager, authRepository) { apiService.completeMessReductionProfile(MrProfileDto(phoneNo, rollNo)) }.map { }

    suspend fun submit(request: MrRequestDto): Result<MrFormDto> =
        safeApiRequest(sessionManager, authRepository) { apiService.submitMessReduction(request) }

    suspend fun resubmit(formId: Long, request: MrRequestDto): Result<MrFormDto> =
        safeApiRequest(sessionManager, authRepository) { apiService.resubmitMessReduction(formId, request) }

    suspend fun detail(formId: Long): Result<MrDetailDto> =
        safeApiRequest(sessionManager, authRepository) { apiService.getMessReductionDetail(formId) }

    suspend fun delete(formId: Long): Result<Unit> =
        safeApiRequest(sessionManager, authRepository) { apiService.deleteMessReduction(formId) }.map { }

    suspend fun requestExtra(reason: String): Result<Unit> =
        safeApiRequest(sessionManager, authRepository) { apiService.requestMessReductionExtra(MrExtraDto(reason)) }.map { }
}

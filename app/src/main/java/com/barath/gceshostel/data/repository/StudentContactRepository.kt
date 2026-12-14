package com.barath.gceshostel.data.repository

import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.cloud.safeApiRequest
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.data.model.contact.PhoneRequestDto
import com.barath.gceshostel.data.model.contact.StudentContactDto
import com.barath.gceshostel.domain.repository.AuthRepository
import javax.inject.Inject
import javax.inject.Singleton

/** The student's own mobile number, which the hostel office uses to reach them. */
@Singleton
class StudentContactRepository @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: SessionManager,
    private val authRepository: AuthRepository
) {
    /** Reads the number and keeps the on-device requirement flag in step with the server. */
    suspend fun status(): Result<StudentContactDto> =
        safeApiRequest(sessionManager, authRepository) { apiService.getMyContact() }
            .onSuccess { sessionManager.setPhoneRequired(it.required) }

    suspend fun save(phoneNumber: String): Result<StudentContactDto> =
        safeApiRequest(sessionManager, authRepository) { apiService.updateMyContact(PhoneRequestDto(phoneNumber)) }
            .onSuccess { sessionManager.setPhoneRequired(it.required) }
}

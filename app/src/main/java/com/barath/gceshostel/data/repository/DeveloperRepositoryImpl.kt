package com.barath.gceshostel.data.repository

import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.cloud.safeApiMessage
import com.barath.gceshostel.domain.repository.DeveloperRepository
import javax.inject.Inject

class DeveloperRepositoryImpl @Inject constructor(
    private val apiService: ApiService
) : DeveloperRepository {

    override suspend fun triggerSnapshot(): Result<String> {
        return safeApiMessage { apiService.triggerSnapshot() }
    }

    override suspend fun triggerReminder(index: Int): Result<String> {
        return safeApiMessage { apiService.triggerReminder(index) }
    }
}

package com.barath.gceshostel.domain.repository

interface DeveloperRepository {
    suspend fun triggerSnapshot(): Result<String>
    suspend fun triggerReminder(index: Int): Result<String>
}

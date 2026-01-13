package com.barath.gceshostel.data.usecase

import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.data.User
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetUserUseCase @Inject constructor(private val sessionManager: SessionManager) {
    operator fun invoke(): Flow<User?> {
        return sessionManager.getUser()
    }
}
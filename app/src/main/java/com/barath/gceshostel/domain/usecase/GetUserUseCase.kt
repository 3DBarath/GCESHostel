package com.barath.gceshostel.domain.usecase

import com.barath.common.data.User
import com.barath.gceshostel.data.local.SessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import javax.inject.Inject

class GetUserUseCase @Inject constructor(private val sessionManager: SessionManager) {
    operator fun invoke(): Flow<User> {
        return sessionManager.getUser()
            .filterNotNull()
    }
}
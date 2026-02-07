package com.barath.gceshostel.domain.repository

import com.barath.common.data.User

interface AuthRepository {
    abstract suspend fun login(id: String, password: String, fcmToken: String?): Result<Pair<User, String?>>
    abstract suspend fun syncFcmToken(userId: String, fcmToken: String): Result<Unit>
}
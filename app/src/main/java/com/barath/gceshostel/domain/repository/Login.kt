package com.barath.gceshostel.domain.repository

import com.barath.common.data.User

interface AuthRepository {
    abstract suspend fun login(id: String, password: String): Result<User>
}
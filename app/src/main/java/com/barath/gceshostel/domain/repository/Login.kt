package com.barath.gceshostel.domain.repository

import com.barath.gceshostel.domain.data.User
import com.barath.gceshostel.utils.Resource

interface AuthRepository {
    abstract suspend fun login(id: String, password: String): Resource<User>
}
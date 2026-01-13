package com.barath.gceshostel.domain.repository

import com.barath.gceshostel.common.Resource
import com.barath.gceshostel.domain.data.User

interface AuthRepository {
    abstract fun login(id: String, password: String): Resource<User>
}
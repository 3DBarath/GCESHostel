package com.barath.gceshostelserver.service

import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ProfileService(
    private val userRepository: UserRepository
) {

    @Transactional
    fun completeUserProfile(userId: String, fullName: String): String {
        val user = userRepository.getOrThrow(userId, "User")

        if (fullName.isBlank()) {
            throw ValidationException("Name cannot be empty")
        }

        user.name = fullName.trim()
        user.isProfileComplete = true

        userRepository.save(user)

        return "Profile completed successfully"
    }

    @Transactional(readOnly = true)
    fun checkProfileStatus(userId: String): Boolean {
        val user = userRepository.getOrThrow(userId, "User")
        return (user as? StudentEntity)?.isProfileComplete ?: true
    }
}

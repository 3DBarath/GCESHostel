package com.barath.gceshostel.domain.usecase

import com.barath.gceshostel.domain.repository.AdminRepository
import com.barath.gceshostel.domain.repository.MenuRepository
import com.barath.gceshostel.domain.repository.SmartFoodRepository
import javax.inject.Inject

class ClearCachesUseCase @Inject constructor(private val smartFoodRepository: SmartFoodRepository,private val adminRepository: AdminRepository,private val menuRepository: MenuRepository){
    suspend operator fun invoke() {
        runCatching { smartFoodRepository.clearCache() }
        runCatching { adminRepository.clearCache() }
        runCatching { menuRepository.clearCache() }
    }
}
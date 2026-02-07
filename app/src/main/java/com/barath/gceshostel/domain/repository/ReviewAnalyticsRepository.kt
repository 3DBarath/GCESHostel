package com.barath.gceshostel.domain.repository

import com.barath.common.dto.AdminAnalyticsDTO

interface ReviewAnalyticsRepository {
    suspend fun getAdminAnalytics(startDate: String, endDate: String): Result<AdminAnalyticsDTO>
}

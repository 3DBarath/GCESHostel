package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.common.dto.ReviewRequest
import com.barath.common.dto.ReviewSummary
import com.barath.common.exception.PermissionDeniedException
import com.barath.gceshostelserver.security.CurrentUserId
import com.barath.gceshostelserver.service.MenuReviewService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import jakarta.validation.Valid
import java.time.LocalDate

@RestController
@RequestMapping("/api/reviews")
class MenuReviewController(
    private val service: MenuReviewService,
    private val analyticsService: com.barath.gceshostelserver.service.ReviewAnalyticsService
) {

    @PostMapping
    fun submitReview(
        @CurrentUserId userId: String,
        @Valid @RequestBody request: ReviewRequest
    ): ResponseEntity<ApiResponse<String>> {
        val message = service.submitReview(userId, request)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @DeleteMapping("/{id}")
    fun deleteReview(
        @CurrentUserId userId: String,
        @PathVariable id: Long
    ): ResponseEntity<ApiResponse<String>> {
        service.deleteReview(userId, id)
        return ResponseEntity.ok(ApiResponse(success = true, message = "Review deleted successfully", data = null))
    }

    @GetMapping("/stats")
    fun getStats(
        @RequestParam("date") date: String,
        @RequestParam("mealTime") mealTime: String
    ): ResponseEntity<ApiResponse<ReviewSummary>> {
        val localDate = LocalDate.parse(date)
        val stats = service.getStats(localDate, mealTime)
        return ResponseEntity.ok(ApiResponse(success = true, data = stats))
    }

    @GetMapping("/analytics")
    fun getAnalytics(): ResponseEntity<ApiResponse<List<com.barath.common.dto.FoodAnalyticsDTO>>> {
        val analytics = service.getAnalytics()
        return ResponseEntity.ok(ApiResponse(success = true, data = analytics))
    }

    @GetMapping("/stats/today")
    fun getTodayStats(): ResponseEntity<ApiResponse<com.barath.common.dto.DailyReviewStats>> {
        val stats = service.getDailyStats(LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")))
        return ResponseEntity.ok(ApiResponse(success = true, data = stats))
    }


    @PostMapping("/analytics/admin")
    fun getAdminAnalytics(
        @Valid @RequestBody request: com.barath.common.dto.DateRangeRequest
    ): ResponseEntity<ApiResponse<com.barath.common.dto.AdminAnalyticsDTO>> {
        return try {
            val sDate = request.startDate.replace("\"", "").trim().substringBefore("T")
            val eDate = request.endDate.replace("\"", "").trim().substringBefore("T")
            
            val startDate = LocalDate.parse(sDate)
            val endDate = LocalDate.parse(eDate)


            if (endDate.isBefore(startDate)) {
                return ResponseEntity.badRequest().body(
                    ApiResponse(success = false, message = "End date must be after start date", data = null)
                )
            }

            val analytics = analyticsService.getAdminAnalytics(startDate, endDate)
            ResponseEntity.ok(ApiResponse(success = true, data = analytics))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(
                ApiResponse(success = false, message = "Error: ${e.message}", data = null)
            )
        }
    }
}


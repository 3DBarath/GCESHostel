package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.common.dto.ReviewRequest
import com.barath.common.dto.ReviewSummary
import com.barath.gceshostelserver.service.MenuReviewService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.time.LocalDate

@RestController
@RequestMapping("/api/reviews")
class MenuReviewController(
    private val service: MenuReviewService
) {

    @PostMapping
    fun submitReview(@RequestBody request: ReviewRequest): ResponseEntity<ApiResponse<String>> {
        val message = service.submitReview(request)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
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
        val stats = service.getDailyStats(LocalDate.now())
        return ResponseEntity.ok(ApiResponse(success = true, data = stats))
    }
}

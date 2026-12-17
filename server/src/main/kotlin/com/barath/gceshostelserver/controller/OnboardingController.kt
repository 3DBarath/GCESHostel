package com.barath.gceshostelserver.controller

import com.barath.common.dto.OnboardingForm
import com.barath.common.dto.OnboardingRequest
import com.barath.common.dto.OnboardingResponse
import com.barath.gceshostelserver.service.OnboardingService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import jakarta.validation.Valid

@RestController
@RequestMapping("/api/auth/onboarding")
class OnboardingController(
    private val onboardingService: OnboardingService
) {

    /** What the first-time setup screen asks for (staff choose no gender). */
    @GetMapping("/form")
    fun form(@RequestHeader("Authorization") authHeader: String): ResponseEntity<OnboardingForm> =
        ResponseEntity.ok(onboardingService.form(authHeader.removePrefix("Bearer ")))

    @PostMapping("/complete")
    fun completeOnboarding(
        @RequestHeader("Authorization") authHeader: String,
        @Valid @RequestBody request: OnboardingRequest
    ): ResponseEntity<OnboardingResponse> {
        val tempToken = authHeader.removePrefix("Bearer ")
        val response = onboardingService.completeOnboarding(tempToken, request)
        return ResponseEntity.ok(response)
    }
}

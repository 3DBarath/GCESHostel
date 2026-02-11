package com.barath.gceshostelserver.config

import com.barath.gceshostelserver.security.RateLimitInterceptor
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * Web MVC Configuration
 * Registers the rate limit interceptor to apply to all endpoints
 */
@Configuration
class WebConfig(
    private val rateLimitInterceptor: RateLimitInterceptor
) : WebMvcConfigurer {
    
    override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(rateLimitInterceptor)
            .addPathPatterns("/**")  // Apply to all endpoints
            .excludePathPatterns(
                "/error",           // Exclude error pages
                "/actuator/**"      // Exclude Spring Boot actuator endpoints (if present)
            )
    }
}

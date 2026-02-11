package com.barath.gceshostelserver.config

import com.barath.gceshostelserver.security.JwtAuthenticationFilter
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.SecurityFilterChain

/**
 * Security configuration providing password encoding bean
 * and disabling default security to allow open API access
 */
@Configuration
@EnableWebSecurity
class SecurityConfig(
    private val jwtFilter: JwtAuthenticationFilter
) {

    @Bean
    fun passwordEncoder(): PasswordEncoder {
        return BCryptPasswordEncoder()
    }

    /**
     * Disable all default Spring Security to keep endpoints open
     */
    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(org.springframework.security.config.http.SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests { auth ->
                // 1. PUBLIC ENDPOINTS
                auth.requestMatchers(
                    "/api/login",
                    "/api/register",
                    "/api/user/fcm-token",
                    "/api/debug/alive",
                    "/api/debug/notify/1",
                    "/api/debug/notify/2",
                    "/api/debug/notify/3",
                    "api/trigger/snap"
                )
                    .permitAll()

                // 2. ADMIN ONLY
                // Exception: Allow authenticated users to complete their profile
                auth.requestMatchers("/api/admin/manage/complete-profile", "/api/admin/manage/profile-status/**")
                    .authenticated()

                auth.requestMatchers("/api/admin/**").hasAnyAuthority("HEAD", "HEAD_DEPT")

                // 3. AUTHENTICATED USERS
                auth.anyRequest().authenticated()
            }
            .addFilterBefore(
                jwtFilter,
                org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter::class.java
            )

        return http.build()
    }
}


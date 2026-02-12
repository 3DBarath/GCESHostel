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
            .formLogin { it.disable() }
            .httpBasic { it.disable() }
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
                    "/api/trigger/snap",
                    "/api/auth/refresh",
                    "/api/auth/logout"
                ).permitAll()

                // 2. HEAD ONLY - Privileged operations
                auth.requestMatchers(
                    "/api/admin/add",
                    "/api/admin/add-single",
                    "/api/admin/add-bundle",
                    "/api/admin/students/promote-cascade",
                    "/api/admin/transfer-access",
                    "/api/notifications/broadcast"
                ).hasAuthority("HEAD")

                // 3. HEAD ONLY - Menu editing (POST only)
                auth.requestMatchers(org.springframework.http.HttpMethod.POST, "/api/menu/weekly")
                    .hasAuthority("HEAD")

                // 4. HEAD or HEAD_DEPT - Analytics and monitoring
                auth.requestMatchers(
                    "/api/notifications/send",
                    "/api/get_attendance",
                    "/api/reviews/analytics/admin",
                    "/api/get_token_subscribers",
                    "/api/get_token_by_year_dept"
                ).hasAnyAuthority("HEAD", "HEAD_DEPT")

                // 5. AUTHENTICATED USERS - Profile completion
                // Exception: Allow authenticated users to complete their profile
                auth.requestMatchers("/api/admin/manage/complete-profile", "/api/admin/manage/profile-status/**")
                    .authenticated()

                // 6. HEAD or HEAD_DEPT - All other admin endpoints
                auth.requestMatchers("/api/admin/**").hasAnyAuthority("HEAD", "HEAD_DEPT")

                // 7. AUTHENTICATED USERS - All other endpoints
                auth.anyRequest().authenticated()
            }
            .addFilterBefore(
                jwtFilter,
                org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter::class.java
            )
            .exceptionHandling { exceptions ->
                // Ensure 401 is returned for unauthenticated access (instead of default 403)
                // This ensures the client interceptor triggers a token refresh
                exceptions.authenticationEntryPoint { _, response, _ ->
                    response.status = jakarta.servlet.http.HttpServletResponse.SC_UNAUTHORIZED
                    response.contentType = "application/json"
                    response.writer.write("""{"code":"UNAUTHORIZED","message":"Authentication required"}""")
                }
            }

        return http.build()
    }
}


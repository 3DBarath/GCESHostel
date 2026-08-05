package com.barath.gceshostelserver.config

import com.barath.gceshostelserver.security.JwtAuthenticationFilter
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.access.hierarchicalroles.RoleHierarchy
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl
import org.springframework.security.authorization.AuthorityAuthorizationManager
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.access.intercept.RequestAuthorizationContext


@Configuration
@EnableWebSecurity
class SecurityConfig(
    private val jwtFilter: JwtAuthenticationFilter
) {


    @Bean
    fun roleHierarchy(): RoleHierarchy {
        return RoleHierarchyImpl.fromHierarchy(
            """
            DEV_ADMIN > HEAD
            HEAD > STAFF_ADMIN
            STAFF_ADMIN > HEAD_DEPT
            STAFF_WARDEN > HEAD_DEPT
            STAFF_MAINTENANCE > HEAD_DEPT
            STAFF_MESS > HEAD_DEPT
            HEAD_DEPT > NORMAL
            NORMAL > NONE
            """.trimIndent()
        )
    }

    @Bean
    fun passwordEncoder(): PasswordEncoder {
        return BCryptPasswordEncoder()
    }


    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        roleHierarchy: RoleHierarchy
    ): SecurityFilterChain {

        val headAuthManager = AuthorityAuthorizationManager.hasAuthority<RequestAuthorizationContext>("HEAD").apply {
            setRoleHierarchy(roleHierarchy)
        }

        val headDeptAuthManager =
            AuthorityAuthorizationManager.hasAuthority<RequestAuthorizationContext>("HEAD_DEPT").apply {
                setRoleHierarchy(roleHierarchy)
            }
        val normalAuthManager =
            AuthorityAuthorizationManager.hasAuthority<RequestAuthorizationContext>("NORMAL").apply {
                setRoleHierarchy(roleHierarchy)
            }

        val devAdminAuthManager =
            AuthorityAuthorizationManager.hasAuthority<RequestAuthorizationContext>("DEV_ADMIN").apply {
                setRoleHierarchy(roleHierarchy)
            }

        http
            .cors { it.configurationSource(corsConfigurationSource()) }
            .csrf { it.disable() }
            .formLogin { it.disable() }
            .httpBasic { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(org.springframework.security.config.http.SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests { auth ->

                auth.requestMatchers(
                    "/api/login",
                    "/api/register",
                    "/api/user/fcm-token",
                    "/api/debug/alive",
                    "/api/debug/version",
                    "/api/auth/refresh",
                    "/api/auth/forgot-password",
                    "/api/auth/reset-password",
                    "/api/auth/verify-details",
                    "/api/update-config",
                    "/api/inventory/**"

                ).permitAll()

                auth.requestMatchers(
                    "/api/admin/add",
                    "/api/admin/add-single",
                    "/api/admin/add-bundle",
                    "/api/admin/students/promote-cascade",
                    "/api/admin/transfer-access",
                    "/api/notifications/broadcast",
                ).access(headAuthManager)

                auth.requestMatchers(
                    "/api/admin/manage/complete-profile",
                    "/api/admin/manage/profile-status/**"
                ).authenticated()

                auth.requestMatchers(
                    "/api/get_attendance",
                    "/api/smart/stats/tomorrow",
                    "/api/smart/stats/history",
                    "/api/smart/stats/available-dates"
                ).access(normalAuthManager)

                // DEV_ADMIN-only — server monitoring & metrics
                auth.requestMatchers(
                    "/api/admin/monitor/**"
                ).access(devAdminAuthManager)

                auth.requestMatchers(
                    "/api/notifications/send",
                    "/api/admin/**"
                ).access(headDeptAuthManager)

                // Token subscriber lists are readable by NORMAL and above (Mess Committee
                // must see their own class's subscribers); the fine-grained role/class
                // restriction lives in validateSubscriberAccess.
                auth.requestMatchers(
                    "/api/get_token_subscribers",
                    "/api/get_token_by_year_dept"
                ).access(normalAuthManager)

                auth.anyRequest().authenticated()
            }
            .addFilterBefore(
                jwtFilter,
                org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter::class.java
            )
            .exceptionHandling { exceptions ->
                exceptions.authenticationEntryPoint { _, response, _ ->
                    response.status = jakarta.servlet.http.HttpServletResponse.SC_UNAUTHORIZED
                    response.contentType = "application/json"
                    response.writer.write("""{"code":"UNAUTHORIZED","message":"Authentication required"}""")
                }
            }

        return http.build()
    }

    @Bean
    fun corsConfigurationSource(): org.springframework.web.cors.CorsConfigurationSource {
        val configuration = org.springframework.web.cors.CorsConfiguration()
        configuration.allowedOriginPatterns = listOf("*")
        configuration.allowedMethods = listOf("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
        configuration.allowedHeaders = listOf("*")
        configuration.exposedHeaders = listOf("Authorization")
        configuration.allowCredentials = true
        val source = org.springframework.web.cors.UrlBasedCorsConfigurationSource()
        source.registerCorsConfiguration("/**", configuration)
        return source
    }

    @Bean
    fun corsFilter(): org.springframework.web.filter.CorsFilter {
        return org.springframework.web.filter.CorsFilter(corsConfigurationSource())
    }
}


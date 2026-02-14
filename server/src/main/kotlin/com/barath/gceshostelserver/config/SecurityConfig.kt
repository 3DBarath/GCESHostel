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
    fun roleHierarchy(): RoleHierarchy {
        return RoleHierarchyImpl.fromHierarchy(
            "HEAD > HEAD_DEPT \n HEAD_DEPT > NORMAL \n NORMAL > NONE"
        )
    }

    @Bean
    fun passwordEncoder(): PasswordEncoder {
        return BCryptPasswordEncoder()
    }

    /**
     * Disable all default Spring Security to keep endpoints open
     */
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

        http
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
                    "/api/debug/notify/1",
                    "/api/debug/notify/2",
                    "/api/debug/notify/3",
                    "/api/trigger/snap",
                    "/api/auth/refresh",
                    "/api/auth/logout"
                ).permitAll()

                auth.requestMatchers(
                    "/api/admin/add",
                    "/api/admin/add-single",
                    "/api/admin/add-bundle",
                    "/api/admin/students/promote-cascade",
                    "/api/admin/transfer-access",
                    "/api/notifications/broadcast",
                    "/api/menu/weekly"
                ).access(headAuthManager)

                auth.requestMatchers(
                    "/api/admin/manage/complete-profile",
                    "/api/admin/manage/profile-status/**"
                ).authenticated()

                auth.requestMatchers(
                    "/api/notifications/send",
                    "/api/get_attendance",
                    "/api/reviews/analytics/admin",
                    "/api/get_token_subscribers",
                    "/api/get_token_by_year_dept",
                    "/api/admin/**"
                ).access(headDeptAuthManager)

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
}


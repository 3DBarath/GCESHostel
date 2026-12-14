package com.barath.gceshostelserver.config

import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.security.JwtAuthenticationFilter
import org.slf4j.LoggerFactory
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
    private val jwtFilter: JwtAuthenticationFilter,
    private val userRepository: UserRepository
) {

    private val log = LoggerFactory.getLogger(SecurityConfig::class.java)


    /**
     * The Hostel Rep (HEAD) and the hostel office (STAFF_ADMIN) are separate branches: a student
     * role never inherits office authority. Maintenance and electrician staff inherit nothing
     * (they work with complaints and the menu only).
     */
    @Bean
    fun roleHierarchy(): RoleHierarchy {
        return RoleHierarchyImpl.fromHierarchy(
            """
            DEV_ADMIN > HEAD
            DEV_ADMIN > STAFF_ADMIN
            HEAD > HEAD_DEPT
            STAFF_ADMIN > HEAD_DEPT
            STAFF_WARDEN > HEAD_DEPT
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

        // Student membership, promotion and staff accounts: the hostel office only.
        val officeAuthManager =
            AuthorityAuthorizationManager.hasAnyAuthority<RequestAuthorizationContext>("STAFF_ADMIN", "DEV_ADMIN").apply {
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

        val messStaffAuthManager =
            AuthorityAuthorizationManager.hasAnyAuthority<RequestAuthorizationContext>(
                "STAFF_MESS", "STAFF_ADMIN", "HEAD", "DEV_ADMIN"
            ).apply {
                setRoleHierarchy(roleHierarchy)
            }

        http
            .cors { it.configurationSource(corsConfigurationSource()) }
            .csrf { it.disable() }
            .formLogin { it.disable() }
            .httpBasic { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(org.springframework.security.config.http.SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests { auth ->

                // Boot forwards every unhandled error to /error as ERROR dispatch.
                // Spring Security 6 authorizes ERROR dispatches by default, so an
                // error raised for a request without a security context was denied
                // again, and Tomcat logged the second denial as a raw stack trace.
                auth.dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll()

                auth.requestMatchers(
                    "/api/login",
                    "/api/register",
                    "/api/debug/alive",
                    "/api/debug/version",
                    "/api/auth/refresh",
                    "/api/auth/forgot-password",
                    "/api/auth/reset-password",
                    "/api/auth/verify-details",
                    "/api/auth/student-details",
                    "/api/auth/messreduction-sso",
                    // Signed by the Mess Reduction server (HMAC with the shared secret); checked in the controller.
                    "/api/internal/mess-reduction/student-notice",
                    "/api/internal/staff-notice",
                    "/api/auth/outpass-sso",
                    "/api/auth/outpass-available",
                    "/api/auth/nodue-portal-sso",
                    "/api/auth/nodue-portal-available",
                    "/nodue-portal",
                    "/api/update-config",
                    "/actuator/health",
                    "/actuator/health/**"
                ).permitAll()

                auth.requestMatchers("/actuator/**").access(devAdminAuthManager)

                auth.requestMatchers("/api/inventory/**").access(messStaffAuthManager)

                // Monthly mess billing: the hostel office only. No role hierarchy here,
                // because HEAD (a student role) ranks above STAFF_ADMIN in it.
                auth.requestMatchers("/api/office/mess-billing/**").access(
                    AuthorityAuthorizationManager.hasAnyAuthority<RequestAuthorizationContext>("STAFF_ADMIN", "DEV_ADMIN")
                )

                // Room records, the notification centre, hostel stays and the application
                // settings of Mess Reduction and Outpass: the hostel office only, for the same reason.
                auth.requestMatchers(
                    "/api/office/rooms/**", "/api/office/notifications/**",
                    "/api/office/stays/**", "/api/office/app-settings/**", "/api/office/students/**"
                ).access(
                    AuthorityAuthorizationManager.hasAnyAuthority<RequestAuthorizationContext>("STAFF_ADMIN", "DEV_ADMIN")
                )

                // Mess Reduction administration: any signed-in staff account reaches it; the
                // service allows only the holder of the Mess Reduction administrator assignment.
                auth.requestMatchers("/api/office/mess-reduction/**").access(
                    AuthorityAuthorizationManager.hasAnyAuthority<RequestAuthorizationContext>(
                        "STAFF_ADMIN", "DEV_ADMIN", "STAFF_NORMAL", "STAFF_WARDEN", "STAFF_MAINTENANCE", "STAFF_MESS", "STAFF_ELECTRICIAN"
                    )
                )

                // Mess Reduction in the GCES Hostel app. Students sign in with role NONE (or HEAD /
                // HEAD_DEPT as student heads), and staff roles rank above those, so a role cannot
                // say who is a student: MessReductionStudentController admits only accounts with a
                // student record, and Mess Reduction checks the same again.
                auth.requestMatchers("/api/mess-reduction/**").authenticated()

                // Student role changes: scoped by the service (HEAD own hostel, HEAD_DEPT own
                // class for NORMAL only, DEV_ADMIN unscoped; STAFF_ADMIN is refused there).
                auth.requestMatchers(
                    "/api/admin/manage/student/role",
                    "/api/admin/roles/**"
                ).access(headDeptAuthManager)

                // Admitting students: the HEAD (their own hostel block) and the hostel office.
                // The service checks the same roles and the HEAD's block. HEAD ranks above
                // STAFF_ADMIN in the role hierarchy, so the office has to be named here.
                auth.requestMatchers(
                    "/api/admin/add",
                    "/api/admin/add-single",
                    "/api/admin/add-bundle",
                    "/api/admin/manage/add",
                    "/api/admin/manage/add-single",
                    "/api/admin/manage/add-bundle",
                    "/api/admin/students/promote-cascade",
                    "/api/admin/manage/students/promote-cascade",
                    "/api/admin/manage/students/promote-year",
                    "/api/admin/manage/students/final-year",
                    "/api/admin/manage/students/bulk",
                    "/api/admin/manage/students/bulk-register-numbers",
                    "/api/admin/manage/students/*/planned-departure",
                    "/api/admin/manage/remove/**",
                    "/api/admin/manage/student/update",
                    "/api/admin/manage/student/admin-edit",
                    "/api/admin/manage/toggle-user-status",
                    "/api/admin/manage/disable-class",
                    "/api/admin/manage/disable-year",
                    "/api/admin/manage/staffs",
                    "/api/admin/manage/staffs/**",
                    "/api/admin/manage/app-access/catalog",
                    "/api/admin/departments",
                    "/api/admin/departments/**",
                    "/api/admin/system/**",
                    "/api/admin/manage/system/**"
                ).access(officeAuthManager)

                // Hostel Rep day-to-day controls: pass on the role, pause token types, broadcasts.
                auth.requestMatchers(
                    "/api/admin/transfer-access",
                    "/api/admin/manage/transfer-access",
                    "/api/admin/tokens/*/toggle-halt",
                    "/api/notifications/broadcast"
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

                auth.requestMatchers(
                    org.springframework.http.HttpMethod.GET,
                    "/api/smart/wastage"
                ).access(normalAuthManager)

                auth.requestMatchers(
                    org.springframework.http.HttpMethod.PUT,
                    "/api/smart/wastage"
                ).access(headAuthManager)

                // DEV_ADMIN-only — server monitoring, metrics, and debug triggers
                auth.requestMatchers(
                    "/api/admin/monitor/**",
                    "/api/debug/notify/**",
                    "/api/debug/trigger/**",
                    "/api/items/debug"
                ).access(devAdminAuthManager)

                auth.requestMatchers(
                    "/api/notifications/send",
                    "/api/admin/**",
                    "/api/reports/**",
                    "/api/reviews/analytics/admin",
                    "/api/tokens/history"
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
                // An authenticated user reaching an endpoint their role is not allowed
                // to hit surfaces here as Spring Security's AuthorizationDeniedException
                // (the "AUTHORIZATIONDENIEDEXCEPTION" / HTTP 403 case). Log who they are,
                // where they came from, and what they tried to do.
                exceptions.accessDeniedHandler { request, response, ex ->
                    logAuthorizationDenied(request, ex)
                    response.status = jakarta.servlet.http.HttpServletResponse.SC_FORBIDDEN
                    response.contentType = "application/json"
                    response.writer.write("""{"code":"FORBIDDEN","message":"You do not have permission to perform this action"}""")
                }
            }

        return http.build()
    }
    private fun logAuthorizationDenied(
        request: jakarta.servlet.http.HttpServletRequest,
        ex: org.springframework.security.access.AccessDeniedException
    ) {
        try {
            val uri = request.requestURI
            val method = request.method
            val clientIp = extractClientIp(request)
            val userAgent = request.getHeader("User-Agent")

            // Authenticated principal is set by JwtAuthenticationFilter (userId string);
            // look the user up so we can log their register number / role / name.
            val auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().authentication
            val userId = auth?.name

            var regno: String? = null
            var role: String? = null
            var name: String? = null
            if (userId != null) {
                userRepository.findById(userId).ifPresent { user ->
                    regno = user.rollNumber?.toString()
                    role = user.role
                    name = user.name
                }
            }

            log.warn(
                "AUTHORIZATION DENIED — " +
                    "ip={} userAgent={} userId={} regno={} role={} name={} " +
                    "method={} uri={} reason={}",
                clientIp, userAgent, userId, regno, role, name, method, uri, ex.message
            )
        } catch (e: Exception) {
            // Never let logging break the security response path.
            log.error("Failed to log authorization-denied detail", e)
        }
    }

    private fun extractClientIp(request: jakarta.servlet.http.HttpServletRequest): String {
        val remoteAddr = request.remoteAddr ?: "unknown"
        if (isTrustedProxy(remoteAddr)) {
            request.getHeader("X-Forwarded-For")?.takeIf { it.isNotBlank() }
                ?.split(",")?.first()?.trim()?.let { return it }
            request.getHeader("X-Real-IP")?.takeIf { it.isNotBlank() }?.trim()?.let { return it }
        }
        return remoteAddr
    }

    private fun isTrustedProxy(remoteAddr: String): Boolean {
        return try {
            val addr = java.net.InetAddress.getByName(remoteAddr)
            addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress
        } catch (_: Exception) {
            false
        }
    }

    @Bean
    fun corsConfigurationSource(): org.springframework.web.cors.CorsConfigurationSource {
        val configuration = org.springframework.web.cors.CorsConfiguration()
        configuration.allowedOriginPatterns = listOf(
            "https://*.gces.net.in",
            "https://gces.net.in",
            "https://*.web.app",
            "https://*.firebaseapp.com",
            "http://localhost:*",
            "http://127.0.0.1:*"
        )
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


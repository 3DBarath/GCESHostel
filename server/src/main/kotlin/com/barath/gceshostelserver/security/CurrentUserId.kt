package com.barath.gceshostelserver.security

/**
 * Parameter-level annotation to inject the currently authenticated user's ID
 * directly into a controller method parameter.
 *
 * Usage:
 * ```kotlin
 * fun getStudents(@CurrentUserId userId: String): ResponseEntity<...>
 * ```
 *
 * The value is resolved from Spring Security's [SecurityContext], which is
 * populated by [JwtAuthenticationFilter].
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@MustBeDocumented
annotation class CurrentUserId

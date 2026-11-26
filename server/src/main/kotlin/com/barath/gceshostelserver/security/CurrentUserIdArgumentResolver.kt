package com.barath.gceshostelserver.security

import com.barath.common.exception.PermissionDeniedException
import org.springframework.core.MethodParameter
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.bind.support.WebDataBinderFactory
import org.springframework.web.context.request.NativeWebRequest
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.method.support.ModelAndViewContainer

/**
 * Resolves [@CurrentUserId] annotated parameters in controller methods by reading
 * the authenticated principal from Spring's [SecurityContextHolder].
 *
 * The principal is populated upstream by [JwtAuthenticationFilter] as the username
 * (userId String) of the [UsernamePasswordAuthenticationToken].
 *
 * This eliminates the need for manual `Authorization` header parsing in every
 * controller method via `getUserIdFromHeader()`.
 */
@Component
class CurrentUserIdArgumentResolver : HandlerMethodArgumentResolver {

    override fun supportsParameter(parameter: MethodParameter): Boolean =
        parameter.hasParameterAnnotation(CurrentUserId::class.java)
            && parameter.parameterType == String::class.java

    override fun resolveArgument(
        parameter: MethodParameter,
        mavContainer: ModelAndViewContainer?,
        webRequest: NativeWebRequest,
        binderFactory: WebDataBinderFactory?
    ): String {
        val authentication = SecurityContextHolder.getContext().authentication
            ?: throw PermissionDeniedException("No authenticated user found")

        if (!authentication.isAuthenticated ||
            authentication is org.springframework.security.authentication.AnonymousAuthenticationToken
        ) {
            throw PermissionDeniedException("No authenticated user found")
        }

        val principal = authentication.principal as? String
            ?: throw PermissionDeniedException("Could not resolve authenticated user ID")

        if (principal.isBlank() || principal == "anonymousUser") {
            throw PermissionDeniedException("No authenticated user found")
        }

        return principal
    }
}

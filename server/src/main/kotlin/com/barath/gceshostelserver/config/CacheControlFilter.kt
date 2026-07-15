package com.barath.gceshostelserver.config

import jakarta.servlet.Filter
import jakarta.servlet.FilterChain
import jakarta.servlet.ServletRequest
import jakarta.servlet.ServletResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.Ordered
import org.springframework.web.filter.ShallowEtagHeaderFilter

/**
 * HTTP caching strategy for the API.
 *
 * GET /api/smart/stats/tomorrow - private, max-age=30
 * GET /api/announcement - private, max-age=60
 * GET /api/menu - private, max-age=120
 * GET /api/tokens - private, max-age=60
 * GET /api/reviews - private, max-age=120
 * GET /api/complaints - private, max-age=30
 * GET /api/inventory - private, max-age=120
 * GET /api/admin - no-cache
 * All other GET /api - no-cache
 * Non-GET / non-API - pass-through
 */
@Configuration
class CacheControlFilterConfig {

    @Bean
    fun shallowEtagHeaderFilter(): FilterRegistrationBean<ShallowEtagHeaderFilter> {
        val registration = FilterRegistrationBean<ShallowEtagHeaderFilter>()
        registration.filter = ShallowEtagHeaderFilter()
        registration.addUrlPatterns("/api/*")
        registration.setName("shallowEtagHeaderFilter")
        registration.order = Ordered.HIGHEST_PRECEDENCE
        return registration
    }

    @Bean
    fun cacheControlFilter(): FilterRegistrationBean<CacheControlFilter> {
        val registration = FilterRegistrationBean<CacheControlFilter>()
        registration.filter = CacheControlFilter()
        registration.addUrlPatterns("/*")
        registration.setName("cacheControlFilter")
        registration.order = Ordered.HIGHEST_PRECEDENCE + 1
        return registration
    }
}

class CacheControlFilter : Filter {

    private val cacheControlRules: List<Pair<Regex, String>> = listOf(
        Regex(".*/api/admin/.*") to "no-cache, no-store, must-revalidate",
        Regex(".*/api/smart/stats/tomorrow.*") to "private, max-age=30",
        Regex(".*/api/complaints/.*") to "private, max-age=30",
        Regex(".*/api/announcement.*") to "private, max-age=60",
        Regex(".*/api/tokens/.*") to "private, max-age=60",
        Regex(".*/api/menu/.*") to "private, max-age=120",
        Regex(".*/api/reviews/.*") to "private, max-age=120",
        Regex(".*/api/inventory/.*") to "private, max-age=120",
        Regex("/api/.*") to "no-cache, no-store, must-revalidate"
    )

    override fun doFilter(
        request: ServletRequest,
        response: ServletResponse,
        chain: FilterChain
    ) {
        val httpRequest = request as HttpServletRequest
        val httpResponse = response as HttpServletResponse

        chain.doFilter(request, response)

        if (httpRequest.method.equals("GET", ignoreCase = true) && httpResponse.status in 200..299) {
            val path = httpRequest.requestURI
            val cacheControl = cacheControlRules
                .firstOrNull { (pattern, _) -> pattern.matches(path) }
                ?.second
            if (cacheControl != null) {
                httpResponse.setHeader("Cache-Control", cacheControl)
            }
        }
    }
}

package com.barath.gceshostelserver.config

import com.barath.gceshostelserver.security.CurrentUserIdArgumentResolver
import com.barath.gceshostelserver.security.RateLimitInterceptor
import kotlinx.serialization.json.Json
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer


@Configuration
class WebConfig(
    private val rateLimitInterceptor: RateLimitInterceptor,
    private val roomGateInterceptor: com.barath.gceshostelserver.security.RoomGateInterceptor,
    private val currentUserIdArgumentResolver: CurrentUserIdArgumentResolver
) : WebMvcConfigurer {

    @Bean
    fun kotlinxJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    override fun addCorsMappings(registry: org.springframework.web.servlet.config.annotation.CorsRegistry) {
        registry.addMapping("/**")
            .allowedOriginPatterns("*")
            .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
            .allowedHeaders("*")
            .exposedHeaders("Authorization")
            .allowCredentials(true)
    }

    override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(rateLimitInterceptor)
            .addPathPatterns("/**")
            .excludePathPatterns(
                "/error",
                "/actuator/**",
                "/api/sse/**"
            )
        // After rate limiting, so a blocked request still counts towards the limit.
        registry.addInterceptor(roomGateInterceptor)
            .addPathPatterns("/api/**")
    }

    override fun addArgumentResolvers(resolvers: MutableList<HandlerMethodArgumentResolver>) {
        resolvers.add(currentUserIdArgumentResolver)
    }

    override fun extendMessageConverters(converters: MutableList<org.springframework.http.converter.HttpMessageConverter<*>>) {
        val customConverter = org.springframework.http.converter.json.KotlinSerializationJsonHttpMessageConverter(kotlinxJson())
        converters.removeIf { it is org.springframework.http.converter.json.KotlinSerializationJsonHttpMessageConverter }
        converters.add(0, customConverter)
    }
}

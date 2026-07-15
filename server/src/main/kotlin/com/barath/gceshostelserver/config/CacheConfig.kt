package com.barath.gceshostelserver.config

import com.github.benmanes.caffeine.cache.Caffeine
import org.springframework.cache.CacheManager
import org.springframework.cache.annotation.EnableCaching
import org.springframework.cache.caffeine.CaffeineCacheManager
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.util.concurrent.TimeUnit

@Configuration
@EnableCaching
class CacheConfig {

    @Bean
    fun cacheManager(): CacheManager {
        val cacheManager = CaffeineCacheManager()
        cacheManager.setCaffeine(cacheBuilder())
        
        cacheManager.registerCustomCache("analytics", Caffeine.newBuilder()
            .initialCapacity(10)
            .maximumSize(100)
            .expireAfterWrite(10, TimeUnit.MINUTES)
            .recordStats()
            .build())
            
        cacheManager.registerCustomCache("menu", Caffeine.newBuilder()
            .maximumSize(20)
            .expireAfterWrite(30, TimeUnit.MINUTES)
            .recordStats()
            .build())
            
        cacheManager.registerCustomCache("systemSettings", Caffeine.newBuilder()
            .maximumSize(10)
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .recordStats()
            .build())
            
        cacheManager.registerCustomCache("attendance", Caffeine.newBuilder()
            .maximumSize(50)
            .expireAfterWrite(2, TimeUnit.MINUTES)
            .recordStats()
            .build())
            
        cacheManager.registerCustomCache("sessions", Caffeine.newBuilder()
            .maximumSize(1000)
            .expireAfterWrite(60, TimeUnit.SECONDS)
            .recordStats()
            .build())

        cacheManager.registerCustomCache("tomorrowStats", Caffeine.newBuilder()
            .initialCapacity(1)
            .maximumSize(2)
            .expireAfterWrite(30, TimeUnit.SECONDS)
            .recordStats()
            .build())

        return cacheManager
    }

    private fun cacheBuilder(): Caffeine<Any, Any> {
        return Caffeine.newBuilder()
            .initialCapacity(10)
            .maximumSize(500)
            .expireAfterWrite(1, TimeUnit.HOURS)
            .recordStats()
    }
}

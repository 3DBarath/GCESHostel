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
        cacheManager.setCaffeine(defaultBuilder())
        registerCaches(cacheManager)
        return cacheManager
    }

    private fun registerCaches(m: CaffeineCacheManager) {
        fun caffeine(block: Caffeine<Any, Any>.() -> Caffeine<Any, Any>) =
            Caffeine.newBuilder().block().recordStats().build<Any, Any>()
        m.registerCustomCache("analytics", caffeine { initialCapacity(10).maximumSize(100).expireAfterWrite(10, TimeUnit.MINUTES) })
        m.registerCustomCache("menu", caffeine { maximumSize(20).expireAfterWrite(30, TimeUnit.MINUTES) })
        m.registerCustomCache("systemSettings", caffeine { maximumSize(10).expireAfterWrite(5, TimeUnit.MINUTES) })
        m.registerCustomCache("attendance", caffeine { maximumSize(50).expireAfterWrite(2, TimeUnit.MINUTES) })
        m.registerCustomCache("sessions", caffeine { maximumSize(1000).expireAfterWrite(60, TimeUnit.SECONDS) })
        m.registerCustomCache("tomorrowStats", caffeine { initialCapacity(1).maximumSize(2).expireAfterWrite(30, TimeUnit.SECONDS) })
    }

    private fun defaultBuilder(): Caffeine<Any, Any> =
        Caffeine.newBuilder().initialCapacity(10).maximumSize(500).expireAfterWrite(1, TimeUnit.HOURS).recordStats()
}

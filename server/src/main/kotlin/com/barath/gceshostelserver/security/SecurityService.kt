package com.barath.gceshostelserver.security

import com.github.benmanes.caffeine.cache.Cache
import com.github.benmanes.caffeine.cache.Caffeine
import io.github.bucket4j.Bandwidth
import io.github.bucket4j.Bucket
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit


enum class EndpointType {
    LOGIN,
    FORGOT_PASSWORD,
    ADMIN,
    STUDENT,
    WRITE,
    BULK,
    /** Token renewal must stay available even when WRITE is throttled/banned. */
    REFRESH
}


@Service
class SecurityService {

    private val logger = LoggerFactory.getLogger(SecurityService::class.java)


    private val bucketCache: Cache<String, Bucket> = Caffeine.newBuilder()
        .maximumSize(10_000)
        .expireAfterAccess(1, TimeUnit.HOURS)
        .build()


    private val violationCounts: Cache<String, Int> = Caffeine.newBuilder()
        .expireAfterWrite(10, TimeUnit.MINUTES)
        .build()


    private val ipBlacklist: Cache<String, Long> = Caffeine.newBuilder()
        .expireAfterWrite(24, TimeUnit.HOURS)
        .build()


    private val banLevelCache: Cache<String, Int> = Caffeine.newBuilder()
        .expireAfterWrite(24, TimeUnit.HOURS)
        .build()


    fun isIpBlocked(ip: String): Boolean {
        val expiresAt = ipBlacklist.getIfPresent(ip)
        return expiresAt != null && expiresAt > System.currentTimeMillis()
    }


    fun getBanRemainingSeconds(ip: String): Long {
        val expiresAt = ipBlacklist.getIfPresent(ip) ?: return 0
        val remaining = expiresAt - System.currentTimeMillis()
        return if (remaining > 0) remaining / 1000 else 0
    }


    fun resolveBucket(ip: String, endpointType: EndpointType): Bucket {
        val key = "${ip}_${endpointType.name}"
        return bucketCache.get(key) { createBucket(endpointType) }!!
    }

    fun recordViolation(ip: String, endpointType: EndpointType) {
        val currentViolations = violationCounts.getIfPresent(ip) ?: 0
        val newCount = currentViolations + 1

        val threshold = when (endpointType) {
            EndpointType.LOGIN -> 3
            EndpointType.FORGOT_PASSWORD -> 3
            EndpointType.ADMIN -> 5
            EndpointType.STUDENT -> 10
            EndpointType.WRITE -> 8
            EndpointType.BULK -> 5
            EndpointType.REFRESH -> 8
        }

        if (newCount >= threshold) {
            blockIpProgressively(ip, endpointType)




            violationCounts.invalidate(ip)
        } else {
            violationCounts.put(ip, newCount)
            logger.warn("Rate limit violation #$newCount for IP: $ip on ${endpointType.name} endpoint")
        }
    }


    private fun blockIpProgressively(ip: String, endpointType: EndpointType) {
        val key = "${ip}_${endpointType.name}"
        val currentLevel = banLevelCache.getIfPresent(key) ?: 0
        val newLevel = currentLevel + 1
        banLevelCache.put(key, newLevel)


        val durationMinutes = when {
            newLevel == 1 -> 5L
            newLevel == 2 -> 10L
            newLevel == 3 -> 20L
            else -> 60L
        }

        val expiresAt = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(durationMinutes)
        ipBlacklist.put(ip, expiresAt)

        logger.error("SECURITY ALERT: IP $ip banned for $durationMinutes min (Level $newLevel) due to ${endpointType.name} violations")
    }


    private fun createBucket(endpointType: EndpointType): Bucket {
        val bandwidth = when (endpointType) {
            EndpointType.LOGIN -> {
                // 5 attempts per 5 minutes
                Bandwidth.builder()
                    .capacity(5)
                    .refillIntervally(5, Duration.ofMinutes(5))
                    .build()
            }

            EndpointType.FORGOT_PASSWORD -> {
                // 3 attempts per 10 minutes (stricter for password reset)
                Bandwidth.builder()
                    .capacity(3)
                    .refillIntervally(3, Duration.ofMinutes(10))
                    .build()
            }

            EndpointType.ADMIN -> {
                // 100 requests per minute
                Bandwidth.builder()
                    .capacity(100)
                    .refillIntervally(100, Duration.ofMinutes(1))
                    .build()
            }

            EndpointType.STUDENT -> {
                // 1000 requests per minute
                Bandwidth.builder()
                    .capacity(1000)
                    .refillIntervally(1000, Duration.ofMinutes(1))
                    .build()
            }

            EndpointType.WRITE -> {
                // 30 write requests per minute (POST/PUT/PATCH/DELETE)
                Bandwidth.builder()
                    .capacity(30)
                    .refillIntervally(30, Duration.ofMinutes(1))
                    .build()
            }

            EndpointType.BULK -> {
                // 10 bulk operation requests per minute
                Bandwidth.builder()
                    .capacity(10)
                    .refillIntervally(10, Duration.ofMinutes(1))
                    .build()
            }

            EndpointType.REFRESH -> {
                // Token renewal: rare in practice (once per resume near expiry plus
                // 401-triggered), but must never be starved by WRITE pressure.
                Bandwidth.builder()
                    .capacity(30)
                    .refillIntervally(30, Duration.ofMinutes(1))
                    .build()
            }
        }

        return Bucket.builder()
            .addLimit(bandwidth)
            .build()
    }


    fun getViolationCount(ip: String): Int {
        return violationCounts.getIfPresent(ip) ?: 0
    }


    fun unblockIp(ip: String) {
        ipBlacklist.invalidate(ip)
        violationCounts.invalidate(ip)
        logger.info("IP $ip has been manually unblocked")
    }
}

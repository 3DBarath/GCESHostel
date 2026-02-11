package com.barath.gceshostelserver.security

import com.github.benmanes.caffeine.cache.Cache
import com.github.benmanes.caffeine.cache.Caffeine
import io.github.bucket4j.Bandwidth
import io.github.bucket4j.Bucket
import io.github.bucket4j.Refill
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Endpoint types with different rate limit tiers
 */
enum class EndpointType {
    LOGIN,    // Strictest: 5 req/5min - Brute force protection
    ADMIN,    // Moderate: 100 req/min - Few admins
    STUDENT   // Lenient: 1000 req/min - 1000+ students, peak usage safe
}

/**
 * Rate limiting and IP blocking service using Bucket4j (token bucket algorithm)
 * and Caffeine (auto-expiring caches).
 * 
 * Layered defense:
 * 1. Blacklist check (O(1) - fastest)
 * 2. Rate limit check (token bucket)
 * 3. Violation tracking and auto-banning
 */
@Service
class SecurityService {
    
    private val logger = LoggerFactory.getLogger(SecurityService::class.java)
    
    // Storage for rate-limit buckets per IP and endpoint type
    private val bucketCache = ConcurrentHashMap<String, Bucket>()
    
    // Violation counter: tracks how many times an IP exceeded limits
    // Auto-expires after 10 minutes to reset threat level
    private val violationCounts: Cache<String, Int> = Caffeine.newBuilder()
        .expireAfterWrite(10, TimeUnit.MINUTES)
        .build()
    
    // IP Blacklist (Penalty Box) maps IP to Expiration Timestamp (Epoch MS)
    // We set a long retention (24h) to ensure we can check the timestamp manually
    // independent of variable ban durations.
    private val ipBlacklist: Cache<String, Long> = Caffeine.newBuilder()
        .expireAfterWrite(24, TimeUnit.HOURS)
        .build()
        
    // Track Ban Levels per IP_Endpoint (Level 1, 2, 3...)
    // Resets after 24 hours of good behavior
    private val banLevelCache: Cache<String, Int> = Caffeine.newBuilder()
        .expireAfterWrite(24, TimeUnit.HOURS)
        .build()
    
    /**
     * Check if an IP is currently banned.
     * Returns true only if the ban expiration time is in the future.
     */
    fun isIpBlocked(ip: String): Boolean {
        val expiresAt = ipBlacklist.getIfPresent(ip)
        return expiresAt != null && expiresAt > System.currentTimeMillis()
    }

    /**
     * Get the remaining ban duration in seconds.
     * Returns 0 if not banned.
     */
    fun getBanRemainingSeconds(ip: String): Long {
        val expiresAt = ipBlacklist.getIfPresent(ip) ?: return 0
        val remaining = expiresAt - System.currentTimeMillis()
        return if (remaining > 0) remaining / 1000 else 0
    }
    
    /**
     * Get or create a rate-limit bucket for the given IP and endpoint type
     */
    fun resolveBucket(ip: String, endpointType: EndpointType): Bucket {
        val key = "${ip}_${endpointType.name}"
        return bucketCache.computeIfAbsent(key) { createBucket(endpointType) }
    }
    
    fun recordViolation(ip: String, endpointType: EndpointType) {
        val currentViolations = violationCounts.getIfPresent(ip) ?: 0
        val newCount = currentViolations + 1
        
        val threshold = when (endpointType) {
            EndpointType.LOGIN -> 3    // Very strict for login
            EndpointType.ADMIN -> 5    // Moderate for admin
            EndpointType.STUDENT -> 10 // Lenient for students (1000+ users)
        }
        
        if (newCount >= threshold) {
            blockIpProgressively(ip, endpointType)
            // Reset violation count after banning so they start fresh after ban expires?
            // Or keep it? If we keep it, they get banned immediately again?
            // Usually, we reset violations or let them expire. 
            // Better to invalidate violations so they get a fresh "threshold" chances after ban.
            violationCounts.invalidate(ip)
        } else {
            violationCounts.put(ip, newCount)
            logger.warn("Rate limit violation #$newCount for IP: $ip on ${endpointType.name} endpoint")
        }
    }
    
    /**
     * Ban an IP address using progressive logic (5m -> 10m -> 20m)
     */
    private fun blockIpProgressively(ip: String, endpointType: EndpointType) {
        val key = "${ip}_${endpointType.name}"
        val currentLevel = banLevelCache.getIfPresent(key) ?: 0
        val newLevel = currentLevel + 1
        banLevelCache.put(key, newLevel)

        // Ban Duration in Minutes based on level: 1->5, 2->10, 3->20, 4+->40 (capped at 60?)
        // User said: "5 mins then 10 then 20"
        val durationMinutes = when {
            newLevel == 1 -> 5L
            newLevel == 2 -> 10L
            newLevel == 3 -> 20L
            else -> 60L // Cap at 1 hour for subsequent violations
        }
        
        val expiresAt = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(durationMinutes)
        ipBlacklist.put(ip, expiresAt)
        
        logger.error("SECURITY ALERT: IP $ip banned for $durationMinutes min (Level $newLevel) due to ${endpointType.name} violations")
    }
    
    /**
     * Create a new token bucket based on endpoint type
     */
    private fun createBucket(endpointType: EndpointType): Bucket {
        val bandwidth = when (endpointType) {
            EndpointType.LOGIN -> {
                // 5 requests per 5 minutes
                Bandwidth.classic(5, Refill.intervally(5, Duration.ofMinutes(5)))
            }
            EndpointType.ADMIN -> {
                // 100 requests per minute
                Bandwidth.classic(100, Refill.intervally(100, Duration.ofMinutes(1)))
            }
            EndpointType.STUDENT -> {
                // 1000 requests per minute (accommodates 1000+ students)
                Bandwidth.classic(1000, Refill.intervally(1000, Duration.ofMinutes(1)))
            }
        }
        
        return Bucket.builder()
            .addLimit(bandwidth)
            .build()
    }
    
    /**
     * Get current violation count for an IP (for monitoring/debugging)
     */
    fun getViolationCount(ip: String): Int {
        return violationCounts.getIfPresent(ip) ?: 0
    }
    
    /**
     * Manually unblock an IP (admin override)
     */
    fun unblockIp(ip: String) {
        ipBlacklist.invalidate(ip)
        violationCounts.invalidate(ip)
        logger.info("IP $ip has been manually unblocked")
    }
}

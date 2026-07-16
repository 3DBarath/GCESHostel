package com.barath.gceshostelserver.config

import jakarta.annotation.PreDestroy
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * Provides a Spring-managed [CoroutineScope] for fire-and-forget async operations
 * that must survive the HTTP request lifecycle (e.g. FCM token update, login audit).
 *
 * Uses [SupervisorJob] so that a failure in one child coroutine does not cancel siblings.
 * The scope is cancelled automatically via [@PreDestroy] when the application context shuts down.
 */
@Configuration
class CoroutineScopeConfig {

    private val applicationScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineName("app-async-scope")
    )

    @Bean
    fun applicationCoroutineScope(): CoroutineScope {
        return applicationScope
    }

    @PreDestroy
    fun destroy() {
        applicationScope.cancel()
    }
}

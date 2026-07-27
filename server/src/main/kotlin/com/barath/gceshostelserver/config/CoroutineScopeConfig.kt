package com.barath.gceshostelserver.config

import jakarta.annotation.PreDestroy
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * Provides a Spring-managed [CoroutineScope] for fire-and-forget async operations
 * that must survive the HTTP request lifecycle (e.g. FCM token update, login audit).
 *
 * Uses [SupervisorJob] so that a failure in one child coroutine does not cancel siblings.
 * Includes a [CoroutineExceptionHandler] to log unhandled async errors cleanly.
 * The scope is cancelled automatically via [@PreDestroy] when the application context shuts down.
 */
@Configuration
class CoroutineScopeConfig {

    private val log = LoggerFactory.getLogger(CoroutineScopeConfig::class.java)

    private val coroutineExceptionHandler = CoroutineExceptionHandler { ctx, throwable ->
        log.error("Uncaught exception in coroutine context [{}]: {}", ctx[CoroutineName]?.name ?: "unknown", throwable.message, throwable)
    }

    private val applicationScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineName("app-async-scope") + coroutineExceptionHandler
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


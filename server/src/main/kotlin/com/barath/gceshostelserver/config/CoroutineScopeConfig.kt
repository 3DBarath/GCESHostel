package com.barath.gceshostelserver.config

import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * Provides a Spring-managed [CoroutineScope] for fire-and-forget async operations
 * that must survive the HTTP request lifecycle (e.g. FCM token update, login audit).
 *
 * Uses [SupervisorJob] so that a failure in one child coroutine does not cancel siblings.
 * The scope is closed automatically when the application context shuts down.
 */
@Configuration
class CoroutineScopeConfig {

    @Bean(destroyMethod = "close")
    fun applicationCoroutineScope(): CoroutineScope {
        return CoroutineScope(
            SupervisorJob() + Dispatchers.IO + CoroutineName("app-async-scope")
        )
    }
}

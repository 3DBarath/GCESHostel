package com.barath.gceshostelserver.util

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager

/**
 * Runs a callback after the current transaction commits successfully.
 *
 * If there is no active transaction, the callback runs immediately.
 * If the transaction rolls back, the callback is silently dropped
 * (no FCM notification sent for a failed operation).
 *
 * Usage:
 * ```kotlin
 * afterCommitExecutor.execute {
 *     fcmService.sendNotification(...)
 * }
 * ```
 */
@Component
class AfterCommitExecutor {

    private val log = LoggerFactory.getLogger(AfterCommitExecutor::class.java)

    fun execute(action: () -> Unit) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action()
            return
        }

        TransactionSynchronizationManager.registerSynchronization(
            object : TransactionSynchronization {
                override fun afterCommit() {
                    try {
                        action()
                    } catch (e: Exception) {
                        log.warn("After-commit callback failed: {}", e.message)
                    }
                }

                override fun afterCompletion(status: Int) {
                    if (status != TransactionSynchronization.STATUS_COMMITTED) {
                        log.debug("After-commit callback dropped — transaction did NOT commit (status={})", status)
                    }
                }
            }
        )
    }
}

package com.barath.gceshostelserver.config

import org.slf4j.LoggerFactory
import org.springframework.boot.CommandLineRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.core.JdbcTemplate

@Configuration
class DatabaseCleanupConfig {

    private val log = LoggerFactory.getLogger(DatabaseCleanupConfig::class.java)

    @Bean
    fun runCleanup(jdbcTemplate: JdbcTemplate) = CommandLineRunner {
        try {
            val sql = "DELETE FROM student_active_tokens WHERE token_id NOT IN (SELECT id FROM menu_tokens)"
            val deleted = jdbcTemplate.update(sql)
            if (deleted > 0) {
                log.warn("Database cleanup: {} orphaned token assignments removed", deleted)
            }
        } catch (e: Exception) {
            log.error("Database cleanup failed: {}", e.message)
        }
    }
}

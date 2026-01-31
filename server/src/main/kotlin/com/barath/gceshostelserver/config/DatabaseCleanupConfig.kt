package com.barath.gceshostelserver.config

import org.springframework.boot.CommandLineRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.core.JdbcTemplate

@Configuration
class DatabaseCleanupConfig {

    @Bean
    fun runCleanup(jdbcTemplate: JdbcTemplate) = CommandLineRunner {
        try {
            // UPDATE TO NEW SCHEMA: Use 'token_id' instead of 'token_key'
            val sql = "DELETE FROM student_active_tokens WHERE token_id NOT IN (SELECT id FROM menu_tokens)"
            val deleted = jdbcTemplate.update(sql)
            if (deleted > 0) {
                println("Database cleanup finished: $deleted Orphaned tokens removed.")
            }
        } catch (e: Exception) {
            // Log but don't crash (since table might be empty/dropping)
            println("Database cleanup skipped: ${e.message}")
        }
    }
}

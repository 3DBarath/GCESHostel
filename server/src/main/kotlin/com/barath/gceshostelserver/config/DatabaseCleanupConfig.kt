package com.barath.gceshostelserver.config

import org.springframework.boot.CommandLineRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.core.JdbcTemplate

@Configuration
class DatabaseCleanupConfig {

    @Bean
    fun cleanupOrphanedTokens(jdbcTemplate: JdbcTemplate): CommandLineRunner {
        return CommandLineRunner {
            try {
                // Remove rows in join table that reference non-existent tokens
                val sql = "DELETE FROM student_active_tokens WHERE token_key NOT IN (SELECT token_key FROM menu_tokens)"
                val deleted = jdbcTemplate.update(sql)
                if (deleted > 0) {
                    println("Cleaned up $deleted orphaned rows from student_active_tokens.")
                }
            } catch (e: Exception) {
                println("Database cleanup skipped (Table might not exist yet): ${e.message}")
            }
        }
    }
}

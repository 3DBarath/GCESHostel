package com.barath.gceshostelserver.config

import com.zaxxer.hikari.HikariDataSource
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary
import org.springframework.core.env.Environment
import java.sql.Connection
import java.sql.DriverManager
import javax.sql.DataSource

@Configuration
class DataSourceConfig {

    private val log = LoggerFactory.getLogger(javaClass)

    @Bean
    @Primary
    fun dataSource(env: Environment): DataSource {
        // Credentials must come from environment or .env file — no hardcoded fallbacks
        val localUrl = env.getProperty("DB_URL")
            ?: throw IllegalStateException("DB_URL is not set. Configure it in server/.env or system environment.")
        val localUser = env.getProperty("DB_USERNAME")
            ?: throw IllegalStateException("DB_USERNAME is not set. Configure it in server/.env or system environment.")
        val localPass = env.getProperty("DB_PASSWORD")
            ?: throw IllegalStateException("DB_PASSWORD is not set. Configure it in server/.env or system environment.")

        val cloudUrl = env.getProperty("CLOUD_DB_URL")
        val cloudUser = env.getProperty("CLOUD_DB_USERNAME")
        val cloudPass = env.getProperty("CLOUD_DB_PASSWORD")

        // Probe local DB with a quick connection attempt
        val useLocal = isLocalDbReachable(localUrl, localUser, localPass)

        val finalUrl: String
        val finalUser: String
        val finalPass: String

        if (useLocal) {
            log.info("Local PostgreSQL is reachable — using LOCAL database")
            finalUrl = localUrl
            finalUser = localUser
            finalPass = localPass
        } else if (cloudUrl != null && cloudUser != null && cloudPass != null) {
            log.info("Local PostgreSQL not reachable — falling back to CLOUD database")
            finalUrl = cloudUrl
            finalUser = cloudUser
            finalPass = cloudPass
        } else {
            throw IllegalStateException(
                "Local DB is unreachable and CLOUD_DB_URL/CLOUD_DB_USERNAME/CLOUD_DB_PASSWORD are not all set. " +
                    "Either start local PostgreSQL (docker-compose up) or configure cloud credentials."
            )
        }

        // Build HikariCP DataSource with optimal settings
        val ds = HikariDataSource()
        ds.jdbcUrl = finalUrl
        ds.username = finalUser
        ds.password = finalPass
        ds.driverClassName = "org.postgresql.Driver"

        // Pool settings
        ds.connectionTimeout = 3000
        ds.maximumPoolSize = 3
        ds.minimumIdle = 1
        ds.idleTimeout = 300000
        ds.maxLifetime = 600000
        ds.keepaliveTime = 60000
        ds.leakDetectionThreshold = 30000

        // prepareThreshold=0 for Supabase pgBouncer compatibility
        ds.addDataSourceProperty("prepareThreshold", "0")

        log.info("DataSource configured — URL: {}, User: {}", maskPassword(finalUrl), finalUser)
        return ds
    }

    /**
     * Attempts a fast connection probe to local PostgreSQL.
     * Uses a 1-second login timeout to avoid blocking startup.
     */
    private fun isLocalDbReachable(url: String, user: String, pass: String): Boolean {
        return try {
            DriverManager.setLoginTimeout(1)
            DriverManager.getConnection(url, user, pass).use { conn: Connection ->
                conn.isValid(1).also { valid ->
                    log.debug("Local DB probe result: reachable=$valid")
                }
            }
        } catch (e: Exception) {
            log.debug("Local DB not reachable: ${e.message}")
            false
        }
    }

    private fun maskPassword(url: String): String {
        return url.replace(Regex("password=[^&]*"), "password=****")
            .replace(Regex("://([^:]+):([^@]+)@"), "://$1:****@")
    }
}

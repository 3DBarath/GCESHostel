package com.barath.gceshostelserver.config

import com.zaxxer.hikari.HikariDataSource
import io.micrometer.core.instrument.MeterRegistry
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary
import org.springframework.core.env.Environment
import javax.sql.DataSource

@Configuration
class DataSourceConfig {

    private val log = LoggerFactory.getLogger(javaClass)

    @Bean
    @Primary
    fun dataSource(
        env: Environment,
        meterRegistryProvider: ObjectProvider<MeterRegistry>
    ): DataSource {
        var dbUrl = env.getProperty("DB_URL")
            ?: throw IllegalStateException("DB_URL is not set. Configure it in server/.env or system environment.")
        val dbUser = env.getProperty("DB_USERNAME")
            ?: throw IllegalStateException("DB_USERNAME is not set. Configure it in server/.env or system environment.")
        val dbPass = env.getProperty("DB_PASSWORD")
            ?: throw IllegalStateException("DB_PASSWORD is not set. Configure it in server/.env or system environment.")

        // Normalize DB_URL if missing "jdbc:" prefix (e.g. from cloud providers)
        if (!dbUrl.startsWith("jdbc:")) {
            dbUrl = if (dbUrl.startsWith("postgres://")) {
                "jdbc:postgresql://" + dbUrl.removePrefix("postgres://")
            } else {
                "jdbc:$dbUrl"
            }
        }

        val isLocal = dbUrl.contains("localhost") || dbUrl.contains("127.0.0.1")
        log.info("Using {} database", if (isLocal) "LOCAL" else "REMOTE/CLOUD")

        val ds = HikariDataSource()
        ds.jdbcUrl = dbUrl
        ds.username = dbUser
        ds.password = dbPass
        ds.driverClassName = "org.postgresql.Driver"

        // Pool settings from spring.datasource.hikari.* (with production defaults)
        ds.connectionTimeout = env.getProperty("spring.datasource.hikari.connection-timeout", Long::class.java, 10000L)
        ds.validationTimeout = env.getProperty("spring.datasource.hikari.validation-timeout", Long::class.java, 3000L)
        ds.maximumPoolSize = env.getProperty("spring.datasource.hikari.maximum-pool-size", Int::class.java, 10)
        ds.minimumIdle = env.getProperty("spring.datasource.hikari.minimum-idle", Int::class.java, 2)
        ds.idleTimeout = env.getProperty("spring.datasource.hikari.idle-timeout", Long::class.java, 300000L)
        ds.maxLifetime = env.getProperty("spring.datasource.hikari.max-lifetime", Long::class.java, 600000L)
        ds.keepaliveTime = env.getProperty("spring.datasource.hikari.keepalive-time", Long::class.java, 60000L)
        ds.leakDetectionThreshold = env.getProperty("spring.datasource.hikari.leak-detection-threshold", Long::class.java, 30000L)
        meterRegistryProvider.ifAvailable?.let { ds.metricRegistry = it }

        // PostgreSQL performance properties
        ds.addDataSourceProperty("reWriteBatchedInserts", "true")
        ds.addDataSourceProperty("tcpKeepAlive", "true")
        ds.addDataSourceProperty("binaryTransfer", "true")
        ds.addDataSourceProperty("ApplicationName", "gceshostelserver")

        log.info("DataSource configured — URL: {}, User: {}", maskPassword(dbUrl), dbUser)
        return ds
    }

    private fun maskPassword(url: String): String {
        return url.replace(Regex("password=[^&]*"), "password=****")
            .replace(Regex("://([^:]+):([^@]+)@"), "://$1:****@")
    }
}

package com.barath.gceshostelserver.config

import com.zaxxer.hikari.HikariDataSource
import org.slf4j.LoggerFactory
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
    fun dataSource(env: Environment): DataSource {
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

        log.info("Using LOCAL database")

        val ds = HikariDataSource()
        ds.jdbcUrl = dbUrl
        ds.username = dbUser
        ds.password = dbPass
        ds.driverClassName = "org.postgresql.Driver"

        // Pool settings for high-throughput local & cloud connections
        ds.connectionTimeout = 10000
        ds.maximumPoolSize = 10
        ds.minimumIdle = 3
        ds.idleTimeout = 300000
        ds.maxLifetime = 600000
        ds.keepaliveTime = 60000
        ds.leakDetectionThreshold = 30000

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

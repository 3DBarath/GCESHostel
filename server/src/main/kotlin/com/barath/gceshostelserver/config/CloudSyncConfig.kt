package com.barath.gceshostelserver.config

import com.zaxxer.hikari.HikariDataSource
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.core.JdbcTemplate
import javax.sql.DataSource

@Configuration
@ConditionalOnProperty(name = ["app.sync.enabled"], havingValue = "true")
@ConditionalOnProperty(name = ["app.sync.cloud-url"])
class CloudSyncConfig {

    private val log = LoggerFactory.getLogger(javaClass)

    @Value("\${app.sync.cloud-url:}")
    private lateinit var cloudUrl: String

    @Value("\${app.sync.cloud-username:}")
    private lateinit var cloudUser: String

    @Value("\${app.sync.cloud-password:}")
    private lateinit var cloudPass: String

    @Bean
    fun cloudDataSource(): DataSource {
        if (cloudUrl.isBlank()) {
            log.warn("SYNC_ENABLED=true but app.sync.cloud-url is blank - cloud sync will be disabled")
            throw IllegalStateException("CLOUD_DB_URL not set while SYNC_ENABLED=true")
        }
        var url = cloudUrl
        if (!url.startsWith("jdbc:")) {
            url = if (url.startsWith("postgres://")) "jdbc:postgresql://" + url.removePrefix("postgres://") else "jdbc:$url"
        }
        log.info("Cloud sync DataSource configured -> {}", url.replace(Regex("://([^:]+):([^@]+)@"), "://\$1:****@"))
        if (cloudUser.isBlank()) {
            log.warn("CLOUD_DB_USERNAME not set - cloud sync disabled")
            throw IllegalStateException("CLOUD_DB_USERNAME not set")
        }
        val ds = HikariDataSource()
        ds.jdbcUrl = url
        ds.username = cloudUser
        ds.password = cloudPass
        ds.driverClassName = "org.postgresql.Driver"
        ds.maximumPoolSize = 3
        ds.minimumIdle = 1
        ds.connectionTimeout = 10000
        ds.addDataSourceProperty("ApplicationName", "gceshostel-sync")
        return ds
    }

    @Bean
    fun cloudJdbcTemplate(cloudDataSource: DataSource): JdbcTemplate = JdbcTemplate(cloudDataSource)
}

package com.barath.gceshostelserver.config

import net.javacrumbs.shedlock.core.LockProvider
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.core.JdbcTemplate

@Configuration
@EnableSchedulerLock(defaultLockAtMostFor = "10m")
class ShedLockConfig {

    private val log = LoggerFactory.getLogger(javaClass)

    /**
     * All instances must contend on the SAME lock table, otherwise each
     * server runs every @Scheduled job and users get duplicate notifications.
     *
     * Server 1 (SYNC_ENABLED=true) locks on the CLOUD database via
     * cloudJdbcTemplate. Other instances (e.g. Render, SYNC_ENABLED=false)
     * have no cloud beans and fall back to their primary DataSource, which
     * is the same cloud database. Either way every scheduler lock lives on
     * the cloud DB only — never on a per-instance local database.
     */
    @Bean
    @org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization
    fun lockProvider(
        jdbcTemplate: JdbcTemplate,
        @Qualifier("cloudJdbcTemplate") cloudJdbcProvider: ObjectProvider<JdbcTemplate>,
        @Value("\${app.sync.enabled:false}") syncEnabled: Boolean
    ): LockProvider {
        val cloudJdbc = cloudJdbcProvider.ifAvailable
        if (syncEnabled && cloudJdbc == null) {
            throw IllegalStateException(
                "SYNC_ENABLED=true requires CLOUD_DB_URL / cloudJdbcTemplate for shared ShedLock coordination; " +
                    "refusing to fall back to local DataSource"
            )
        }
        val chosen = cloudJdbc ?: jdbcTemplate
        log.info(
            "ShedLock store -> {}",
            if (cloudJdbc != null) "CLOUD database (shared lock across instances)"
            else "primary DataSource (no cloud sync configured)"
        )
        chosen.execute("SELECT name, lock_until, locked_at, locked_by FROM shedlock LIMIT 0")
        return JdbcTemplateLockProvider(
            JdbcTemplateLockProvider.Configuration.builder()
                .withJdbcTemplate(chosen)
                .usingDbTime()          // use DB clock, not app-server clock
                .build()
        )
    }
}

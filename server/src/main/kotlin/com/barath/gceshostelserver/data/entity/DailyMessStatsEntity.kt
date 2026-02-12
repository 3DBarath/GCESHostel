package com.barath.gceshostelserver.data.entity

import com.barath.gceshostelserver.data.entity.json.DailyMessStatsJson
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.type.SqlTypes.JSON
import java.time.LocalDate

@Entity
@Table(name = "daily_mess_stats")
class DailyMessStatsEntity(
    @Id
    val date: LocalDate,

    // Stored as JSONB in PostgreSQL
    @org.hibernate.annotations.JdbcTypeCode(JSON)
    @Column(name = "stats", columnDefinition = "jsonb")
    var stats: DailyMessStatsJson = DailyMessStatsJson()
)

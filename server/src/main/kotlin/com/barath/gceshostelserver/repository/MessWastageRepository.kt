package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.MessWastageEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.time.LocalDate

interface MessWastageRepository : JpaRepository<MessWastageEntity, LocalDate>

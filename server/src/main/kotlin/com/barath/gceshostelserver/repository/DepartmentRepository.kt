package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.DepartmentEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface DepartmentRepository : JpaRepository<DepartmentEntity, String>

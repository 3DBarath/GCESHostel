package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.StudentEntity
import org.springframework.data.jpa.repository.JpaRepository

interface StudentRepository : JpaRepository<StudentEntity, String> {


}
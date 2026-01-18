package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.entity.UserEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
interface UserRepository : JpaRepository<UserEntity, String> {

    @Query("SELECT s FROM StudentEntity s")
    fun findAllStudents(): List<StudentEntity>

    @Query(
        value = """
        SELECT 
            year, 
            dept, 
            COUNT(*) FILTER (WHERE attendance = TRUE) AS totalDeptWise
        FROM students
        GROUP BY year, dept
        ORDER BY year, dept
    """,
        nativeQuery = true
    )
    fun getAttendanceRaw(): List<Array<Any>>
}

interface AttendanceProjection {
    val year: Int
    val dept: String
    val totalDeptWise: Long
}
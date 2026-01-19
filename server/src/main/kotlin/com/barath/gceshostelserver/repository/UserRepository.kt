package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.entity.UserEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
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
            gender,
            COUNT(*) FILTER (WHERE attendance = TRUE) AS totalDeptWise
        FROM students
        GROUP BY year, dept, gender
        ORDER BY year, dept,gender
    """,
        nativeQuery = true
    )
    fun getAttendanceRaw(): List<Map<String, Any>>

    @Query(
        value = """
        SELECT u.name
            FROM users u
            JOIN eggs e ON u.id = e.user_id
            JOIN students s ON u.id = s.user_id
            WHERE s.year = :year AND s.dept = :dept AND s.gender = :gender
    """,
        nativeQuery = true
    )
    fun getTokenNameListByYearAndDept(
        @Param("year") year: Int,
        @Param("dept") dept: String,
        @Param("gender") gender: String
    ): List<String>

}
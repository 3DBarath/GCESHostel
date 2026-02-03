package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.StudentEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

interface StudentRepository : JpaRepository<StudentEntity, String> {

    @Query("SELECT s.fcmToken FROM StudentEntity s WHERE s.fcmToken IS NOT NULL")
    fun findAllStudentTokens(): List<String>

    @Query("SELECT s.fcmToken FROM StudentEntity s WHERE s.admin_level <> 'NONE'")
    fun findAllAdminTokens(): List<String>

    @org.springframework.data.jpa.repository.Query(
        """
        SELECT s.fcmToken FROM StudentEntity s 
        WHERE s.fcmToken IS NOT NULL 
        AND s.id NOT IN (
            SELECT d.student.id FROM StudentDailyStatusEntity d 
            WHERE d.isVerified = true
        )
    """
    )
    fun findUnverifiedTokens(): List<String>


}
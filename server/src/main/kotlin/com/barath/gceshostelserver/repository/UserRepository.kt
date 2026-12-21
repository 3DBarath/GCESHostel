package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.entity.UserEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface UserRepository : JpaRepository<UserEntity, String> {

    // Profile fetch — uses StudentRepository's entity graph when applicable
    @Query("SELECT u FROM UserEntity u WHERE u.id = :id AND TYPE(u) IN (StudentEntity, StaffEntity)")
    fun findProfileById(@Param("id") id: String): java.util.Optional<UserEntity>

    // Flexible login lookup — tries id (UUID) first, then register number
    @Query("SELECT u FROM UserEntity u WHERE u.id = :identifier AND TYPE(u) IN (StudentEntity, StaffEntity)")
    fun findByIdentifierById(@Param("identifier") identifier: String): UserEntity?

    fun findByIdentifier(identifier: String): UserEntity? {
        return findByIdentifierById(identifier)
            ?: identifier.toLongOrNull()?.let { findByRollNumber(it) }?.takeIf { it.displayNumber == identifier }
    }

    @Query("SELECT u FROM UserEntity u WHERE u.rollNumber = :rollNumber AND TYPE(u) IN (StudentEntity, StaffEntity)")
    fun findByRollNumber(@Param("rollNumber") rollNumber: Long): UserEntity?


    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM UserEntity u WHERE u.id = :id AND TYPE(u) IN (StudentEntity, StaffEntity)")
    fun findByIdForUpdate(@Param("id") id: String): java.util.Optional<UserEntity>

    /** Lightweight — returns only (id, fcmToken) pairs for bulk operations */
    @Query("SELECT u.id, u.fcmToken FROM UserEntity u WHERE u.id IN :ids")
    fun findFcmTokensByIds(@Param("ids") ids: Collection<String>): List<Array<Any?>>

    fun findByEmail(email: String): java.util.Optional<UserEntity>

    fun findByResetPasswordToken(token: String): java.util.Optional<UserEntity>

    @Query("SELECT s FROM StudentEntity s")
    fun findAllStudents(): List<StudentEntity>

    @Query(
        """
    SELECT new com.barath.common.dto.ManagedStudentDTO(
        s.id, s.name, s.isProfileComplete, s.year, s.dept, s.gender,
        s.role,
        s.isEnabled, s.attendance,
        COALESCE(ds.isVerified, false),
        COALESCE(s.studentNumber, CAST(s.rollNumber AS string)),
        s.email, s.scheme75
    )
    FROM StudentEntity s
    LEFT JOIN s.studentDailyStatus ds
    WHERE (:dept IS NULL OR s.dept = :dept)
    AND (:year IS NULL OR s.year = :year)
    AND (:gender IS NULL OR s.gender = :gender)
    AND (:role IS NULL OR COALESCE(s.role, 'NONE') = :role)
    AND (s.id != :headId)
    AND (s.role IS NULL OR s.role != 'DEV_ADMIN')
    AND (s.year > 0)
    ORDER BY s.rollNumber ASC NULLS LAST, s.id ASC
"""
    )
    fun findManagedStudentDTOs(
        @Param("dept") dept: String?,
        @Param("year") year: Int?,
        @Param("gender") gender: String?,
        @Param("role") role: String?,
        @Param("headId") headId: String,
        pageable: org.springframework.data.domain.Pageable
    ): List<com.barath.common.dto.ManagedStudentDTO>

    @Query(
        """
    SELECT COUNT(s)
    FROM StudentEntity s
    WHERE (:dept IS NULL OR s.dept = :dept)
    AND (:year IS NULL OR s.year = :year)
    AND (:gender IS NULL OR s.gender = :gender)
    AND (:role IS NULL OR COALESCE(s.role, 'NONE') = :role)
    AND (s.id != :headId)
    AND (s.role IS NULL OR s.role != 'DEV_ADMIN')
    AND (s.year > 0)
"""
    )
    fun countManagedStudents(
        @Param("dept") dept: String?,
        @Param("year") year: Int?,
        @Param("gender") gender: String?,
        @Param("role") role: String?,
        @Param("headId") headId: String
    ): Long

    @Query(
        """
    SELECT new com.barath.common.dto.ManagedStaffDTO(
        s.id, s.name, s.role, s.gender, s.department, s.phoneNumber, s.isEnabled, s.email, s.isProfileComplete
    )
    FROM StaffEntity s
    ORDER BY s.id ASC
"""
    )
    fun findManagedStaffDTOs(): List<com.barath.common.dto.ManagedStaffDTO>


    @Query(
        """
        SELECT s FROM StaffEntity s 
        WHERE s.role IS NOT NULL AND (
            s.role LIKE CONCAT(:prefix, '%')
        )
    """
    )
    fun findStaffByRolePrefix(@Param("prefix") prefix: String): List<com.barath.gceshostelserver.data.entity.StaffEntity>

    @Query(
        """
        SELECT s FROM StaffEntity s 
        WHERE s.role IS NOT NULL AND (
            s.role LIKE CONCAT(:prefix1, '%') 
            OR s.role LIKE CONCAT(:prefix2, '%')
        )
    """
    )
    fun findStaffByTwoRolePrefixes(
        @Param("prefix1") prefix1: String,
        @Param("prefix2") prefix2: String
    ): List<com.barath.gceshostelserver.data.entity.StaffEntity>

    @Query(
        """
        SELECT s FROM StaffEntity s 
        WHERE s.role IS NOT NULL AND (
            s.role LIKE CONCAT(:prefix1, '%') 
            OR s.role LIKE CONCAT(:prefix2, '%')
            OR s.role LIKE CONCAT(:prefix3, '%')
            OR s.role LIKE CONCAT(:prefix4, '%')
        )
    """
    )
    fun findStaffByFourRolePrefixes(
        @Param("prefix1") prefix1: String,
        @Param("prefix2") prefix2: String,
        @Param("prefix3") prefix3: String,
        @Param("prefix4") prefix4: String
    ): List<com.barath.gceshostelserver.data.entity.StaffEntity>


    @Query(
        """
        SELECT s FROM StudentEntity s
        WHERE (LOWER(s.name) LIKE LOWER(CONCAT('%', :query, '%'))
        OR LOWER(s.id) LIKE LOWER(CONCAT('%', :query, '%'))
        OR COALESCE(s.studentNumber, CAST(s.rollNumber AS string)) LIKE CONCAT('%', :query, '%'))
        ORDER BY s.rollNumber ASC NULLS LAST, s.id ASC
    """
    )
    fun searchUsers(@Param("query") query: String): List<StudentEntity>

    @Query(
        """
        SELECT s FROM StudentEntity s
        WHERE (LOWER(s.name) LIKE LOWER(CONCAT('%', :query, '%'))
           OR LOWER(s.id) LIKE LOWER(CONCAT('%', :query, '%'))
           OR COALESCE(s.studentNumber, CAST(s.rollNumber AS string)) LIKE CONCAT('%', :query, '%'))
        AND (:dept IS NULL OR s.dept = :dept)
        AND (:year IS NULL OR s.year = :year)
        AND (:gender IS NULL OR s.gender = :gender)
        AND (s.role IS NULL OR s.role <> 'DEV_ADMIN')
        AND (s.year > 0)
        ORDER BY s.rollNumber ASC NULLS LAST, s.id ASC
    """
    )
    fun searchUsersScoped(
        @Param("query") query: String,
        @Param("dept") dept: String?,
        @Param("year") year: Int?,
        @Param("gender") gender: String?
    ): List<StudentEntity>

    @Query(
        value = """
        SELECT 
            year, 
            dept, 
            gender,
            COUNT(*) AS totalDeptWise,
            COUNT(*) FILTER (WHERE attendance = TRUE AND user_id NOT IN (:away)) AS presentCount
        FROM students
        WHERE year > 0
        GROUP BY year, dept, gender
        ORDER BY year, dept, gender
    """,
        nativeQuery = true
    )
    fun getAttendanceRaw(@Param("away") away: Collection<String>): List<Map<String, Any>>

    @Query(
        value = """
        SELECT u.name, COALESCE(u.student_number, CAST(u.register_number AS text))
        FROM users u
        JOIN students s ON u.id = s.user_id
        JOIN student_active_tokens sat ON s.user_id = sat.student_id
        JOIN menu_tokens mt ON sat.token_id = mt.id
        WHERE (:year = 0 OR s.year = :year) 
          AND (:dept = '' OR :dept IS NULL OR s.dept = :dept) 
          AND (:gender = '' OR :gender IS NULL OR UPPER(s.gender) = UPPER(:gender))
          AND (:day = '' OR :day IS NULL OR mt.day = :day)
          AND mt.token_name = :tokenName
          AND mt.is_halted = false
          AND s.user_id NOT IN (:away)
        GROUP BY u.name, u.register_number, u.student_number
        ORDER BY u.register_number ASC NULLS LAST, u.name ASC
    """,
        nativeQuery = true
    )
    fun getTokenSubscribersWithDetails(
        @Param("year") year: Int,
        @Param("dept") dept: String,
        @Param("gender") gender: String,
        @Param("day") day: String,
        @Param("tokenName") tokenName: String,
        @Param("away") away: Collection<String>
    ): List<Array<Any?>>

    @Query(
        value = """
        SELECT DISTINCT u.name
        FROM users u
        JOIN students s ON u.id = s.user_id
        JOIN student_active_tokens sat ON s.user_id = sat.student_id
        JOIN menu_tokens mt ON sat.token_id = mt.id
        WHERE (:year = 0 OR s.year = :year) 
          AND (:dept = '' OR :dept IS NULL OR s.dept = :dept) 
          AND (:gender = '' OR :gender IS NULL OR UPPER(s.gender) = UPPER(:gender))
          AND (:day = '' OR :day IS NULL OR mt.day = :day)
          AND mt.token_name = :tokenName
          AND mt.is_halted = false
        ORDER BY u.name ASC
    """,
        nativeQuery = true
    )
    fun getTokenNameListByYearAndDept(
        @Param("year") year: Int,
        @Param("dept") dept: String,
        @Param("gender") gender: String,
        @Param("day") day: String,
        @Param("tokenName") tokenName: String
    ): List<String>

    @Query(
        value = """
        SELECT DISTINCT u.name
        FROM users u
        JOIN students s ON u.id = s.user_id
        JOIN student_active_tokens sat ON s.user_id = sat.student_id
        JOIN menu_tokens mt ON sat.token_id = mt.id
        WHERE (:year = 0 OR s.year = :year) 
          AND (:dept = '' OR :dept IS NULL OR s.dept = :dept) 
          AND (:gender = '' OR :gender IS NULL OR UPPER(s.gender) = UPPER(:gender))
          AND (:day = '' OR :day IS NULL OR mt.day = :day)
          AND mt.token_name = :tokenName
          AND mt.is_halted = false
        ORDER BY u.name ASC
    """,
        nativeQuery = true
    )
    fun getSubscriberNames(
        @Param("year") year: Int,
        @Param("dept") dept: String,
        @Param("gender") gender: String,
        @Param("day") day: String,
        @Param("tokenName") tokenName: String
    ): List<String>


    @Query(
        """
        SELECT s.gender, s.year, s.dept, mt.tokenName, s.id
        FROM StudentEntity s
        JOIN s.activeTokens mt
        WHERE mt.day = :day
        AND mt.isHalted = false
        AND s.year > 0
    """
    )
    fun findActiveTokenDetailsByDay(@Param("day") day: String): List<Array<Any>>

    @Query(
        """
        SELECT u.fcmToken
        FROM UserEntity u
        LEFT JOIN StudentEntity s ON u.id = s.id
        WHERE u.fcmToken IS NOT NULL
        AND (
          (s.id IS NOT NULL AND (:dept IS NULL OR s.dept = :dept) AND (:year IS NULL OR s.year = :year) AND (:gender IS NULL OR s.gender = :gender))
          OR
          (s.id IS NULL AND :dept IS NULL AND :year IS NULL AND :gender IS NULL)
        )
    """
    )
    fun findFcmTokensByCriteria(
        @Param("dept") dept: String?,
        @Param("year") year: Int?,
        @Param("gender") gender: String?
    ): List<String>

    fun findByFcmToken(fcmToken: String): UserEntity?

    @Query(
        """
        SELECT u.fcmToken
        FROM UserEntity u
        LEFT JOIN StudentEntity s ON u.id = s.id
        WHERE u.fcmToken IS NOT NULL
        AND (
          (s.id IS NOT NULL AND (:years IS NULL OR s.year IN :years) AND (:depts IS NULL OR s.dept IN :depts) AND (:genders IS NULL OR s.gender IN :genders))
          OR
          (s.id IS NULL AND :years IS NULL AND :depts IS NULL AND :genders IS NULL)
        )
    """
    )
    fun findTokensByListCriteria(
        @Param("years") years: List<Int>?,
        @Param("depts") depts: List<String>?,
        @Param("genders") genders: List<String>?
    ): List<String>

    @Query("SELECT s FROM StudentEntity s WHERE s.dept = :dept AND s.year = :year AND s.gender = :gender AND s.role = :adminLevel")
    fun findByDeptAndYearAndGenderAndAdminLevel(
        @Param("dept") dept: String,
        @Param("year") year: Int,
        @Param("gender") gender: String,
        @Param("adminLevel") adminLevel: String
    ): StudentEntity?

    @Query("SELECT s.fcmToken FROM StaffEntity s WHERE s.fcmToken IS NOT NULL")
    fun findAllStaffTokens(): List<String>

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT s FROM StudentEntity s 
        WHERE (:dept IS NULL OR s.dept = :dept)
        AND (:year IS NULL OR s.year = :year)
        AND (:gender IS NULL OR s.gender = :gender)
        AND (s.year > 0)
    """
    )
    fun findStudentsForBulkUpdate(
        @Param("gender") gender: String?,
        @Param("dept") dept: String?,
        @Param("year") year: Int?
    ): List<StudentEntity>

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM StudentEntity s WHERE s.isEnabled = false AND s.disabledUntil <= :now")
    fun findExpiredStudents(@Param("now") now: java.time.LocalDateTime): List<StudentEntity>

    @org.springframework.data.jpa.repository.Modifying(clearAutomatically = true)
    @Query("UPDATE StudentEntity s SET s.isEnabled = true, s.disabledUntil = null, s.disableReason = null, s.attendance = true WHERE s.isEnabled = false AND s.disabledUntil <= :now")
    fun bulkEnableExpiredStudents(@Param("now") now: java.time.LocalDateTime): Int

    // ──────────────────────────────────────────────
    // Bulk native delete — handles JOINED inheritance
    // cascade: students → weekly_diet_plans,
    //          student_daily_status,
    //          student_permanent_subscriptions,
    //          student_active_tokens
    // ──────────────────────────────────────────────

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "DELETE FROM student_active_tokens WHERE student_id IN :ids", nativeQuery = true)
    fun bulkDeleteActiveTokens(@Param("ids") ids: List<String>): Int

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "DELETE FROM student_permanent_subscriptions WHERE student_id IN :ids", nativeQuery = true)
    fun bulkDeletePermanentSubscriptions(@Param("ids") ids: List<String>): Int

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "DELETE FROM weekly_diet_plans WHERE student_id IN :ids", nativeQuery = true)
    fun bulkDeleteDietPlans(@Param("ids") ids: List<String>): Int

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "DELETE FROM student_daily_status WHERE student_id IN :ids", nativeQuery = true)
    fun bulkDeleteDailyStatus(@Param("ids") ids: List<String>): Int

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "DELETE FROM students WHERE user_id IN :ids", nativeQuery = true)
    fun bulkDeleteStudentRecords(@Param("ids") ids: List<String>): Int

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "DELETE FROM users WHERE id IN :ids", nativeQuery = true)
    fun bulkDeleteUserRecords(@Param("ids") ids: List<String>): Int

    @org.springframework.transaction.annotation.Transactional
    fun deleteStudentCascade(studentId: String): Int {
        val ids = listOf(studentId)
        bulkDeleteActiveTokens(ids)
        bulkDeletePermanentSubscriptions(ids)
        bulkDeleteDietPlans(ids)
        bulkDeleteDailyStatus(ids)
        bulkDeleteStudentRecords(ids)
        return bulkDeleteUserRecords(ids)
    }
}
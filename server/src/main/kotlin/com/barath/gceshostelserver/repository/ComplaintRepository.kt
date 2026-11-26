package com.barath.gceshostelserver.repository

import com.barath.common.data.ComplaintType
import com.barath.gceshostelserver.data.entity.ComplaintEntity
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
interface ComplaintRepository : JpaRepository<ComplaintEntity, Long> {
    
    @Query("SELECT c FROM ComplaintEntity c LEFT JOIN FETCH c.assignedStaff WHERE c.student.id = :studentId ORDER BY c.createdAt DESC")
    fun findByStudentIdOrderByCreatedAtDesc(studentId: String): List<ComplaintEntity>

    @Query(
        value = "SELECT c FROM ComplaintEntity c LEFT JOIN FETCH c.assignedStaff WHERE c.student.id = :studentId ORDER BY c.createdAt DESC",
        countQuery = "SELECT COUNT(c) FROM ComplaintEntity c WHERE c.student.id = :studentId"
    )
    fun findByStudentIdPaginated(studentId: String, pageable: Pageable): Page<ComplaintEntity>

    @Query(
        value = """
            SELECT c FROM ComplaintEntity c
            LEFT JOIN FETCH c.student
            LEFT JOIN FETCH c.assignedStaff
            WHERE c.student.id = :studentId
              AND (:type IS NULL OR c.type = :type)
              AND (:status IS NULL OR c.status = :status)
            ORDER BY c.createdAt DESC
        """,
        countQuery = """
            SELECT COUNT(c) FROM ComplaintEntity c
            WHERE c.student.id = :studentId
              AND (:type IS NULL OR c.type = :type)
              AND (:status IS NULL OR c.status = :status)
        """
    )
    fun findByStudentIdWithFiltersPaginated(
        studentId: String,
        type: ComplaintType?,
        status: String?,
        pageable: Pageable
    ): Page<ComplaintEntity>

    @Query(
        value = """
            SELECT c FROM ComplaintEntity c
            LEFT JOIN FETCH c.student
            LEFT JOIN FETCH c.assignedStaff
            WHERE c.student.year = :year
              AND c.type IN :types
              AND (:status IS NULL OR c.status = :status)
            ORDER BY c.createdAt DESC
        """,
        countQuery = """
            SELECT COUNT(c) FROM ComplaintEntity c
            WHERE c.student.year = :year
              AND c.type IN :types
              AND (:status IS NULL OR c.status = :status)
        """
    )
    fun findPeerComplaintsPaginated(
        year: Int,
        types: List<ComplaintType>,
        status: String?,
        pageable: Pageable
    ): Page<ComplaintEntity>
    
    @Query("""
        SELECT c FROM ComplaintEntity c 
        LEFT JOIN FETCH c.student 
        LEFT JOIN FETCH c.assignedStaff 
        ORDER BY c.createdAt DESC
    """)
    fun findAllWithDetails(): List<ComplaintEntity>

    @Query("""
        SELECT c FROM ComplaintEntity c 
        LEFT JOIN FETCH c.student 
        LEFT JOIN FETCH c.assignedStaff 
        ORDER BY c.createdAt DESC
    """)
    fun findAllWithDetailsPaginated(pageable: Pageable): Page<ComplaintEntity>

    @Query("""
        SELECT c FROM ComplaintEntity c 
        LEFT JOIN FETCH c.student 
        LEFT JOIN FETCH c.assignedStaff 
        WHERE c.type = :type 
        ORDER BY c.createdAt DESC
    """)
    fun findByTypeWithDetailsPaginated(
        type: ComplaintType,
        pageable: Pageable
    ): Page<ComplaintEntity>

    @Query(
        value = """
            SELECT c FROM ComplaintEntity c
            LEFT JOIN FETCH c.student
            LEFT JOIN FETCH c.assignedStaff
            WHERE (:type IS NULL OR c.type = :type)
              AND (:status IS NULL OR c.status = :status)
            ORDER BY c.createdAt DESC
        """,
        countQuery = """
            SELECT COUNT(c) FROM ComplaintEntity c
            WHERE (:type IS NULL OR c.type = :type)
              AND (:status IS NULL OR c.status = :status)
        """
    )
    fun findAllWithFiltersPaginated(
        type: ComplaintType?,
        status: String?,
        pageable: Pageable
    ): Page<ComplaintEntity>

    @Query("SELECT c.status, COUNT(c) FROM ComplaintEntity c WHERE c.student.id = :studentId GROUP BY c.status")
    fun countByStatusForStudent(studentId: String): List<Array<Any>>

    @Query("SELECT c.status, COUNT(c) FROM ComplaintEntity c WHERE c.student.year = :year AND c.type IN :types GROUP BY c.status")
    fun countByStatusForPeer(year: Int, types: List<ComplaintType>): List<Array<Any>>

    @Query("SELECT c.status, COUNT(c) FROM ComplaintEntity c WHERE (:type IS NULL OR c.type = :type) GROUP BY c.status")
    fun countByStatusForAll(type: ComplaintType?): List<Array<Any>>
    
    @Query("SELECT c FROM ComplaintEntity c LEFT JOIN FETCH c.student LEFT JOIN FETCH c.assignedStaff WHERE c.id = :id")
    fun findByIdWithDetails(id: Long): ComplaintEntity?
}

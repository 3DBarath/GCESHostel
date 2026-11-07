package com.barath.gceshostelserver.repository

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
        type: com.barath.common.data.ComplaintType,
        pageable: Pageable
    ): Page<ComplaintEntity>
    
    @Query("SELECT c FROM ComplaintEntity c LEFT JOIN FETCH c.student LEFT JOIN FETCH c.assignedStaff WHERE c.id = :id")
    fun findByIdWithDetails(id: Long): ComplaintEntity?
}

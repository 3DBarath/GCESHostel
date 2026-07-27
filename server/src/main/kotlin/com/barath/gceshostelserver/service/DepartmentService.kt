package com.barath.gceshostelserver.service

import com.barath.common.dto.AddDepartmentRequest
import com.barath.common.dto.DepartmentDTO
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.DepartmentEntity
import com.barath.gceshostelserver.repository.DepartmentRepository
import com.barath.gceshostelserver.repository.StudentRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import jakarta.annotation.PostConstruct
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class DepartmentService(
    private val departmentRepository: DepartmentRepository,
    private val userRepository: UserRepository,
    private val studentRepository: StudentRepository
) {

    @PostConstruct
    fun initDefaultDepartments() {
        if (departmentRepository.count() == 0L) {
            val defaults = listOf(
                DepartmentEntity(code = "CSE", name = "Computer Science & Engineering"),
                DepartmentEntity(code = "ECE", name = "Electronics & Communication Engineering"),
                DepartmentEntity(code = "EEE", name = "Electrical & Electronics Engineering"),
                DepartmentEntity(code = "MECH", name = "Mechanical Engineering"),
                DepartmentEntity(code = "CIVIL", name = "Civil Engineering")
            )
            departmentRepository.saveAll(defaults)
        }
    }

    @Transactional(readOnly = true)
    fun getAllDepartments(): List<DepartmentDTO> {
        return departmentRepository.findAll()
            .sortedBy { it.code }
            .map { DepartmentDTO(code = it.code, name = it.name) }
    }

    @Transactional
    fun addDepartment(adminId: String, request: AddDepartmentRequest): DepartmentDTO {
        val admin = userRepository.getOrThrow(adminId, "User")
        val adminRole = admin.role ?: "NONE"

        if (adminRole != "STAFF_ADMIN" && adminRole != "DEV_ADMIN") {
            throw PermissionDeniedException("Only STAFF_ADMIN or DEV_ADMIN can add new departments")
        }

        val code = request.code.trim().uppercase()
        val name = request.name.trim()

        if (code.isBlank() || name.isBlank()) {
            throw ValidationException("Department Code and Name are mandatory")
        }

        if (!code.matches(Regex("^[A-Z0-9]{2,10}$"))) {
            throw ValidationException("Department Code must be 2 to 10 alphanumeric characters (e.g. CSE, AIML, IT)")
        }

        if (departmentRepository.existsById(code)) {
            throw ValidationException("Department with code $code already exists")
        }

        val entity = DepartmentEntity(
            code = code,
            name = name,
            createdBy = admin.id
        )
        val saved = departmentRepository.save(entity)
        return DepartmentDTO(code = saved.code, name = saved.name)
    }

    @Transactional
    fun deleteDepartment(adminId: String, code: String): String {
        val admin = userRepository.getOrThrow(adminId, "User")
        val adminRole = admin.role ?: "NONE"

        if (adminRole != "STAFF_ADMIN" && adminRole != "DEV_ADMIN") {
            throw PermissionDeniedException("Only STAFF_ADMIN or DEV_ADMIN can delete departments")
        }

        val deptCode = code.trim().uppercase()
        if (!departmentRepository.existsById(deptCode)) {
            throw ValidationException("Department $deptCode not found")
        }

        val hasStudents = studentRepository.findAll().any { it.dept.equals(deptCode, ignoreCase = true) }
        val hasStaff = userRepository.findAll().any { (it as? com.barath.gceshostelserver.data.entity.StaffEntity)?.department.equals(deptCode, ignoreCase = true) }

        if (hasStudents || hasStaff) {
            throw ValidationException("Cannot delete department $deptCode because active users belong to it.")
        }

        departmentRepository.deleteById(deptCode)
        return "Department $deptCode deleted successfully."
    }
}

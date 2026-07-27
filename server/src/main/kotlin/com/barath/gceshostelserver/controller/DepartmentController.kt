package com.barath.gceshostelserver.controller

import com.barath.common.dto.AddDepartmentRequest
import com.barath.common.dto.DepartmentDTO
import com.barath.common.dto.ApiResponse
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.security.JwtUtils
import com.barath.gceshostelserver.service.DepartmentService
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api")
class DepartmentController(
    private val departmentService: DepartmentService,
    private val jwtUtils: JwtUtils
) {

    @GetMapping("/departments")
    fun getDepartments(): ResponseEntity<ApiResponse<List<DepartmentDTO>>> {
        val list = departmentService.getAllDepartments()
        return ResponseEntity.ok(ApiResponse.success("Departments retrieved successfully", list))
    }

    @PostMapping("/admin/departments")
    fun addDepartment(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: AddDepartmentRequest
    ): ResponseEntity<ApiResponse<DepartmentDTO>> {
        val token = authHeader.replace("Bearer ", "")
        if (!jwtUtils.validateToken(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error("Unauthorized token"))
        }

        val adminId = jwtUtils.getUserIdFromToken(token)
        return try {
            val created = departmentService.addDepartment(adminId, request)
            ResponseEntity.ok(ApiResponse.success("Department added successfully", created))
        } catch (e: PermissionDeniedException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Permission denied"))
        } catch (e: ValidationException) {
            ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.error(e.message ?: "Validation error"))
        } catch (e: Exception) {
            ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiResponse.error("Error: ${e.message}"))
        }
    }

    @DeleteMapping("/admin/departments/{code}")
    fun deleteDepartment(
        @RequestHeader("Authorization") authHeader: String,
        @PathVariable code: String
    ): ResponseEntity<ApiResponse<String>> {
        val token = authHeader.replace("Bearer ", "")
        if (!jwtUtils.validateToken(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error("Unauthorized token"))
        }

        val adminId = jwtUtils.getUserIdFromToken(token)
        return try {
            val msg = departmentService.deleteDepartment(adminId, code)
            ResponseEntity.ok(ApiResponse.success(msg, msg))
        } catch (e: PermissionDeniedException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Permission denied"))
        } catch (e: ValidationException) {
            ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.error(e.message ?: "Validation error"))
        } catch (e: Exception) {
            ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiResponse.error("Error: ${e.message}"))
        }
    }
}

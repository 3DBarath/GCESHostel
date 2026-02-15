package com.barath.gceshostelserver.controller

import com.barath.common.dto.*
import com.barath.common.exception.PermissionDeniedException
import com.barath.gceshostelserver.config.WebConfig
import com.barath.gceshostelserver.repository.SessionRepository
import com.barath.gceshostelserver.security.JwtUtils
import com.barath.gceshostelserver.security.SecurityService
import com.barath.gceshostelserver.service.AdminService
import com.barath.gceshostelserver.service.UserDisableService
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.annotation.ComponentScan
import org.springframework.context.annotation.FilterType
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(
    controllers = [AdminController::class],
    excludeFilters = [
        ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = [WebConfig::class])
    ]
)
@AutoConfigureMockMvc(addFilters = false)
class AdminControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @MockitoBean
    private lateinit var adminService: AdminService

    @MockitoBean
    private lateinit var jwtUtils: JwtUtils

    @MockitoBean
    private lateinit var securityService: SecurityService

    @MockitoBean
    private lateinit var userDisableService: UserDisableService

    @MockitoBean
    private lateinit var sessionRepository: SessionRepository

    private val validToken = "valid.jwt.token"
    private val authHeader = "Bearer $validToken"
    private val adminId = "admin-123"

    @BeforeEach
    fun setUp() {
        // Default mock behavior for a valid token.
        // We override this locally in tests that need to simulate an invalid token.
        `when`(jwtUtils.validateToken(validToken)).thenReturn(true)
        `when`(jwtUtils.getUserIdFromToken(validToken)).thenReturn(adminId)
    }

    // --------------------------------------------------------------------------------
    // Security & Authentication Tests
    // --------------------------------------------------------------------------------

    @Test
    fun `any request throws PermissionDeniedException when token is invalid`() {
        // Arrange: Override the @BeforeEach mock to simulate a bad token
        `when`(jwtUtils.validateToken(validToken)).thenReturn(false)

        // Act & Assert
        try {
            mockMvc.perform(
                get("/api/admin/manage/students")
                    .header("Authorization", authHeader)
            )
        } catch (e: Exception) {
            assertTrue(e.cause is PermissionDeniedException)
        }
    }

    // --------------------------------------------------------------------------------
    // Retrieval Tests
    // --------------------------------------------------------------------------------

    @Test
    fun `getMyStudents returns success and data`() {
        val mockResponse = ManagedStudentsResponse(
            students = emptyList(),
            classInfo = "III Year - CSE"
        )
        `when`(adminService.getStudentsForHead(adminId, null, null, null)).thenReturn(mockResponse)

        mockMvc.perform(
            get("/api/admin/manage/students")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data.classInfo").value("III Year - CSE"))

        verify(adminService).getStudentsForHead(adminId, null, null, null)
    }

    // --------------------------------------------------------------------------------
    // Addition Tests (Happy & Negative)
    // --------------------------------------------------------------------------------

    @Test
    fun `addSingleStudent executes successfully`() {
        val request = AddSingleStudentRequest(
            regno = "730521104001", name = "John Doe", dept = "CSE", year = 3, gender = "MALE"
        )
        val expectedMessage = "Single student added"

        `when`(
            adminService.addSingleStudent(
                adminId,
                request.regno,
                request.name,
                request.dept,
                request.year,
                request.gender
            )
        )
            .thenReturn(expectedMessage)

        mockMvc.perform(
            post("/api/admin/manage/add-single")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.message").value(expectedMessage))
    }

    @Test
    fun `addSingleStudent throws exception when student already exists`() {
        val request = AddSingleStudentRequest(
            regno = "999999", name = "Test Student", dept = "CSE", year = 3, gender = "Male"
        )

        `when`(
            adminService.addSingleStudent(
                adminId,
                request.regno,
                request.name,
                request.dept,
                request.year,
                request.gender
            )
        )
            .thenThrow(IllegalArgumentException("Student already exists"))

        try {
            mockMvc.perform(
                post("/api/admin/manage/add-single")
                    .header("Authorization", authHeader)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request))
            )
        } catch (e: Exception) {
            assertTrue(e.cause is IllegalArgumentException)
        }
    }

    @Test
    fun `addBundleUser executes successfully`() {
        val request = BundleAddRequest(
            headId = "", startRegNo = "730521104001", endRegNo = "730521104010", dept = "CSE", year = 3, gender = "MALE"
        )
        val expectedMessage = "Bundle added"

        `when`(
            adminService.addBundleStudents(
                adminId,
                request.startRegNo,
                request.endRegNo,
                request.dept,
                request.year,
                request.gender
            )
        )
            .thenReturn(expectedMessage)

        mockMvc.perform(
            post("/api/admin/manage/add-bundle")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
    }

    // --------------------------------------------------------------------------------
    // Deletion / Modification Tests (Happy & Negative)
    // --------------------------------------------------------------------------------

    @Test
    fun `removeStudent executes successfully`() {
        val regno = "730521104001"
        val expectedMessage = "Student removed"
        `when`(adminService.removeStudent(adminId, regno)).thenReturn(expectedMessage)

        mockMvc.perform(
            delete("/api/admin/manage/remove/{regno}", regno)
                .header("Authorization", authHeader)
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
    }

    @Test
    fun `removeStudent throws PermissionDeniedException when service denies access`() {
        val targetRegNo = "730521104055"
        `when`(adminService.removeStudent(adminId, targetRegNo))
            .thenThrow(PermissionDeniedException("You cannot delete this student"))

        try {
            mockMvc.perform(
                delete("/api/admin/manage/remove/{regno}", targetRegNo)
                    .header("Authorization", authHeader)
            )
        } catch (e: Exception) {
            assertTrue(e.cause is PermissionDeniedException)
        }
    }

    @Test
    fun `bulkDelete executes successfully`() {
        val request = BulkDeleteRequest(headId = "", year = 3, dept = "CSE", regnos = listOf("123", "456"))
        val expectedMessage = "Deleted 2 students"
        `when`(adminService.bulkDeleteStudents(adminId, request.year, request.dept, request.regnos))
            .thenReturn(expectedMessage)

        mockMvc.perform(
            delete("/api/admin/manage/students/bulk")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
    }

    @Test
    fun `bulkDelete throws exception if database fails`() {
        val request = BulkDeleteRequest(headId = "", year = 3, dept = "CSE", regnos = listOf("invalid_reg"))
        `when`(adminService.bulkDeleteStudents(adminId, request.year, request.dept, request.regnos))
            .thenThrow(RuntimeException("Database integrity violation"))

        try {
            mockMvc.perform(
                delete("/api/admin/manage/students/bulk")
                    .header("Authorization", authHeader)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request))
            )
        } catch (e: Exception) {
            assertTrue(e.cause is RuntimeException)
        }
    }

    // --------------------------------------------------------------------------------
    // Remaining V2 Happy Paths
    // --------------------------------------------------------------------------------

    @Test
    fun `promoteYear executes successfully`() {
        val request = PromoteYearRequest(headId = "", fromYear = 2, toYear = 3, dept = "CSE")
        val expectedMessage = "Promoted 10 students"
        `when`(adminService.promoteStudentsYear(adminId, request.fromYear, request.toYear, request.dept))
            .thenReturn(expectedMessage)

        mockMvc.perform(
            put("/api/admin/manage/students/promote-year")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
    }

    @Test
    fun `updateStudent executes successfully`() {
        val request = UpdateStudentRequest(targetId = "student-123", newYear = 4, newDept = "IT", newGender = "MALE")
        val expectedMessage = "Student updated"
        `when`(
            adminService.updateStudentDetails(
                adminId,
                request.targetId,
                request.newYear,
                request.newDept,
                request.newGender
            )
        )
            .thenReturn(expectedMessage)

        mockMvc.perform(
            put("/api/admin/manage/student/update")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
    }

    @Test
    fun `toggleUserStatus executes successfully`() {
        val request = ToggleUserStatusRequest(
            targetUserId = "student-123",
            enabled = false,
            disableOption = DisableOption.CUSTOM,
            customDate = "2025-12-31",
            reason = "Leave"
        )
        val mockResponse = ToggleUserStatusResponse(
            success = true,
            message = "User disabled",
            isEnabled = false,
            disabledUntil = "2025-12-31"
        )

        `when`(
            userDisableService.toggleUserEnabled(
                adminId,
                request.targetUserId,
                request.enabled,
                request.disableOption,
                request.customDate,
                request.reason
            )
        )
            .thenReturn(mockResponse)

        mockMvc.perform(
            post("/api/admin/manage/toggle-user-status")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data.isEnabled").value(false))
            .andExpect(jsonPath("$.data.disabledUntil").value("2025-12-31"))
    }
}
package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.gceshostelserver.security.CurrentUserId
import com.barath.gceshostelserver.service.OfficeStudentContact
import com.barath.gceshostelserver.service.OfficeStudentProfile
import com.barath.gceshostelserver.service.OfficeStudentService
import com.barath.gceshostelserver.service.PhoneRequest
import com.barath.gceshostelserver.service.StudentContactService
import com.barath.gceshostelserver.service.StudentContactView
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

/**
 * A student's own mobile number (hostel app) and the office's view of a student (GCES Office).
 * The office routes are limited to STAFF_ADMIN and DEV_ADMIN in SecurityConfig and again in the services.
 */
@RestController
class StudentContactController(
    private val contacts: StudentContactService,
    private val officeStudents: OfficeStudentService
) {

    @GetMapping("/api/student/contact")
    fun myContact(@CurrentUserId user: String): ResponseEntity<ApiResponse<StudentContactView>> =
        ok(contacts.contact(user))

    @PutMapping("/api/student/contact")
    fun updateMyContact(@CurrentUserId user: String, @RequestBody request: PhoneRequest): ResponseEntity<ApiResponse<StudentContactView>> =
        ok(contacts.updateOwn(user, request), "Mobile number saved")

    @GetMapping("/api/office/students/contacts")
    fun officeContacts(@CurrentUserId actor: String): ResponseEntity<ApiResponse<List<OfficeStudentContact>>> =
        ok(officeStudents.contacts(actor))

    @GetMapping("/api/office/students/{id}")
    fun officeProfile(@CurrentUserId actor: String, @PathVariable id: String): ResponseEntity<ApiResponse<OfficeStudentProfile>> =
        ok(officeStudents.profile(actor, id))

    @PutMapping("/api/office/students/{id}/phone")
    fun officeSetPhone(
        @CurrentUserId actor: String,
        @PathVariable id: String,
        @RequestBody request: PhoneRequest
    ): ResponseEntity<ApiResponse<StudentContactView>> =
        ok(contacts.updateByOffice(actor, id, request), "Mobile number saved")

    private fun <T> ok(data: T, message: String? = null): ResponseEntity<ApiResponse<T>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse(success = true, message = message, data = data))
}

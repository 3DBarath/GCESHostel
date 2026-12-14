package com.barath.gceshostelserver.service

import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.security.AccessPolicy
import com.github.benmanes.caffeine.cache.Caffeine
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.concurrent.TimeUnit

data class StudentContactView(val phoneNumber: String?, val required: Boolean)

data class PhoneRequest(val phoneNumber: String? = null)

/**
 * A student's mobile number, so the hostel office and staff can reach them.
 *
 * Given at first sign-in in the hostel app. A student without one (signed in before it was
 * asked) is held at the "add your mobile number" screen by the hostel app's gate
 * ([com.barath.gceshostelserver.security.RoomGateInterceptor]) until they give it.
 * The office can correct it from GCES Office.
 */
@Service
class StudentContactService(
    private val jdbc: NamedParameterJdbcTemplate,
    private val userRepository: UserRepository,
    private val auditLogRepository: AdminAuditLogRepository
) {
    /** Read on every gated request, so cached briefly. */
    private val gateCache = Caffeine.newBuilder()
        .maximumSize(5000)
        .expireAfterWrite(30, TimeUnit.SECONDS)
        .build<String, Boolean>()

    /** True for a student account with no mobile number. Staff and unknown ids are never held. */
    fun isPhoneRequired(userId: String): Boolean =
        gateCache.get(userId) { id ->
            // No row: not a student. A row with an empty value: a student without a number.
            jdbc.query(
                "SELECT COALESCE(phone_number, '') FROM students WHERE user_id = :id",
                MapSqlParameterSource("id", id)
            ) { rs, _ -> rs.getString(1) }
                .firstOrNull()
                ?.isBlank() ?: false
        } ?: false

    @Transactional(readOnly = true)
    fun contact(userId: String): StudentContactView {
        val student = student(userId)
        return StudentContactView(student.phoneNumber, student.phoneNumber.isNullOrBlank())
    }

    /** The student gives or changes their own mobile number. */
    @Transactional
    fun updateOwn(userId: String, request: PhoneRequest): StudentContactView {
        val student = student(userId)
        val phone = normalize(request.phoneNumber)
        val before = student.phoneNumber
        student.phoneNumber = phone
        userRepository.save(student)
        if (before != phone) audit(userId, userId, before, phone)
        gateCache.invalidate(userId)
        return StudentContactView(phone, false)
    }

    /** The hostel office corrects a student's mobile number. */
    @Transactional
    fun updateByOffice(actorId: String, studentId: String, request: PhoneRequest): StudentContactView {
        val actor = userRepository.findById(actorId).orElseThrow { ResourceNotFoundException("User", actorId) }
        AccessPolicy.requireOffice(actor, "change a student's mobile number")
        val student = userRepository.findById(studentId).orElse(null) as? StudentEntity
            ?: throw ResourceNotFoundException("Student", studentId)
        val phone = normalize(request.phoneNumber)
        val before = student.phoneNumber
        student.phoneNumber = phone
        userRepository.save(student)
        if (before != phone) audit(actorId, studentId, before, phone)
        gateCache.invalidate(studentId)
        return StudentContactView(phone, false)
    }

    private fun student(userId: String): StudentEntity =
        userRepository.findById(userId).orElse(null) as? StudentEntity
            ?: throw PermissionDeniedException("A mobile number is kept here for students only.")

    private fun audit(actorId: String, targetId: String, before: String?, after: String?) {
        auditLogRepository.save(
            AdminAuditLog(actorId = actorId, targetId = targetId, actionType = "STUDENT_PHONE_CHANGED", previousValue = before, newValue = after)
        )
    }

    companion object {
        private val MOBILE = Regex("^[6-9][0-9]{9}$")

        /**
         * An Indian mobile number as 10 digits. Spaces, dashes and brackets are ignored, and a
         * leading +91, 91 or 0 is dropped. Anything else is refused with a plain message.
         */
        fun normalize(raw: String?): String {
            val digits = raw.orEmpty().trim().replace(Regex("[\\s\\-().]"), "").removePrefix("+")
            val local = when {
                digits.length == 12 && digits.startsWith("91") -> digits.substring(2)
                digits.length == 11 && digits.startsWith("0") -> digits.substring(1)
                else -> digits
            }
            if (!MOBILE.matches(local)) {
                throw ValidationException("Enter a valid 10-digit mobile number.")
            }
            return local
        }
    }
}

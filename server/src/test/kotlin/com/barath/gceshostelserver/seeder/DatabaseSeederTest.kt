package com.barath.gceshostelserver.seeder

import com.barath.gceshostelserver.data.entity.StaffEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.UserRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.context.ActiveProfiles

/**
 * One-shot seeder: creates one user per unique role with password "000000".
 *
 * Run with:
 *   ./gradlew :server:test --tests "com.barath.gceshostelserver.seeder.DatabaseSeederTest"
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("dev")
class DatabaseSeederTest {

    @Autowired lateinit var userRepository: UserRepository
    @Autowired lateinit var passwordEncoder: PasswordEncoder

    private val PASSWORD = "000000"

    @Test
    fun seedAllRoles() {
        val encoded = passwordEncoder.encode(PASSWORD)

        // ── Student roles (AdminLevel values) ────────────────────────
        seedStudent("student",  "Test Student",       encoded, dept = "CSE", year = 1, gender = "MALE",   adminLevel = "NONE")
        seedStudent("normal",   "Test Normal",        encoded, dept = "CSE", year = 1, gender = "MALE",   adminLevel = "NORMAL")
        seedStudent("headdept", "Test HeadDept",      encoded, dept = "CSE", year = 1, gender = "MALE",   adminLevel = "HEAD_DEPT")
        seedStudent("head",     "Test Head",          encoded, dept = "CSE", year = 2, gender = "MALE",   adminLevel = "HEAD")
        seedStudent("devadmin", "Test DevAdmin",      encoded, dept = "CSE", year = 2, gender = "MALE",   adminLevel = "DEV_ADMIN")
        seedStudent("830120104001", "Dev Admin",      encoded, dept = "CSE", year = 4, gender = "MALE",   adminLevel = "DEV_ADMIN", rollNumber = 830120104001L)

        // ── Staff roles ──────────────────────────────────────────────
        seedStaff("staffadmin", "Test StaffAdmin",    encoded, role = "STAFF_ADMIN",       gender = "MALE",   department = "Admin")
        seedStaff("staffmess",  "Test StaffMess",     encoded, role = "STAFF_MESS",        gender = "MALE",   department = "Mess")
        seedStaff("staffwarden","Test StaffWarden",   encoded, role = "STAFF_WARDEN",      gender = "MALE",   department = "Hostel")
        seedStaff("staffmaint", "Test StaffMaint",    encoded, role = "STAFF_MAINTENANCE",  gender = "MALE",   department = "Maintenance")
        seedStaff("staffelec",  "Test StaffElec",     encoded, role = "STAFF_ELECTRICIAN",  gender = "MALE",   department = "Electrical")

        println("\n✅  All seed users created / updated.  Password for all: $PASSWORD")
    }

    // ─────────────────────────────────────────────────────────────────

    private fun seedStudent(
        id: String, name: String, encodedPassword: String,
        dept: String, year: Int, gender: String, adminLevel: String,
        rollNumber: Long? = null
    ) {
        val existing = userRepository.findById(id).orElse(null)
        if (existing != null) {
            existing.password = encodedPassword
            existing.isProfileComplete = true
            if (rollNumber != null) existing.rollNumber = rollNumber
            userRepository.save(existing)
            println("  ↻  Updated existing user: $id (role=$adminLevel)")
        } else {
            val student = StudentEntity(
                id = id,
                name = name,
                password = encodedPassword,
                dept = dept,
                year = year,
                gender = gender,
                admin_level = adminLevel,
                isProfileComplete = true
            )
            student.email = "$id@test.gces.edu"
            student.rollNumber = rollNumber
            userRepository.save(student)
            println("  ✚  Created student: $id (adminLevel=$adminLevel)")
        }
    }

    private fun seedStaff(
        id: String, name: String, encodedPassword: String,
        role: String, gender: String, department: String
    ) {
        val existing = userRepository.findById(id).orElse(null)
        if (existing != null) {
            existing.password = encodedPassword
            existing.isProfileComplete = true
            userRepository.save(existing)
            println("  ↻  Updated existing user: $id (role=$role)")
        } else {
            val staff = StaffEntity(
                id = id,
                name = name,
                password = encodedPassword,
                role = role,
                gender = gender,
                department = department
            )
            staff.email = "$id@test.gces.edu"
            userRepository.save(staff)
            println("  ✚  Created staff: $id (role=$role)")
        }
    }
}

package com.barath.gceshostelserver.service;

import com.barath.gceshostelserver.data.entity.StudentEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the 12-digit register number generation logic and student type detection.
 *
 * Register number format: 8301 (college) + 23 (batch) + 104 (dept) + 001 (seq)
 * Sequence ranges: 001-299 STANDARD, 300-699 LATERAL, 700-999 TRANSFER
 */
class RegisterNumberGenerationTest {

    @Nested
    @DisplayName("detectStudentType(rollNumber)")
    class DetectStudentType {

        @ParameterizedTest(name = "seq {0} → STANDARD")
        @ValueSource(longs = {830123104001L, 830123104050L, 830123104299L, 830123104100L, 830123104001L})
        @DisplayName("Sequence 001-299 returns STANDARD")
        void seq001to299_returnsStandard(long rollNumber) {
            assertEquals("STANDARD", StudentEntity.detectStudentType(rollNumber));
        }

        @ParameterizedTest(name = "seq {0} → LATERAL")
        @ValueSource(longs = {830123104300L, 830123104350L, 830123104699L, 830123104500L})
        @DisplayName("Sequence 300-699 returns LATERAL")
        void seq300to699_returnsLateral(long rollNumber) {
            assertEquals("LATERAL", StudentEntity.detectStudentType(rollNumber));
        }

        @ParameterizedTest(name = "seq {0} → TRANSFER")
        @ValueSource(longs = {830123104700L, 830123104750L, 830123104999L, 830123104800L})
        @DisplayName("Sequence 700-999 returns TRANSFER")
        void seq700to999_returnsTransfer(long rollNumber) {
            assertEquals("TRANSFER", StudentEntity.detectStudentType(rollNumber));
        }

        @Test
        @DisplayName("Different department codes still detect correctly")
        void differentDepts_detectCorrectly() {
            assertEquals("STANDARD", StudentEntity.detectStudentType(830123103001L)); // CIVIL
            assertEquals("LATERAL", StudentEntity.detectStudentType(830123114300L));  // MECH lateral
            assertEquals("TRANSFER", StudentEntity.detectStudentType(830123105700L)); // EEE transfer
            assertEquals("STANDARD", StudentEntity.detectStudentType(830123106001L)); // ECE
        }

        @Test
        @DisplayName("Boundary: seq 299 is STANDARD, seq 300 is LATERAL")
        void boundary_299_300() {
            assertEquals("STANDARD", StudentEntity.detectStudentType(830123104299L));
            assertEquals("LATERAL", StudentEntity.detectStudentType(830123104300L));
        }

        @Test
        @DisplayName("Boundary: seq 699 is LATERAL, seq 700 is TRANSFER")
        void boundary_699_700() {
            assertEquals("LATERAL", StudentEntity.detectStudentType(830123104699L));
            assertEquals("TRANSFER", StudentEntity.detectStudentType(830123104700L));
        }
    }

    @Nested
    @DisplayName("resolveDeptCode(dept)")
    class ResolveDeptCode {

        @ParameterizedTest(name = "{0} → {1}")
        @CsvSource({
            "CSE, 104",
            "ECE, 106",
            "EEE, 105",
            "MECH, 114",
            "CIVIL, 103"
        })
        @DisplayName("Valid departments return correct codes")
        void validDepts_returnCorrectCodes(String dept, String expectedCode) {
            assertEquals(expectedCode, StudentManagementService.resolveDeptCode(dept));
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"CS", "IT", "BIO", "AERO", "CHEM"})
        @DisplayName("Unknown departments throw ValidationException")
        void unknownDepts_throwException(String dept) {
            assertThrows(com.barath.common.exception.ValidationException.class,
                () -> StudentManagementService.resolveDeptCode(dept));
        }

        @Test
        @DisplayName("Empty department string throws ValidationException")
        void emptyDept_throwsException() {
            assertThrows(com.barath.common.exception.ValidationException.class,
                () -> StudentManagementService.resolveDeptCode(""));
        }

        @Test
        @DisplayName("Case-insensitive: cse, Cse, CSE all resolve to 104")
        void caseInsensitive() {
            assertEquals("104", StudentManagementService.resolveDeptCode("cse"));
            assertEquals("104", StudentManagementService.resolveDeptCode("Cse"));
            assertEquals("104", StudentManagementService.resolveDeptCode("CSE"));
        }

        @Test
        @DisplayName("Dynamic department added in DB resolves to 3-digit code")
        void dynamicDeptInRepo_resolvesToCode() {
            com.barath.gceshostelserver.repository.DepartmentRepository mockRepo = 
                org.mockito.Mockito.mock(com.barath.gceshostelserver.repository.DepartmentRepository.class);
            org.mockito.Mockito.when(mockRepo.existsById("AIML")).thenReturn(true);

            String code = StudentManagementService.resolveDeptCode("AIML", mockRepo);
            assertNotNull(code);
            assertEquals(3, code.length());
            assertTrue(code.matches("^\\d{3}$"));
        }
    }

    @Nested
    @DisplayName("generateRegisterNumber(dept, year, studentType)")
    class GenerateRegisterNumber {

        @Test
        @DisplayName("CSE year 1 STANDARD → 830101104001")
        void cseYear1Standard() {
            long regNo = StudentManagementService.generateRegisterNumber("CSE", 1, "STANDARD");
            assertEquals(830101104001L, regNo);
        }

        @Test
        @DisplayName("CSE year 2 STANDARD → 830102104001")
        void cseYear2Standard() {
            long regNo = StudentManagementService.generateRegisterNumber("CSE", 2, "STANDARD");
            assertEquals(830102104001L, regNo);
        }

        @Test
        @DisplayName("CSE year 1 LATERAL → 830101104300")
        void cseYear1Lateral() {
            long regNo = StudentManagementService.generateRegisterNumber("CSE", 1, "LATERAL");
            assertEquals(830101104300L, regNo);
        }

        @Test
        @DisplayName("CSE year 1 TRANSFER → 830101104700")
        void cseYear1Transfer() {
            long regNo = StudentManagementService.generateRegisterNumber("CSE", 1, "TRANSFER");
            assertEquals(830101104700L, regNo);
        }

        @ParameterizedTest(name = "{0} year {1} → batch code {2}")
        @CsvSource({
            "CSE, 1, 01",
            "CSE, 2, 02",
            "CSE, 3, 03",
            "CSE, 4, 04"
        })
        @DisplayName("Batch code is derived from year (year % 100)")
        void batchCodeFromYear(String dept, int year, String expectedBatch) {
            long regNo = StudentManagementService.generateRegisterNumber(dept, year, "STANDARD");
            String regNoStr = String.valueOf(regNo);
            // College code (8301) + batch (2 digits) + dept (3 digits) + seq (3 digits)
            assertEquals("8301" + expectedBatch, regNoStr.substring(0, 6));
        }

        @ParameterizedTest(name = "{0} → dept code {1}")
        @CsvSource({
            "CSE, 104",
            "ECE, 106",
            "EEE, 105",
            "MECH, 114",
            "CIVIL, 103"
        })
        @DisplayName("Department code embedded in register number")
        void deptCodeEmbedded(String dept, String expectedCode) {
            long regNo = StudentManagementService.generateRegisterNumber(dept, 1, "STANDARD");
            String regNoStr = String.valueOf(regNo);
            // After college+batch (6 chars), dept code should be at position 6-8
            assertEquals(expectedCode, regNoStr.substring(6, 9));
        }

        @Test
        @DisplayName("Year 23 (batch year) uses 23 as batch code")
        void year23batch23() {
            // year=23 → batch=23 (year % 100 = 23)
            long regNo = StudentManagementService.generateRegisterNumber("CSE", 23, "STANDARD");
            String regNoStr = String.valueOf(regNo);
            assertEquals("830123104001", regNoStr);
        }

        @Test
        @DisplayName("Register number is exactly 12 digits")
        void exactly12Digits() {
            long regNo = StudentManagementService.generateRegisterNumber("CSE", 1, "STANDARD");
            assertEquals(12, String.valueOf(regNo).length());
        }
    }

    @Nested
    @DisplayName("parseOrGenerateRegisterNumber(regno, dept, year)")
    class ParseOrGenerateRegisterNumber {

        @Test
        @DisplayName("Full 12-digit register number is parsed directly")
        void full12DigitParsedDirectly() {
            long regNo = StudentManagementService.parseOrGenerateRegisterNumber("830123104015", "CSE", 23);
            assertEquals(830123104015L, regNo);
        }

        @Test
        @DisplayName("Short sequence number formats to 12 digits using dept and batch")
        void shortSequenceFormatted() {
            long regNo = StudentManagementService.parseOrGenerateRegisterNumber("15", "CSE", 23);
            assertEquals(830123104015L, regNo);
        }

        @Test
        @DisplayName("Lateral sequence number formatted correctly")
        void lateralSequenceFormatted() {
            long regNo = StudentManagementService.parseOrGenerateRegisterNumber("305", "ECE", 23);
            assertEquals(830123106305L, regNo);
        }

        @Test
        @DisplayName("A mistyped register number is refused, not replaced by a generated one")
        void malformedRegisterNumberRefused() {
            for (String typo : new String[] {"8301231040150", "83012310401", "83012310401X", "CSE-15"}) {
                org.junit.jupiter.api.Assertions.assertThrows(
                    com.barath.common.exception.ValidationException.class,
                    () -> StudentManagementService.parseOrGenerateRegisterNumber(typo, "CSE", 23),
                    typo);
            }
        }
    }
}

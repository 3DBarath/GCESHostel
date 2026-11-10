package com.barath.gceshostelserver.repository;

import com.barath.gceshostelserver.data.entity.StudentEntity;
import com.barath.gceshostelserver.data.entity.StudentTokenHistoryEntity;
import com.barath.gceshostelserver.service.ReportService;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.test.context.TestPropertySource;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:5432/hosteldb",
        "spring.datasource.username=hostel",
        "spring.datasource.password=gceshostel123",
        "spring.datasource.driver-class-name=org.postgresql.Driver"
})
class StudentTokenHistoryRepositoryIntegrationTest {

    @Autowired
    private StudentTokenHistoryRepository studentTokenHistoryRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private DailyMessStatsRepository dailyMessStatsRepository;

    private final LocalDate now = LocalDate.now();

    @BeforeEach
    void cleanData() {
        studentTokenHistoryRepository.deleteAll();
        studentRepository.deleteAll();
    }

    private StudentEntity saveStudent(String id, String name, Long rollNumber) {
        StudentEntity s = new StudentEntity(id, name, "pwd", "CSE", 2, "M", false, "STUDENT", true,
                "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        s.setRollNumber(rollNumber);
        return studentRepository.save(s);
    }

    private void saveHistory(String studentId, String tokenName) {
        studentTokenHistoryRepository.save(new StudentTokenHistoryEntity(
                null, studentId, now, "BREAKFAST", 1L, tokenName));
    }

    @Test
    void monthlyConsumptionReturnsRegisterNumberNotInternalId() {
        String withReg = UUID.randomUUID().toString();
        String withoutReg = UUID.randomUUID().toString();
        saveStudent(withReg, "Alice", 123456789L);
        saveStudent(withoutReg, "Bob", null);
        saveHistory(withReg, "Idli");
        saveHistory(withReg, "Idli");
        saveHistory(withoutReg, "Pongal");

        List<Object[]> rows = studentTokenHistoryRepository.findMonthlyTokenConsumption(
                now.withDayOfMonth(1), now.withDayOfMonth(now.lengthOfMonth()), "");

        assertThat(rows).hasSize(2);
        for (Object[] row : rows) {
            String tokenName = row[2].toString();
            if ("Idli".equals(tokenName)) {
                assertThat(row[0]).isEqualTo(123456789L);
                assertThat(row[3]).isEqualTo(2L);
            } else {
                assertThat(row[0]).isNull();
                assertThat(row[3]).isEqualTo(1L);
            }
            assertThat(row[1]).isIn("Alice", "Bob");
        }
    }

    @Test
    void monthlyReportExcelRegisterNoColumnShowsRealRegisterNumber() throws Exception {
        String withReg = UUID.randomUUID().toString();
        saveStudent(withReg, "Alice", 123456789L);
        saveHistory(withReg, "Idli");
        saveHistory(withReg, "Idli");

        ReportService reportService =
                new ReportService(studentTokenHistoryRepository, dailyMessStatsRepository);
        ByteArrayResource resource =
                reportService.generateMonthlyTokenReport(now.getYear(), now.getMonthValue(), "ALL");

        XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(resource.getByteArray()));
        Sheet sheet = wb.getSheet("Token Consumption");
        assertThat(sheet.getRow(0).getCell(0).getStringCellValue())
                .isEqualTo("Government College of Engineering, Srirangam - Trichy");
        assertThat(sheet.getRow(2).getCell(0).getStringCellValue()).contains(String.valueOf(now.getYear()));
        assertThat(sheet.getPaneInformation().isFreezePane()).isTrue();
        assertThat(sheet.getPaneInformation().getHorizontalSplitPosition()).isEqualTo((short) 5);

        Row header = sheet.getRow(4);
        assertThat(header.getCell(0).getStringCellValue()).isEqualTo("Register No");
        assertThat(header.getCell(1).getStringCellValue()).isEqualTo("Name");

        assertThat(sheet.getLastRowNum()).isEqualTo(5);
        Row data = sheet.getRow(5);
        assertThat(data.getCell(0).getStringCellValue()).isEqualTo("123456789");
        assertThat(data.getCell(1).getStringCellValue()).isEqualTo("Alice");
        assertThat(data.getCell(0).getStringCellValue()).isNotEqualTo(withReg);
        assertThat(data.getCell(2).getNumericCellValue()).isEqualTo(2.0);
        assertThat(data.getCell(3).getNumericCellValue()).isEqualTo(2.0);
        wb.close();
    }
}

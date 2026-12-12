package com.barath.gceshostelserver.service;

import com.barath.gceshostelserver.service.FCMService;
import com.barath.common.exception.PermissionDeniedException;
import com.barath.common.exception.ValidationException;
import com.barath.gceshostelserver.data.entity.StaffEntity;
import com.barath.gceshostelserver.data.entity.StudentEntity;
import com.barath.gceshostelserver.data.entity.UserEntity;
import com.barath.gceshostelserver.repository.AdminAuditLogRepository;
import com.barath.gceshostelserver.repository.DepartmentRepository;
import com.barath.gceshostelserver.repository.StudentRepository;
import com.barath.gceshostelserver.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.aot.DisabledInAotMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Admin "add single student" workflows:
 * <ul>
 *   <li>WF-HAPPY-04 — STAFF_ADMIN adds a single student (default password == regno)</li>
 *   <li>WF-NEG-06 — duplicate registration number is rejected</li>
 *   <li>WF-ABUSE-05 — STAFF_MESS cannot add a student (403 / PermissionDenied)</li>
 *   <li>WF-ABUSE-07 — gender-block rule for HEAD when adding</li>
 * </ul>
 */
@ContextConfiguration(classes = {StudentManagementService.class, BCryptPasswordEncoder.class})
@DisabledInAotMode
@ExtendWith(SpringExtension.class)
@Tag("service")
class StudentManagementServiceTest {

    @Autowired private StudentManagementService studentManagementService;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean private UserRepository userRepository;
    @MockitoBean private FCMService fcmService;
    @MockitoBean private StudentRepository studentRepository;
    @MockitoBean private AdminAuditLogRepository auditLogRepository;
    @MockitoBean private DepartmentRepository departmentRepository;
    @MockitoBean private com.barath.gceshostelserver.service.lifecycle.StudentLifecycleService lifecycle;

    private static final String REGNO = "123123104001";
    private static final long REGNO_LONG = 123123104001L;

    @Test
    @DisplayName("WF-HAPPY-04: STAFF_ADMIN adds a student; default password equals the regno")
    void staffAdmin_addSingle_createsWithDefaultPassword() {
        StaffEntity admin = new StaffEntity("admin-1", "Admin", "hash", "STAFF_ADMIN", null, null, null);
        when(userRepository.findById("admin-1")).thenReturn(Optional.of(admin));

        String result = studentManagementService.addSingleStudent("admin-1", REGNO, "CSE", 2, "MALE");

        assertTrue(result.contains(REGNO));
        ArgumentCaptor<StudentEntity> captor = ArgumentCaptor.forClass(StudentEntity.class);
        verify(userRepository).save(captor.capture());
        StudentEntity saved = captor.getValue();
        // Known issue: default password = regno (⚠ documented in WF-HAPPY-04)
        assertTrue(passwordEncoder.matches(REGNO, saved.getPassword()),
                "Default password must equal the registration number");
        assertFalse(saved.isProfileComplete());
    }

    @Test
    @DisplayName("WF-NEG-06: duplicate registration number -> ValidationException, no save")
    void addSingleStudent_duplicateRegno_rejected() {
        StaffEntity admin = new StaffEntity("admin-1", "Admin", "hash", "STAFF_ADMIN", null, null, null);
        when(userRepository.findById("admin-1")).thenReturn(Optional.of(admin));
        when(userRepository.findByRollNumber(REGNO_LONG)).thenReturn(admin);

        assertThrows(ValidationException.class,
                () -> studentManagementService.addSingleStudent("admin-1", REGNO, "CSE", 2, "M"));

        verify(userRepository, never()).save(any(UserEntity.class));
    }

    @Test
    @DisplayName("WF-ABUSE-05: STAFF_MESS attempting to add a student -> PermissionDenied")
    void staffMess_addSingleStudent_denied() {
        StaffEntity mess = new StaffEntity("mess-1", "Mess", "hash", "STAFF_MESS", null, null, null);
        when(userRepository.findById("mess-1")).thenReturn(Optional.of(mess));

        assertThrows(PermissionDeniedException.class,
                () -> studentManagementService.addSingleStudent("mess-1", REGNO, "CSE", 2, "M"));
        verify(userRepository, never()).save(any(UserEntity.class));
    }

    @Test
    @DisplayName("WF-NEG: a non-HEAD student cannot add students")
    void plainStudent_addSingleStudent_denied() {
        StudentEntity student = new StudentEntity("s-1", "Student", "hash",
                "CSE", 2, "MALE", false, "NONE", true,
                "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("s-1")).thenReturn(Optional.of(student));

        assertThrows(PermissionDeniedException.class,
                () -> studentManagementService.addSingleStudent("s-1", REGNO, "CSE", 2, "M"));
    }

    @Test
    @DisplayName("WF-NEG-04: STAFF_MAINTENANCE tries to view the student list -> PermissionDenied")
    void staffMaintenance_viewStudents_denied() {
        StaffEntity maint = new StaffEntity("maint-1", "Maint", "hash", "STAFF_MAINTENANCE", null, null, null);
        when(userRepository.findById("maint-1")).thenReturn(Optional.of(maint));

        assertThrows(PermissionDeniedException.class,
                () -> studentManagementService.getStudentsForHead("maint-1", "global", null, null, null, 0, 10));

        verify(userRepository, never()).findManagedStudentDTOs(
                any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("WF-ABUSE-09: NORMAL student walking admin endpoints -> PermissionDenied (no data leak)")
    void normalStudent_viewStudents_denied() {
        StudentEntity normal = new StudentEntity("n-1", "Normal", "hash",
                "CSE", 2, "MALE", false, "NORMAL", true,
                "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findById("n-1")).thenReturn(Optional.of(normal));

        assertThrows(PermissionDeniedException.class,
                () -> studentManagementService.getStudentsForHead("n-1", "global", null, null, null, 0, 10));

        verify(userRepository, never()).findManagedStudentDTOs(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Bulk delete by the app's account ids (lower-case UUIDs) finds and removes the student")
    void bulkDelete_byAccountId_removesStudent() {
        StaffEntity dev = new StaffEntity("dev-1", "Dev", "hash", "DEV_ADMIN", null, null, null);
        when(userRepository.findById("dev-1")).thenReturn(Optional.of(dev));
        String uuid = "2abcbff0-fe07-42a4-82da-348b9bd65a2f";
        StudentEntity target = new StudentEntity(uuid, "Student", "hash",
                "CSE", 1, "MALE", false, "NONE", true,
                "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
        when(userRepository.findByIdentifierById(uuid)).thenReturn(target);
        when(userRepository.findByIdentifier(uuid)).thenCallRealMethod();
        when(userRepository.findByIdentifier(uuid.toUpperCase())).thenCallRealMethod();
        when(studentRepository.findAllById(any())).thenReturn(java.util.List.of(target));
        when(userRepository.bulkDeleteUserRecords(any())).thenReturn(1);

        String message = studentManagementService.bulkDeleteStudents("dev-1", null, null, java.util.List.of(uuid), null);

        assertFalse(message.contains("No students found"), message);
        verify(lifecycle).recordExits(eq("dev-1"), eq(java.util.List.of(uuid)), any(), any());
        verify(userRepository).bulkDeleteUserRecords(java.util.List.of(uuid));
    }
}
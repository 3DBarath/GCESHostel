package com.barath.gceshostelserver.service;

import com.barath.common.exception.PermissionDeniedException;
import com.barath.common.exception.ValidationException;
import com.barath.gceshostelserver.data.entity.AdminAuditLog;
import com.barath.gceshostelserver.data.entity.StaffEntity;
import com.barath.gceshostelserver.data.entity.StudentEntity;
import com.barath.gceshostelserver.data.entity.UserEntity;
import com.barath.gceshostelserver.repository.AdminAuditLogRepository;
import com.barath.gceshostelserver.repository.SessionRepository;
import com.barath.gceshostelserver.repository.StudentRepository;
import com.barath.gceshostelserver.repository.UserRepository;
import com.barath.gceshostelserver.security.AccessPolicy;
import com.barath.gceshostelserver.security.JwtAuthenticationFilter;
import com.barath.gceshostelserver.util.AfterCommitExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Scoped student-role assignment: the Hostel Rep manages Dept. Rep and Mess
 * Committee roles in their own hostel, a Dept. Rep manages Mess Committee roles
 * in their own class, the developer administrator is unscoped, and the hostel
 * office (STAFF_ADMIN) cannot change student roles. A Hostel Rep can only hand
 * over their own role, and only to an enabled student of the same hostel.
 */
@Tag("service")
class RoleManagementServiceTest {

    private UserRepository userRepository;
    private StudentRepository studentRepository;
    private SessionRepository sessionRepository;
    private AdminAuditLogRepository auditLogRepository;
    private RoleManagementService service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        studentRepository = mock(StudentRepository.class);
        sessionRepository = mock(SessionRepository.class);
        auditLogRepository = mock(AdminAuditLogRepository.class);
        service = new RoleManagementService(userRepository, mock(FCMService.class), studentRepository,
                mock(JwtAuthenticationFilter.class), sessionRepository, mock(AfterCommitExecutor.class), auditLogRepository);
    }

    private static StudentEntity student(String id, String level, String gender) {
        return student(id, level, gender, "CSE", 2);
    }

    private static StudentEntity student(String id, String level, String gender, String dept, int year) {
        return new StudentEntity(id, id, "hash", dept, year, gender, false, level, true, "STANDARD",
                new HashSet<>(), new HashSet<>());
    }

    private void known(UserEntity... users) {
        for (UserEntity u : users) {
            when(userRepository.findById(u.getId())).thenReturn(Optional.of(u));
            if (u instanceof StudentEntity s) when(studentRepository.findById(u.getId())).thenReturn(Optional.of(s));
        }
    }

    @Test
    @DisplayName("Hostel Rep assigns and revokes Dept. Rep and Mess Committee roles in own hostel")
    void headAssignsAndRevokesInOwnHostel() {
        StudentEntity head = student("head", "HEAD", "MALE");
        StudentEntity target = student("s1", "NONE", "MALE");
        known(head, target);

        service.updateUserRole("head", "s1", "HEAD_DEPT");
        assertEquals("HEAD_DEPT", target.getAdmin_level());

        service.updateUserRole("head", "s1", "NORMAL");
        assertEquals("NORMAL", target.getAdmin_level());

        service.updateUserRole("head", "s1", "NONE");
        assertEquals("NONE", target.getAdmin_level());
        verify(auditLogRepository, times(3)).save(argThat((AdminAuditLog a) ->
                a.getActorId().equals("head") && a.getActionType().equals("ROLE_CHANGE")));
    }

    @Test
    @DisplayName("Hostel Rep cannot manage students in the other hostel")
    void headCannotAssignAcrossHostels() {
        StudentEntity head = student("head", "HEAD", "MALE");
        StudentEntity target = student("s1", "NONE", "FEMALE");
        known(head, target);

        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("head", "s1", "NORMAL"));
        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("head", "s1", "HEAD_DEPT"));
        assertEquals("NONE", target.getAdmin_level());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Hostel Rep cannot assign HEAD or DEV_ADMIN, nor change a HEAD or DEV_ADMIN")
    void headRoleLimits() {
        StudentEntity head = student("head", "HEAD", "MALE");
        StudentEntity target = student("s1", "NONE", "MALE");
        StudentEntity otherHead = student("h2", "HEAD", "MALE");
        StudentEntity dev = student("dev", "DEV_ADMIN", "MALE");
        known(head, target, otherHead, dev);

        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("head", "s1", "HEAD"));
        assertThrows(ValidationException.class, () -> service.updateUserRole("head", "s1", "DEV_ADMIN"));
        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("head", "h2", "NONE"));
        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("head", "dev", "NONE"));
        assertEquals("NONE", target.getAdmin_level());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Dept. Rep assigns and revokes Mess Committee in own class only")
    void headDeptManagesNormalInOwnClass() {
        StudentEntity rep = student("rep", "HEAD_DEPT", "MALE");
        StudentEntity sameClass = student("s1", "NONE", "MALE");
        StudentEntity otherDept = student("s2", "NONE", "MALE", "ECE", 2);
        StudentEntity otherYear = student("s3", "NONE", "MALE", "CSE", 3);
        StudentEntity otherHostel = student("s4", "NONE", "FEMALE");
        known(rep, sameClass, otherDept, otherYear, otherHostel);

        service.updateUserRole("rep", "s1", "NORMAL");
        assertEquals("NORMAL", sameClass.getAdmin_level());

        service.updateUserRole("rep", "s1", "NONE");
        assertEquals("NONE", sameClass.getAdmin_level());

        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("rep", "s2", "NORMAL"));
        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("rep", "s3", "NORMAL"));
        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("rep", "s4", "NORMAL"));
        assertEquals("NONE", otherDept.getAdmin_level());
        assertEquals("NONE", otherYear.getAdmin_level());
        assertEquals("NONE", otherHostel.getAdmin_level());
    }

    @Test
    @DisplayName("Dept. Rep cannot assign HEAD_DEPT or HEAD, nor manage a Dept. Rep or Hostel Rep")
    void headDeptRoleLimits() {
        StudentEntity rep = student("rep", "HEAD_DEPT", "MALE");
        StudentEntity target = student("s1", "NONE", "MALE");
        StudentEntity otherRep = student("r2", "HEAD_DEPT", "MALE", "ECE", 2);
        StudentEntity head = student("head", "HEAD", "MALE");
        known(rep, target, otherRep, head);

        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("rep", "s1", "HEAD_DEPT"));
        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("rep", "s1", "HEAD"));
        assertThrows(ValidationException.class, () -> service.updateUserRole("rep", "s1", "DEV_ADMIN"));
        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("rep", "r2", "NORMAL"));
        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("rep", "head", "NONE"));
        assertEquals("NONE", target.getAdmin_level());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Mess Committee cannot give student roles")
    void messCommitteeCannotAssignRoles() {
        StudentEntity mess = student("mess", "NORMAL", "MALE");
        StudentEntity target = student("s1", "NONE", "MALE");
        known(mess, target);

        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("mess", "s1", "NORMAL"));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Developer administrator assigns any student role without scope limits")
    void devAdminAssignsUnscoped() {
        StudentEntity dev = student("dev", "DEV_ADMIN", "MALE");
        StudentEntity female = student("s1", "NONE", "FEMALE", "ECE", 4);
        known(dev, female);

        service.updateUserRole("dev", "s1", "HEAD");
        assertEquals("HEAD", female.getAdmin_level());

        service.updateUserRole("dev", "s1", "DEV_ADMIN");
        assertEquals("DEV_ADMIN", female.getAdmin_level());
        verify(auditLogRepository, times(2)).save(argThat((AdminAuditLog a) ->
                a.getActorId().equals("dev") && a.getActionType().equals("ROLE_CHANGE")));
    }

    @Test
    @DisplayName("Office cannot change any student role, including assigning HEAD")
    void officeCannotChangeStudentRoles() {
        StaffEntity office = new StaffEntity("office", "Office", "hash", "STAFF_ADMIN");
        StudentEntity target = student("s1", "NONE", "MALE");
        known(office, target);

        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("office", "s1", "NORMAL"));
        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("office", "s1", "HEAD_DEPT"));
        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("office", "s1", "HEAD"));
        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("office", "s1", "NONE"));
        assertEquals("NONE", target.getAdmin_level());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Office cannot make anyone a developer administrator or change one")
    void officeCannotReachDevAdmin() {
        StaffEntity office = new StaffEntity("office", "Office", "hash", "STAFF_ADMIN");
        StudentEntity target = student("s1", "NONE", "MALE");
        StudentEntity dev = student("dev", "DEV_ADMIN", "MALE");
        known(office, target, dev);

        assertThrows(ValidationException.class, () -> service.updateUserRole("office", "s1", "DEV_ADMIN"));
        assertThrows(ValidationException.class, () -> service.updateUserRole("office", "s1", "STAFF_ADMIN"));
        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("office", "dev", "NONE"));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("A disabled account cannot give roles")
    void disabledActorRefused() {
        StudentEntity head = student("head", "HEAD", "MALE");
        head.setEnabled(false);
        StudentEntity target = student("s1", "NONE", "MALE");
        known(head, target);

        assertThrows(PermissionDeniedException.class, () -> service.updateUserRole("head", "s1", "NORMAL"));
    }

    @Test
    @DisplayName("A disabled student cannot be given a role")
    void disabledTargetRefused() {
        StudentEntity dev = student("dev", "DEV_ADMIN", "MALE");
        StudentEntity target = student("s1", "NONE", "MALE");
        target.setEnabled(false);
        known(dev, target);

        assertThrows(ValidationException.class, () -> service.updateUserRole("dev", "s1", "HEAD"));
    }

    @Test
    @DisplayName("Hostel Rep hands over the role to a student; both lose their sessions")
    void headTransfersToStudent() {
        StudentEntity head = student("head", "HEAD", "MALE");
        StudentEntity target = student("s1", "NORMAL", "MALE");
        known(head, target);

        service.transferAdminAccess("head", "s1", "TRANSFER ADMIN ACCESS");

        assertEquals("NONE", head.getAdmin_level());
        assertEquals("HEAD", target.getAdmin_level());
        verify(sessionRepository).invalidateAllUserSessions("head");
        verify(sessionRepository).invalidateAllUserSessions("s1");
    }

    @Test
    @DisplayName("Transfer cannot be used by anyone but the Hostel Rep, including the office")
    void transferOnlyByHead() {
        StudentEntity rep = student("rep", "HEAD_DEPT", "MALE");
        StudentEntity dev = student("dev", "DEV_ADMIN", "MALE");
        StudentEntity target = student("s1", "NONE", "MALE");
        known(rep, dev, target);

        assertThrows(PermissionDeniedException.class, () -> service.transferAdminAccess("rep", "s1", "TRANSFER ADMIN ACCESS"));
        assertThrows(PermissionDeniedException.class, () -> service.transferAdminAccess("dev", "s1", "TRANSFER ADMIN ACCESS"));
        assertEquals("NONE", target.getAdmin_level());
    }

    @Test
    @DisplayName("Transfer cannot demote a developer administrator, a disabled student or the other hostel")
    void transferTargetRules() {
        StudentEntity head = student("head", "HEAD", "MALE");
        StudentEntity dev = student("dev", "DEV_ADMIN", "MALE");
        StudentEntity disabled = student("off", "NONE", "MALE");
        disabled.setEnabled(false);
        StudentEntity female = student("f1", "NONE", "FEMALE");
        known(head, dev, disabled, female);

        assertThrows(PermissionDeniedException.class, () -> service.transferAdminAccess("head", "dev", "TRANSFER ADMIN ACCESS"));
        assertThrows(ValidationException.class, () -> service.transferAdminAccess("head", "off", "TRANSFER ADMIN ACCESS"));
        assertThrows(ValidationException.class, () -> service.transferAdminAccess("head", "f1", "TRANSFER ADMIN ACCESS"));
        assertEquals("HEAD", head.getAdmin_level());
        assertEquals("DEV_ADMIN", dev.getAdmin_level());
    }

    @Test
    @DisplayName("Staff roles: only staff roles are accepted; Office admin only from the developer administrator")
    void staffRoleRules() {
        StaffEntity office = new StaffEntity("office", "Office", "hash", "STAFF_ADMIN");
        StudentEntity dev = student("dev", "DEV_ADMIN", "MALE");

        assertEquals("STAFF_ELECTRICIAN", AccessPolicy.INSTANCE.staffRole("STAFF_ELECTRITION", office));
        assertEquals("STAFF_WARDEN", AccessPolicy.INSTANCE.staffRole(" staff_warden ", office));
        assertThrows(ValidationException.class, () -> AccessPolicy.INSTANCE.staffRole("HEAD", office));
        assertThrows(ValidationException.class, () -> AccessPolicy.INSTANCE.staffRole("DEV_ADMIN", dev));
        assertThrows(ValidationException.class, () -> AccessPolicy.INSTANCE.staffRole(null, office));
        assertThrows(PermissionDeniedException.class, () -> AccessPolicy.INSTANCE.staffRole("STAFF_ADMIN", office));
        assertEquals("STAFF_ADMIN", AccessPolicy.INSTANCE.staffRole("STAFF_ADMIN", dev));
    }

    @Test
    @DisplayName("Office check: only enabled STAFF_ADMIN and DEV_ADMIN accounts")
    void officeCheck() {
        assertTrue(AccessPolicy.INSTANCE.isOffice(new StaffEntity("o", "O", "h", "STAFF_ADMIN")));
        assertTrue(AccessPolicy.INSTANCE.isOffice(student("d", "DEV_ADMIN", "MALE")));
        assertFalse(AccessPolicy.INSTANCE.isOffice(student("h", "HEAD", "MALE")));
        assertFalse(AccessPolicy.INSTANCE.isOffice(new StaffEntity("w", "W", "h", "STAFF_WARDEN")));
        assertFalse(AccessPolicy.INSTANCE.isOffice(null));
    }
}
